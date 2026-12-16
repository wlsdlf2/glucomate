"""JaCoCo XML 리포트를 모듈별 커버리지 표(Markdown)로 바꾼다. CI job summary용.

사용: python3 jacoco_summary.py <jacocoTestReport.xml>
"""
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

BASE = "com/glucomate/"


def pct(covered, missed):
    total = covered + missed
    return "-" if total == 0 else f"{covered * 100 / total:.1f}%"


def counters(element):
    result = {}
    for counter in element.findall("counter"):
        result[counter.get("type")] = (int(counter.get("covered")), int(counter.get("missed")))
    return result


def main(path):
    root = ET.parse(path).getroot()
    modules = defaultdict(lambda: defaultdict(lambda: [0, 0]))

    for package in root.findall("package"):
        name = package.get("name")
        if not name.startswith(BASE):
            continue
        module = name[len(BASE):].split("/")[0]
        for kind, (covered, missed) in counters(package).items():
            modules[module][kind][0] += covered
            modules[module][kind][1] += missed

    total = counters(root)
    lines = [
        "## 테스트 커버리지 (JaCoCo)",
        "",
        "| 모듈 | 라인 | 분기 |",
        "| --- | ---: | ---: |",
    ]
    for module in sorted(modules):
        line = modules[module]["LINE"]
        branch = modules[module]["BRANCH"]
        lines.append(f"| {module} | {pct(*line)} | {pct(*branch)} |")
    line = total.get("LINE", (0, 0))
    branch = total.get("BRANCH", (0, 0))
    lines.append(f"| **전체** | **{pct(*line)}** | **{pct(*branch)}** |")
    lines.append("")
    lines.append("숫자 목표는 두지 않는다. 상세 리포트는 이 실행의 artifact `coverage-report`에서 내려받는다.")
    print("\n".join(lines))


if __name__ == "__main__":
    main(sys.argv[1])
