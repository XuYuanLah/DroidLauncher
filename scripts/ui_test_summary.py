"""Prints a Markdown summary of the instrumented test results (JUnit XML) for the CI job summary.

Usage: python3 scripts/ui_test_summary.py app/build/outputs/androidTest-results
"""
import pathlib
import sys
import xml.etree.ElementTree as ET


def main(root: str) -> None:
    files = sorted(pathlib.Path(root).rglob("TEST-*.xml"))
    if not files:
        print("### UI tests\nNo results found: the tests did not run (see the build log).")
        return
    total = failed = skipped = 0
    failures = []
    for f in files:
        for case in ET.parse(f).getroot().iter("testcase"):
            total += 1
            name = f"{case.get('classname', '').rsplit('.', 1)[-1]}.{case.get('name')}"
            problem = case.find("failure")
            if problem is None:
                problem = case.find("error")
            if case.find("skipped") is not None:
                skipped += 1
            elif problem is not None:
                failed += 1
                text = (problem.text or problem.get("message") or "").strip()
                failures.append((name, "\n".join(text.splitlines()[:80])))
    passed = total - failed - skipped
    print("### UI tests")
    print(f"{passed} passed, {failed} failed, {skipped} skipped, {total} in all.")
    for name, text in failures:
        print(f"\n#### ❌ {name}\n```\n{text}\n```")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "app/build/outputs/androidTest-results")
