import sys, pathlib, statistics
d, n = pathlib.Path(sys.argv[1]), int(sys.argv[2])
runs = {v: [(d / f"{v}-{i}.txt").read_text(encoding="utf-8").splitlines() for i in range(1, n + 1)] for v in ("old", "new")}
found = [[l for l in t if l.startswith("R ")] for v in runs.values() for t in v]
assert found[0], "no searches recorded"
print("searches compared:", len(found[0]), "with hits:", sum(l.split("|")[1] != "0" for l in found[0]))
print("same results in every old and new run:", all(f == found[0] for f in found))
names = [l.split()[1] for l in runs["old"][0] if l.startswith("T ")]
for k in names:
    row = [k]
    for v in runs:
        x = [float(l.split()[2]) for t in runs[v] for l in t if l.startswith(f"T {k} ")]
        row.append(f"{v} median {statistics.median(x):g} (range {min(x):g} to {max(x):g})")
    print(" | ".join(row))
sys.exit(0 if all(f == found[0] for f in found) else 1)
