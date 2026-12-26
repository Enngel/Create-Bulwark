import json
import os
import shutil
import subprocess
import sys

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_sound_palette as pal
import gen_sounds as g

RANGES = (("field/collapse", -11, -9), ("field/overflow", -12.5, -10), ("field/layer_lost", -12.5, -10.5), ("emergency/discharge", -12.5, -10),
          ("machine/scram", -12.5, -10.5), ("field/hum", -19, -17), ("machine/loop", -19, -17), ("field/body_", -20, -17.5),
          ("field/rain", -26, -23), ("field/glass/rain", -26, -23), ("field/storm/rain", -26, -23), ("perk/", -18, -13),
          ("emergency/", -18, -13), ("mooring/", -18, -13), ("machine/", -18, -13), ("module/", -18, -13), ("", -19, -9.5))
MAX_KB, MAX_PEAK = 60, -0.3


def info(path, ffmpeg):
    probe = os.path.join(os.path.dirname(ffmpeg), os.path.basename(ffmpeg).lower().replace("ffmpeg", "ffprobe"))
    return subprocess.run([probe, "-v", "error", "-show_entries", "stream=sample_rate,channels", "-of", "csv=p=0", path],
                          capture_output=True, text=True).stdout.strip()


def share(x, lo, hi):
    s, f = np.abs(np.fft.rfft(x)) ** 2, np.fft.rfftfreq(len(x), 1 / g.SR)
    return 10 * np.log10(s[(f >= lo) & (f < hi)].sum() / s.sum() + 1e-12)


def seam(x):
    n = int(0.05 * g.SR)
    w = np.hanning(2 * n)

    def change(v, at):
        a, b = (np.log(np.abs(np.fft.rfft(v[s:s + 2 * n] * w))[2:300] + 1e-4) for s in (at - 2 * n, at))
        return float(np.mean(np.abs(a - b)))
    usual = np.median([change(x, at) for at in range(4 * n, len(x) - 4 * n, 5 * n)])
    return pal.seam_click(x), change(np.concatenate([x[-4 * n:], x[:4 * n]]), 4 * n) / usual


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    root = args[0] if args else "src/main/resources"
    ffmpeg = shutil.which("ffmpeg") or "ffmpeg"
    base = os.path.join(root, "assets", "create_bulwark")
    with open(os.path.join(base, "sounds.json"), encoding="utf-8") as f:
        events = json.load(f)
    with open(pal.MANIFEST, encoding="utf-8") as f:
        made = json.load(f)["files"]
    bad, rows, owner, total = [], [], {}, 0
    for lang in ("en_us", "es_es"):
        with open(os.path.join(base, "lang", lang + ".json"), encoding="utf-8") as f:
            texts = json.load(f)
        bad += ["%s: no text %s" % (lang, e["subtitle"]) for e in events.values() if "subtitle" in e and not texts.get(e["subtitle"])]
    for name, e in events.items():
        for s in e["sounds"]:
            owner.setdefault((s["name"] if isinstance(s, dict) else s).split(":")[1], name)
    here = {os.path.relpath(os.path.join(d, f), os.path.join(base, "sounds")).replace(os.sep, "/")[:-4]
            for d, _, fs in os.walk(os.path.join(base, "sounds")) for f in fs}
    bad += ["missing file %s" % f for f in sorted(set(owner) - here)] + ["no event plays %s" % f for f in sorted(here - set(owner))]
    for f in sorted(set(owner) & here):
        path = os.path.join(base, "sounds", f + ".ogg")
        x, form = g.decode(path, ffmpeg), info(path, ffmpeg)
        kb, peak, loud = os.path.getsize(path) / 1024, 20 * np.log10(np.max(np.abs(x)) + 1e-9), g.loudness(x)
        total += kb
        lo, hi = next((a, b) for p, a, b in RANGES if f.startswith(p))
        say = lambda text: bad.append("%s: %s" % (f, text))
        if form != "44100,1":
            say("is %s, not mono 44.1 kHz" % form)
        if peak > MAX_PEAK or np.any(np.abs(x) >= 1):
            say("peak %.1f dB" % peak)
        if not lo <= loud <= hi:
            say("loudness %.1f dB, wanted %.1f to %.1f" % (loud, lo, hi))
        if kb > MAX_KB:
            say("%.0f kB" % kb)
        note = ""
        if f in pal.LOOPS:
            want = pal.FILES[f][1] * g.SR
            click, flux = seam(x)
            harsh = share(x, 2000, 6000)
            note = "seam click %.0f dBFS, spectrum change x%.2f, 2-6 kHz %.0f dB" % (click, flux, harsh)
            if len(x) != want or click > -66 or flux > 1.6 or harsh > -28:
                say("loop: %d samples (want %d), %s" % (len(x), want, note))
        elif np.max(np.abs(x[-20:])) > 0.01:
            say("is cut off at %.3f" % np.max(np.abs(x[-20:])))
        m = made.get(f)
        src = "synthesised" if not m or not m["sources"] else "synthesised + %s (%d %%)" % ("/".join(m["sources"]), round(100 * m["recorded_share"]))
        rows.append("| `%s` | %s | %s | %.2f s | %.1f | %.1f | %.0f kB |%s" % (owner[f], f, src, len(x) / g.SR, loud, peak, kb, " " + note if note else ""))
    if "--table" in sys.argv:
        print("| Event | File | Source | Length | Loudness (dB) | Peak (dBFS) | Size |\n|---|---|---|---|---|---|---|")
        print("\n".join(rows))
    print("%d events, %d files, %.0f kB, %d problem(s)" % (len(events), len(here), total, len(bad)))
    print("\n".join(bad))
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
