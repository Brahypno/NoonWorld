"""Cache public Chinese game text shards used for Chinese copy review.

Run with Python 3 and curl. The ignored cache stays outside mod resources.
No page crawling, concurrency or redirects. HTTP errors stop the run.
"""
import json
import re
import subprocess
import time
from pathlib import Path

CACHE = Path(__file__).resolve().parents[1] / "docs" / "reckoner"
BASE = "https://www.reckonermob.club/data/"
DELAY = 15


def collection(relative):
    target = CACHE / relative.removeprefix("organized/")
    if relative == "organized/index.json":
        target = CACHE / "organized-index.json"
    if target.is_file():
        return json.loads(target.read_bytes())
    target.parent.mkdir(parents=True, exist_ok=True)
    marker = CACHE / ".last-request"
    if marker.exists():
        time.sleep(max(0, DELAY - (time.time() - marker.stat().st_mtime)))
    print("GET", relative, flush=True)
    for pause in (0, 60, 180, 600):
        if pause:
            print(f"Network error. Waiting {pause}s before retry.", flush=True)
            time.sleep(pause)
        marker.touch()
        try:
            response = subprocess.run(
                ["curl", "--disable", "--fail", "--silent", "--show-error", "--compressed",
                 "--max-time", "120", "--max-filesize", "67108864", "--user-agent",
                 "NoonWorld-local-text-review/1.0", BASE + relative],
                stdout=subprocess.PIPE,
            )
        finally:
            marker.touch()
        if response.returncode not in (6, 7, 28):
            break
    response.check_returncode()
    data = json.loads(response.stdout)
    temporary = target.with_suffix(".part")
    temporary.write_bytes(response.stdout)
    temporary.replace(target)
    return data


def main():
    CACHE.mkdir(parents=True, exist_ok=True)
    index = collection("organized/index.json")
    priority = ["cs-memories", "boh-memories", "boh-books", "cs-books",
                "boh-skills", "cs-skills", "boh-actions", "cs-actions"]
    groups = {}
    for key, record in index.items():
        path = record["dataFile"]
        if not re.fullmatch(r"organized/game-[01]-[0-9]+\.json", path):
            raise ValueError("Unknown public file path")
        groups.setdefault(path, []).append(key)
    order = {name: rank for rank, name in enumerate(priority)}

    def rank(path):
        return min(order.get(index[k]["category"], len(order)) for k in groups[path])

    counts = {}
    for i, path in enumerate(sorted(groups, key=rank), 1):
        data = collection(path)
        for key in groups[path]:
            if key not in data:
                raise ValueError(f"{path} missing {key}")
            cat = index[key]["category"]
            counts[cat] = counts.get(cat, 0) + 1
        print(f"{i}/{len(groups)} {path}", flush=True)
    print("Complete", sum(counts.values()), counts)


if __name__ == "__main__":
    main()
