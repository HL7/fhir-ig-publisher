#!/usr/bin/env python3
"""
Plots how long each IG took to build with each release of the IG Publisher, from build-times.json (see
collect-build-times.py).

usage: plot-ig-builder-auto.py --source build-times.json --output plot-ig-builder-auto.png

* the time axis is logarithmic, so that the big IGs don't crowd out the small ones, and so that a line goes up as much
  for twice the time, whatever the size of the IG
* a build that failed is a gap in the line. Where it isn't known whether the build failed, a time that's less than a
  third of what the IG usually takes is taken to be a failure
* IGs that never take 30 seconds (the templates) are left out: there's nothing to see but noise

The times up to 2.0.20 are in test-statistics.json. They're from a different computer, so they aren't comparable.
"""
import argparse
import json
from statistics import median

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.ticker import FuncFormatter, NullFormatter, NullLocator

MIN_SECONDS = 30
TICKS = [0.25, 0.5, 1, 2, 5, 10, 20, 30, 60, 120, 240]
MARKERS = "os^Dv"


def load(source):
    with open(source, encoding="utf-8") as f:
        releases = json.load(f)["releases"]
    return dict(sorted(releases.items(), key=lambda r: [int(p) for p in r[0].split(".")]))


def read_series(releases):
    """the minutes that each IG took, by release, with None where it wasn't built"""
    series = {}
    for ig in sorted({ig for r in releases.values() for ig in r["igs"]}):
        builds = [r["igs"].get(ig, {"status": "none", "seconds": None}) for r in releases.values()]
        known = [b["seconds"] for b in builds if b["status"] in ("built", "unknown") and b["seconds"]]
        if not known or max(known) < MIN_SECONDS:
            continue
        usual = median(known)
        series[ig] = [b["seconds"] / 60 if b["seconds"] and (b["status"] == "built" or
                      b["status"] == "unknown" and b["seconds"] >= usual / 3) else None for b in builds]
    return {ig: s for ig, s in series.items() if any(s)}


def last(values):
    return next(v for v in reversed(values) if v)


def spread(positions, gap):
    """moves the labels (from low to high) apart, so that they don't overlap, and keeps them centred on the lines"""
    groups = []  # of labels that touch: [first index, count, centre]
    for i, p in enumerate(positions):
        groups.append([i, 1, p])
        while len(groups) > 1 and groups[-1][2] - groups[-2][2] < gap * (groups[-1][1] + groups[-2][1]) / 2:
            b, a = groups.pop(), groups.pop()
            count = a[1] + b[1]
            groups.append([a[0], count, (a[2] * a[1] + b[2] * b[1]) / count])
    return [g[2] + gap * (i - (g[1] - 1) / 2) for g in groups for i in range(g[1])]


def main(source, output):
    releases = load(source)
    series = read_series(releases)
    versions = list(releases)
    names = sorted(series, key=lambda ig: last(series[ig]))
    colors = plt.get_cmap("tab10")

    fig, ax = plt.subplots(figsize=(min(9 + 0.3 * len(versions), 30), 9), dpi=110)
    ax.set_yscale("log")
    for i, ig in enumerate(names):
        ax.plot(range(len(versions)), [v if v else float("nan") for v in series[ig]], color=colors(i % 10),
                marker=MARKERS[(i // 10) % len(MARKERS)], markersize=4, linewidth=1.3)

    values = [v for s in series.values() for v in s if v]
    ax.set_ylim(min(values) / 1.15, max(values) * 1.15)
    ax.set_xlim(-0.5, len(versions) - 0.5)
    ax.set_yticks([t for t in TICKS if min(values) / 1.15 <= t <= max(values) * 1.15])
    ax.yaxis.set_major_formatter(FuncFormatter(lambda v, _: f"{v:g}"))
    ax.yaxis.set_minor_locator(NullLocator())
    ax.yaxis.set_minor_formatter(NullFormatter())
    ax.set_xticks(range(len(versions)), versions, rotation=90, fontsize=8)
    ax.grid(axis="y", color="#dddddd", linewidth=0.8)
    ax.set_axisbelow(True)
    for side in ("top", "right"):
        ax.spines[side].set_visible(False)

    # each line is labelled where it ends, in the order the lines are in, rather than in a legend
    to_axes = ax.transScale + ax.transLimits
    ends = [to_axes.transform((0, last(series[ig])))[1] for ig in names]
    for i, (ig, y) in enumerate(zip(names, spread(ends, 0.026))):
        x = max(k for k, v in enumerate(series[ig]) if v)
        ax.annotate(ig, xy=(x, series[ig][x]), xycoords="data", xytext=(1.03, y), textcoords="axes fraction",
                    va="center", fontsize=8, color=colors(i % 10), annotation_clip=False,
                    arrowprops={"arrowstyle": "-", "color": colors(i % 10), "linewidth": 0.5, "alpha": 0.6})

    approximate = [i for i, r in enumerate(releases.values()) if r["approximate"]]
    note = "The last QA delta build for each release. A gap is a build that failed."
    if approximate:
        note += f" Times up to {versions[approximate[-1]]} are approximate."
    ax.set_title("IG build time by IG Publisher release", loc="left", fontsize=13, pad=24)
    ax.text(0, 1.012, note, transform=ax.transAxes, fontsize=9, color="#555555")
    ax.set_ylabel("Build time (minutes, log scale)")
    ax.set_xlabel("IG Publisher release")
    # no date or version of matplotlib in the file, so that it only changes when the plot does
    fig.savefig(output, bbox_inches="tight", metadata={"Software": None})


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Plots the IG build times of the IG Publisher releases.")
    parser.add_argument("--source", required=True, help="build-times.json")
    parser.add_argument("-o", "--output", required=True, help="the image to write")
    args = parser.parse_args()
    main(args.source, args.output)
