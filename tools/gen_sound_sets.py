import json
import os
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import sound_table as st

SCHEMA_REF = "../../../../../../../docs/schema/sound_set.schema.json"


def all_sets():
    out = {"default": st.DEFAULT_SET}
    out.update(st.STYLE_SETS)
    return out


def validate():
    known = set(st.EVENTS)
    for k in st.KEYS:
        assert "field." + k in known, "no built-in fallback event field.%s" % k
    for name, s in all_sets().items():
        for k, v in s.items():
            assert k in st.KEYS, "%s: unknown key %s" % (name, k)
            ns, _, path = v.partition(":")
            assert ns and path, "%s.%s: '%s' is not namespace:path" % (name, k, v)
            if ns == st.NS:
                assert path in known, "%s.%s: no sound event %s" % (name, k, v)


def build(name, s):
    return {"$schema": SCHEMA_REF, "schema": 1,
            "sounds": {k: s[k] for k in st.KEYS if k in s}}


def sounds_json():
    out = {}
    for name, e in st.EVENTS.items():
        refs = []
        for f in e["files"]:
            ref = "%s:%s" % (st.NS, f)
            refs.append({"name": ref, "attenuation_distance": e["attenuation"]} if "attenuation" in e else ref)
        sub = e.get("subtitle", name)
        out[name] = {"sounds": refs} if sub is None else {"subtitle": "subtitles.%s.%s" % (st.NS, sub), "sounds": refs}
    return out


def write(root, put=None):
    validate()
    todo = [(os.path.join("assets", st.NS, "sounds.json"), sounds_json())]
    todo += [(os.path.join("assets", st.NS, "create_bulwark", "sound_set", name + ".json"), build(name, s))
             for name, s in all_sets().items()]
    for rel, obj in todo:
        if put:
            put(rel, obj)
        else:
            path = os.path.join(root, rel)
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, "w", encoding="utf-8", newline="\n") as f:
                json.dump(obj, f, indent=2, ensure_ascii=False)
                f.write("\n")
    return len(todo)


if __name__ == "__main__":
    print("wrote %d files" % write(sys.argv[1] if len(sys.argv) > 1 else "src/main/resources"))
