"""Build offline copy text without modifying the annotated sources (Pygments, clang-format 21)."""
import hashlib
import json
import subprocess
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from pygments.lexers import get_lexer_by_name
from pygments.token import Comment

ASSETS = Path(__file__).resolve().parents[2] / "app/src/main/assets"
LEXERS = {"C++": "cpp", "C#": "csharp", "Python": "python", "JavaScript": "javascript",
          "TypeScript": "typescript", "Java": "java", "Shell": "bash", "Go": "go"}
STYLE = ("{BasedOnStyle: LLVM, Standard: c++17, IndentWidth: 4, AccessModifierOffset: -4, "
         "ColumnLimit: 100, AllowShortFunctionsOnASingleLine: Empty, SortIncludes: Never, "
         "AllowShortIfStatementsOnASingleLine: Never, PointerAlignment: Left}")


def key(language, text):
    return hashlib.sha256((language + "\n" + text).encode()).hexdigest()


def clean(language, text):
    lexer = get_lexer_by_name(LEXERS[language])
    parts = []
    for _, token, value in lexer.get_tokens_unprocessed(text + "\n"):
        if token in Comment and token not in Comment.Preproc and token not in Comment.PreprocFile and token not in Comment.Hashbang:
            value = " " + "\n" * value.count("\n")
        parts.append(value)
    result = "\n".join(line.rstrip() for line in "".join(parts).splitlines()).strip("\n")
    if language == "C++" and result.strip():
        result = subprocess.run(["clang-format", "-style=" + STYLE], input=result, text=True,
                                capture_output=True, check=True).stdout.strip("\n")
    return result


def sources():
    for file in sorted((ASSETS / "course").glob("*.json")):
        for block in json.loads(file.read_text()):
            if block[0] in ("solution", "snippet") and len(block) > 2 and block[2] in LEXERS:
                yield block[2], block[1]
    for row in json.loads((ASSETS / "catalog.json").read_text())["solutions"]:
        if row["code"].strip():
            yield "C++", row["code"]


if __name__ == "__main__":
    inputs = sorted(set(sources()))
    with ThreadPoolExecutor(4) as pool:
        copies = {key(*pair): result for pair, result in zip(inputs, pool.map(lambda p: clean(*p), inputs))}
    empty = [p for p in inputs if not copies[key(*p)].strip()]
    print(len(inputs), "unique snippets,", len(empty), "empty after stripping", empty[:1])
    (ASSETS / "clipboard.json").write_text(json.dumps(copies, ensure_ascii=False, indent=1) + "\n")
