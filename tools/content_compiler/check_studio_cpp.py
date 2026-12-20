"""Syntax check the bundled implementations as independent LeetCode C++17 classes."""
from pathlib import Path
import json
import subprocess
from concurrent.futures import ThreadPoolExecutor

ROOT = Path(__file__).resolve().parents[2]
COURSE = ROOT / 'app/src/main/assets/course'
SHARED = Path(__file__).resolve().parent / 'stubs'
API = {174:'node_138',175:'node_430',176:'node_138',300:'node_116',301:'node_116',
       312:'node_quad',328:'node_116',334:'node_116',430:'node_graph'}


def check(batch):
    lines = ['#include <bits/stdc++.h>', 'using namespace std;']
    for name in ('list_node', 'tree_node','employee','master_stub','mountain_array_stub','bad_version_stub','guess_stub'):
        lines.append(f'#include "leetcode_{name}.hpp"')
    for number, count, code in batch:
        lines.append(f'namespace p{number}_{count} {{')
        if number==388:
            lines.append("struct Interval {int start,end; Interval(int s,int e): start(s),end(e){} };")
        elif number==328:
            lines.append("struct Node {int val; Node *left, *right, *parent;};")
        elif number in API:
            lines.append((SHARED / f'leetcode_{API[number]}.hpp').read_text().replace('#pragma once',''))
        lines.extend([f'#line 1 "Problem-{number}-solution-{count}"',code,'}'])
    result = subprocess.run(['g++','-std=c++17','-fsyntax-only','-fmax-errors=40','-Werror=return-type',
                             '-I',str(SHARED),'-x','c++','-'],input='\n'.join(lines),text=True,capture_output=True)
    return result.returncode,result.stderr


if __name__=='__main__':
    all_code = []
    index = json.loads((COURSE/'index.json').read_text())['problems']
    for p in index:
        blocks = json.loads((COURSE/(p['id']+'.json')).read_text())
        implementations = [b for b in blocks if b[0]=='solution']
        assert implementations and all(b[2]=='C++' for b in implementations)
        all_code.extend((p['number'],i,b[1]) for i,b in enumerate(implementations,1))
    errors = 0
    with ThreadPoolExecutor(max_workers=2) as pool:
        for status,log in pool.map(check,[all_code[i:i+120] for i in range(0,len(all_code),120)]):
            if log:
                print(log,flush=True)
            errors += int(status!=0)
    print(f'{len(all_code)} C++ implementations across {len(index)} problems, {errors} failed batches.')
    raise SystemExit(bool(errors))
