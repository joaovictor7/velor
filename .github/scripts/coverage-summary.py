import pathlib
import sys
import xml.etree.ElementTree as ElementTree

REPORT = "build/reports/kover/reportAll.xml"


def counters(path):
    found = {}
    for counter in ElementTree.parse(path).getroot().findall("counter"):
        covered = int(counter.get("covered"))
        found[counter.get("type")] = (covered, covered + int(counter.get("missed")))
    return found


def cell(found, kind):
    covered, total = found.get(kind, (0, 0))
    if total == 0:
        return "-"
    return f"{covered * 100 / total:.1f}% ({covered}/{total})"


def row(name, found):
    return f"| {name} | {cell(found, 'LINE')} | {cell(found, 'BRANCH')} |"


root = pathlib.Path(sys.argv[1])
total = counters(root / REPORT)
modules = []
for path in sorted(root.glob(f"**/{REPORT}")):
    module = path.relative_to(root).parts[:-4]
    if module:
        modules.append((":" + ":".join(module), counters(path)))

print("### Test coverage (Android host tests)")
print()
print("| Module | Lines | Branches |")
print("| --- | --- | --- |")
print(row("**Total**", total))
for name, found in modules:
    if found:
        print(row(f"`{name}`", found))
print()
print("Each module row counts only the tests of that module; the total counts every test.")
