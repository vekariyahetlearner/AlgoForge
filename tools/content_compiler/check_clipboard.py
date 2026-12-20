"""Check clipboard coverage, literal handling and C++17 syntax for both solution libraries."""
import json
from concurrent.futures import ThreadPoolExecutor

import check_studio_cpp as studio
from build_clipboard import ASSETS, clean, key, sources

assert clean("C++", '#include <vector>\nint/**/x; // end') == '#include <vector>\nint x;'
assert clean("C++", 'auto s=R"tag(// literal)tag"; // end') == 'auto s = R"tag(// literal)tag";'
assert clean("Python", 'x = "# text"  # comment') == 'x = "# text"'
copies = json.loads((ASSETS / "clipboard.json").read_text())
assert set(copies) == {key(*p) for p in sources()}
assert all(text.strip() for text in copies.values())
for language, source in sources():
    if language == "C++":
        copy = copies[key(language,source)]
        assert "//" not in copy.replace("http://tinyurl.com/", "") and "/*" not in copy, copy

PID_NODE_HEADERS = {
    "p02-s12-011": "leetcode_node_430.hpp",
    "p02-s12-012": "leetcode_node_138.hpp",
    "p03-s21-029": "leetcode_node_116.hpp",
    "p03-s21-030": "leetcode_node_116.hpp",
    "p03-s21-041": "leetcode_node_quad.hpp",
    "p05-s28-008": "leetcode_node_graph.hpp",
    "p05-s28-010": "leetcode_employee.hpp",
}


codes = []
for problem in json.loads((studio.COURSE / "index.json").read_text())["problems"]:
    blocks = json.loads((studio.COURSE / (problem["id"] + ".json")).read_text())
    for i, block in enumerate(blocks):
        if block[0] == "solution":
            codes.append((problem["number"], i, copies[key("C++", block[1])]))
for i, row in enumerate(json.loads((ASSETS / "catalog.json").read_text())["solutions"]):
    code = copies[key("C++", row["code"])]
    header = PID_NODE_HEADERS.get(row["problemId"])
    if header and header != "leetcode_employee.hpp":
        code = (studio.SHARED / header).read_text().replace("#pragma once", "") + "\n" + code
    # Additional judge-defined types in the alternate library.
    code = {
        "p02-s12-010": "struct Node { int val; Node *next; Node(int); };",
        "p03-s22-015": "struct Node { int val; Node *left, *right, *parent; };",
        "p03-s22-021": "struct Node { int val; Node *left, *right; };",
        "p04-s25-015": "struct Interval { int start, end; Interval(int,int); };",
    }.get(row["problemId"], "") + "\n" + code
    codes.append((1000 + i, 0, code))

with ThreadPoolExecutor(2) as pool:
    results = pool.map(studio.check, [codes[i:i+120] for i in range(0,len(codes),120)])
    errors = [log for status, log in results if status]
    assert not errors, "\n".join(errors)
print(f"{len(copies)} clipboard entries, {len(codes)} C++17 solutions passed")
