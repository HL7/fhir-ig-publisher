#!/usr/bin/env python3
"""
Summarises the IG builds of a QA delta run as a Markdown table: whether each IG built with the old and the new
IG Publisher, and how long it took.

usage: summarise-builds.py [artifacts folder] [igs.json] [old ref] [new ref] [json file]

The table goes to the standard output, and the same results go to the json file, as data. The plot of the build times
per release is made from that: see .azure/plot-ig-builder-auto/collect-build-times.py

For each IG, the artifacts folder has a folder with these files for each IG Publisher ref:
  build.[ref].txt       "built" or "failed", and the seconds the publisher ran for (publish-ig-and-cache-qa)
  qa.compare.[ref].txt  the QA, or if the build failed, why
An IG that has neither had a job that failed outright, or was stopped. It's listed, as "no result".
"""
import json
import os
import sys

FAILED = "IG Publish step failed: "

# Times vary: the runners aren't all the same, and the terminology server is shared. Two builds of an IG have often
# differed by half as much again, so only a bigger difference than that is pointed out
RATIO = 2
SECONDS = 60


def read(folder, name):
    try:
        with open(os.path.join(folder, name), encoding="utf-8", errors="replace") as f:
            return f.read().strip()
    except FileNotFoundError:
        return None


def load(folder, ref):
    """returns the status (built, failed or no result), the time in seconds (or None), and why it failed"""
    record = (read(folder, f"build.{ref}.txt") or "").split()
    qa = read(folder, f"qa.compare.{ref}.txt")
    reason = qa[len(FAILED):] if qa and qa.startswith(FAILED) else None
    if len(record) == 2:
        return record[0], int(record[1]), reason
    if qa is None:
        return "no result", None, None
    return "failed" if reason else "built", None, reason


def minutes(seconds):
    return "" if seconds is None else f"{seconds // 60}:{seconds % 60:02d}"


def times(ratio):
    return f"{ratio:.1f}x"


def difference(old, new):
    """what stands out between the two builds, or nothing"""
    if old[0] != new[0]:
        return f"was {old[0]}, now {new[0]}"
    if old[0] == "no result":
        return "no result from either"
    if old[0] == "failed" and old[2] != new[2]:
        return "fails for a different reason"
    if old[0] == "built" and old[1] is not None and new[1] is not None and abs(new[1] - old[1]) >= SECONDS:
        if new[1] >= old[1] * RATIO:
            return f"{times(new[1] / max(old[1], 1))} slower"
        if old[1] >= new[1] * RATIO:
            return f"{times(old[1] / max(new[1], 1))} faster"
    return ""


def cell(text):
    return text.replace("|", "\\|").replace("\n", " ")


def data(rows, i):
    return {r[0]: {"status": r[i][0], "seconds": r[i][1]} for r in rows}


def main(artifacts, igs, old_ref, new_ref, json_file):
    with open(igs, encoding="utf-8") as f:
        names = json.load(f)
    rows = []
    for name in names:
        folder = os.path.join(artifacts, name.replace("/", "_"))
        old, new = load(folder, old_ref), load(folder, new_ref)
        rows.append((name, old, new, difference(old, new)))

    with open(json_file, "w", encoding="utf-8") as f:
        json.dump({"old": {"ref": old_ref, "igs": data(rows, 1)}, "new": {"ref": new_ref, "igs": data(rows, 2)}}, f, indent=2)

    print("# QA Delta: IG builds\n")
    print(f"Old: IG Publisher {old_ref}. New: IG Publisher {new_ref}.\n")
    for title, i in (("Old", 1), ("New", 2)):
        print(f"* {title}: {sum(r[i][0] == 'built' for r in rows)} of {len(rows)} IGs built")
    both = [r for r in rows if all(b[0] == "built" and b[1] is not None for b in r[1:3])]
    if both:
        old_total, new_total = (sum(r[i][1] for r in both) for i in (1, 2))
        change = round(100 * (new_total - old_total) / max(old_total, 1))
        print(f"* Total time for the {len(both)} IGs that built with both: {minutes(old_total)} -> {minutes(new_total)} ({change:+d}%)")
    print("\nTimes are minutes:seconds, for the IG Publisher only. They vary from run to run, so a time is pointed out only "
          f"if it's {RATIO} times the other, and different by {SECONDS} seconds or more.\n")
    print("| IG | Old | Old time | New | New time | Difference |")
    print("|---|---|---:|---|---:|---|")
    for name, old, new, diff in sorted(rows, key=lambda r: not r[3]):  # what stands out comes first
        print(f"| {name} | {old[0]} | {minutes(old[1])} | {new[0]} | {minutes(new[1])} | {diff} |")

    failures = [(r[0], title, r[i][2]) for r in rows for title, i in (("old", 1), ("new", 2)) if r[i][0] == "failed"]
    if failures:
        print("\n## Why builds failed\n")
        print("| IG | Publisher | Reason |")
        print("|---|---|---|")
        for name, title, reason in failures:
            print(f"| {name} | {title} | {cell(reason or 'not recorded')} |")


if __name__ == "__main__":
    if len(sys.argv) != 6:
        sys.exit(__doc__)
    main(*sys.argv[1:])
