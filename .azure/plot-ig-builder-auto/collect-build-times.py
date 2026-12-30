#!/usr/bin/env python3
"""
Adds the IG build times of new IG Publisher releases to build-times.json, from the QA delta runs
(.github/workflows/delta.yml).

usage: collect-build-times.py [build-times.json]

The times of a release are the ones of the last QA delta run on master before it was released. If there wasn't one,
they come from the first run after it, which builds the IGs with the latest release as well, to compare with. If
there's neither, the release isn't in the file; it's looked for again the next time, as that run may still come.
Releases that are in the file already are left alone: delete one from the file to have it collected again.

A run records the times (build-times.json, in its all-igs artifact) since December 2026. For a run before that, a time
is the time of the job less what it usually takes to set up, and is marked as approximate; and whether the IG built is
only known if the run still has its artifact, which GitHub deletes after 90 days (otherwise the status is "unknown").

The environment variable GITHUB_TOKEN has to have a token that can read the repository: GitHub doesn't give artifacts to
anyone who isn't logged in.
"""
import io
import json
import os
import sys
import urllib.error
import urllib.request
import zipfile
from datetime import datetime

API = "https://api.github.com/repos/HL7/fhir-ig-publisher"
FIRST_RELEASE = "2026-05-23"  # 2.2.8: GitHub has no QA delta runs from before that
SETUP_SECONDS = 47            # the median of 30 jobs, which were from 34 to 57
JOB = "Generate and cache QA ("


def get(url):
    request = urllib.request.Request(url, headers={"Accept": "application/vnd.github+json"})
    # not to be sent on when an artifact redirects to where it's stored
    request.add_unredirected_header("Authorization", "Bearer " + os.environ["GITHUB_TOKEN"])
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def get_all(path, name):
    """all the pages of a list; name is the property that has the list, or None if the page is the list"""
    result, page = [], 1
    while True:
        content = json.loads(get(f"{API}/{path}{'&' if '?' in path else '?'}per_page=100&page={page}"))
        items = content[name] if name else content
        result.extend(items)
        if len(items) < 100:
            return result
        page += 1


def load_artifact(run):
    """the all-igs artifact of a run, or None if there isn't one (any more)"""
    for artifact in get_all(f"actions/runs/{run['id']}/artifacts", "artifacts"):
        if artifact["name"] == "all-igs" and not artifact["expired"]:
            try:
                return zipfile.ZipFile(io.BytesIO(get(artifact["archive_download_url"])))
            except urllib.error.HTTPError as e:
                # anything else, such as a token that isn't allowed to read artifacts, has to be fixed
                if e.code not in (404, 410):
                    raise
    return None


def seconds(job):
    start, end = (datetime.strptime(job[p], "%Y-%m-%dT%H:%M:%SZ") for p in ("started_at", "completed_at"))
    return int((end - start).total_seconds())


def approximate_times(run, artifact):
    """the times of a run that didn't record them, by ref"""
    result = {}
    for job in get_all(f"actions/runs/{run['id']}/jobs", "jobs"):
        if not job["name"].startswith(JOB) or job["conclusion"] != "success":
            continue
        ref, ig = job["name"][len(JOB):-1].split(", ")
        status = "unknown"
        if artifact:
            try:
                qa = artifact.read(f"{ref}/{ig.replace('/', '_')}.qa.compare.txt")
                status = "failed" if qa.startswith(b"IG Publish step failed") else "built"
            except KeyError:
                pass
        result.setdefault(ref, {})[ig] = {"status": status, "seconds": max(1, seconds(job) - SETUP_SECONDS)}
    return result


def load_run(run, cache):
    """the results of a run by ref, and whether the times are approximate"""
    if run["id"] not in cache:
        artifact = load_artifact(run)
        if artifact and "build-times.json" in artifact.namelist():
            record = json.loads(artifact.read("build-times.json"))
            cache[run["id"]] = ({s["ref"]: s["igs"] for s in (record["old"], record["new"])}, False)
        else:
            cache[run["id"]] = (approximate_times(run, artifact), True)
    return cache[run["id"]]


def usable(igs):
    """not a run that was stopped, or where something was wrong with most of the builds"""
    return bool(igs) and 2 * sum(ig["status"] in ("built", "unknown") for ig in igs.values()) >= len(igs)


def find(release, previous, following, runs, cache):
    before = [r for r in runs if previous["published_at"] < r["created_at"] < release["published_at"]]
    after = [r for r in runs if release["published_at"] < r["created_at"]
             and (following is None or r["created_at"] < following["published_at"])]
    for ref, source, candidates in (("master", "before", reversed(before)), (release["tag_name"], "after", after)):
        for run in candidates:
            results, approximate = load_run(run, cache)
            if usable(results.get(ref)):
                return {"date": release["published_at"][:10], "run": run["id"], "source": source,
                        "approximate": approximate, "igs": dict(sorted(results[ref].items()))}
    return None


def version_key(version):
    return [int(p) for p in version.split(".")]


def save(filename, data):
    """as JSON, with a line for each IG"""
    lines = ['{', '  "format-version": "1",', '  "releases": {']
    versions = sorted(data["releases"], key=version_key)
    for version in versions:
        release = data["releases"][version]
        lines.append(f'    {json.dumps(version)}: {{')
        lines.extend(f'      {json.dumps(k)}: {json.dumps(v)},' for k, v in release.items() if k != "igs")
        lines.append('      "igs": {')
        lines.append(",\n".join(f'        {json.dumps(k)}: {json.dumps(v)}' for k, v in release["igs"].items()))
        lines.append('      }')
        lines.append('    }' + ("," if version != versions[-1] else ""))
    lines.extend(['  }', '}', ''])
    with open(filename, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))


def main(filename):
    data = {"releases": {}}
    if os.path.exists(filename):
        with open(filename, encoding="utf-8") as f:
            data = json.load(f)
    releases = [r for r in get_all("releases", None) if not r["draft"] and not r["prerelease"]
                and all(p.isdigit() for p in r["tag_name"].split("."))]
    releases.sort(key=lambda r: r["published_at"])
    runs = [r for r in get_all("actions/workflows/delta.yml/runs", "workflow_runs")
            if r["status"] == "completed" and r["conclusion"] != "cancelled"]
    runs.sort(key=lambda r: r["created_at"])
    cache, added = {}, False
    for i, release in enumerate(releases):
        version = release["tag_name"]
        if i == 0 or release["published_at"] < FIRST_RELEASE or version in data["releases"]:
            continue
        found = find(release, releases[i - 1], releases[i + 1] if i + 1 < len(releases) else None, runs, cache)
        if found:
            data["releases"][version] = found
            save(filename, data)  # now, so that it isn't lost if GitHub fails on one of the others
            added = True
            print(f"{version}: added, from the run {found['source']} it ({found['run']})")
        else:
            print(f"{version}: there's no QA delta run with its times")
    if not added:
        print("Nothing to add")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    main(sys.argv[1])
