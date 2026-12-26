import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "docs" / "CONFIG.md"
HEAD = """# Configuration

Written by `tools/gen_config_docs.py` from the files the game creates. Do not edit this page by hand.

- **Server:** `config/create_bulwark-server.toml`. It holds the rules and applies to everybody on the server. A single-player world uses it too.
- **Client:** `config/create_bulwark-client.toml`. It changes only what you see and hear.

The game reads a changed file again without a restart. Keep a copy before you change numbers that decide fights or energy. What each shield type, perk and damage type does is not here but in data packs: see [data formats](../DATA_FORMATS.md).
"""


INTERNAL = re.compile(r"\b(?:[A-Z]{2,4}-\d+|D\d{2}|0\.\d+\.\d+|20\d\d-\d\d-\d\d)\b|owner's (?:measure|decision)")


def tidy(text):
    mark = INTERNAL.search(text)
    if mark:
        sys.exit(f"internal note '{mark.group()}' in a config comment: {text}")
    text = text.replace("|", "\\|").replace("<", "&lt;").strip()
    return text[:1].upper() + text[1:]


def read(path):
    section, notes, facts, rows, about, changed = "", [], {}, {}, {}, []
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line.startswith("#"):
            fact = re.match(r"#\s*(Default|Range|Allowed Values):\s*(.*)", line)
            if fact:
                facts[fact.group(1)] = fact.group(2)
            else:
                notes.append(line[1:].strip())
        elif line.startswith("["):
            section = line.strip("[]")
            about[section], rows[section], notes, facts = tidy(" ".join(notes)), [], [], {}
        elif "=" in line:
            key, value = (x.strip() for x in line.split("=", 1))
            if facts.get("Default", value).strip('"') != value.strip('"'):
                changed.append(f"{section}.{key} = {value}, default {facts['Default']}")
            limits = facts.get("Range") or facts.get("Allowed Values") or ""
            rows.setdefault(section, []).append((key, value, limits.replace(" ~ ", " to "), tidy(" ".join(notes))))
            notes, facts = [], {}
    return about, rows, changed


def table(title, path):
    about, rows, changed = read(path)
    if changed:
        sys.exit(f"{path.name} is not untouched:\n  " + "\n  ".join(changed))
    out = [f"\n## {title}\n"]
    for section, entries in rows.items():
        if not entries:
            continue
        out.append(f"### {section or 'general'}\n")
        if about.get(section):
            out.append(about[section] + "\n")
        out.append("| Setting | Default | Limits | What it does |\n| --- | --- | --- | --- |")
        out += [f"| `{k}` | {v} | {r} | {c} |" for k, v, r, c in entries]
        out.append("")
    return "\n".join(out), sum(map(len, rows.values()))


folder = Path(sys.argv[1])
server, n = table("Server", folder / "create_bulwark-server.toml")
client, m = table("Client", folder / "create_bulwark-client.toml")
OUT.write_text(HEAD + server + client.rstrip("\n") + "\n", encoding="utf-8", newline="\n")
print(f"{n} server and {m} client settings")
