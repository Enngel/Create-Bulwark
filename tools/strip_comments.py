"""Remove the comments from source text. prepare_github.py uses it for the published copy."""
import ast
import io
import re
import tokenize

C_LIKE = (".java", ".gradle")
HASH = (".txt", ".yml", ".toml", ".properties", ".gitignore", ".gitattributes")
KEEP = {"gradlew", "gradlew.bat"}


def _cut(text, spans):
    out, last, touched = [], 0, []
    for start, end in spans:
        out.append(text[last:start])
        gone = text[start:end]
        before, after = text[start - 1:start], text[end:end + 1]
        glue = " " if re.match(r"\w", before) and re.match(r"\w", after) else ""
        touched.append((text.count("\n", 0, start), text.count("\n", 0, end)))
        out.append(glue + "\0" + "\n\0" * gone.count("\n"))
        last = end
    lines = ("".join(out) + text[last:]).split("\n")
    result, gap = [], None
    for line in lines:
        marked = "\0" in line
        if marked:
            line = re.sub(r"(?<=[(\[ ])\0+ ", "", line).replace("\0", "").rstrip()
            if not line:
                if gap is None:
                    gap = 0
                    while result and not result[-1].strip():
                        result.pop()
                        gap += 1
                    below = 0
                continue
        if gap is not None:
            if not line.strip():
                below += 1
                continue
            opens = not result or result[-1].rstrip().endswith(("{", "(", "[", ":", ","))
            closes = line.lstrip().startswith(("}", ")", "]"))
            result.extend([""] * (0 if opens or closes else max(gap, below)))
            gap = None
        result.append(line)
    if gap is not None:
        result.append("")
    return "\n".join(result)


def c_like(text):
    token = re.compile(r'"""(?:\\.|[^\\])*?"""|"(?:\\.|[^"\\\n])*"|' r"'(?:\\.|[^'\\\n])*'" r"|//[^\n]*|/\*.*?\*/", re.S)
    return _cut(text, [m.span() for m in token.finditer(text) if m[0].startswith(("//", "/*"))])


def lua(text):
    token = re.compile(r'"(?:\\.|[^"\\\n])*"|' r"'(?:\\.|[^'\\\n])*'" r"|(?:--)?\[(=*)\[.*?\]\1\]|--[^\n]*", re.S)
    return _cut(text, [m.span() for m in token.finditer(text) if m[0].startswith("--")])


def python(text):
    starts = [0]
    for line in text.split("\n"):
        starts.append(starts[-1] + len(line) + 1)
    spans = [(starts[t.start[0] - 1] + t.start[1], starts[t.end[0] - 1] + t.end[1])
             for t in tokenize.generate_tokens(io.StringIO(text).readline) if t.type == tokenize.COMMENT]
    rows = text.split("\n")

    def at(row, column):
        return starts[row - 1] + len(rows[row - 1].encode("utf-8")[:column].decode("utf-8"))

    tree, fill = ast.parse(text), []
    shown = "__doc__" in text
    for node in ast.walk(tree):
        body = getattr(node, "body", None)
        if not isinstance(body, list):
            continue
        for block in (body, getattr(node, "orelse", None), getattr(node, "finalbody", None)):
            if not isinstance(block, list):
                continue
            notes = [s for s in block if isinstance(s, ast.Expr) and isinstance(s.value, ast.Constant)
                     and isinstance(s.value.value, str)]
            if node is tree and shown:
                notes = notes[1:]
            for s in notes:
                span = at(s.lineno, s.col_offset), at(s.end_lineno, s.end_col_offset)
                (fill if len(notes) == len(block) and s is notes[0] else spans).append(span)
    marks = sorted([(a, b, "") for a, b in spans] + [(a, b, "pass") for a, b in fill], reverse=True)
    kept = []
    for a, b, new in marks:
        if new:
            text = text[:a] + new + text[b:]
            kept = [(x + len(new) - (b - a), y + len(new) - (b - a)) for x, y in kept]
        else:
            kept.append((a, b))
    return _cut(text, sorted(kept))


def hash_lines(text):
    return _cut(text, [m.span(1) for m in re.finditer(r"^[ \t]*(#[^\n]*)$", text, re.M)])


def strip(name, data):
    base = name.rsplit("/", 1)[-1]
    suffix = "." + base.rsplit(".", 1)[-1] if "." in base else ""
    way = (c_like if suffix in C_LIKE else python if suffix == ".py" else lua if suffix == ".lua"
           else hash_lines if suffix in HASH else None)
    if way is None or base in KEEP:
        return data
    text = data.decode("utf-8")
    crlf = "\r\n" in text
    text = way(text.replace("\r\n", "\n"))
    return (text.replace("\n", "\r\n") if crlf else text).encode("utf-8")
