import argparse
import hashlib
import json
import os
import shutil
import sys

import numpy as np

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_sounds as g

SR = g.SR
HERE = os.path.dirname(os.path.abspath(__file__))
MANIFEST = os.path.join(HERE, "sound_manifest.json")
LICENCE = "Pixabay Content License"


def _src(file, sha256, title, author, published, page):
    return {"file": file, "sha256": sha256, "title": title, "author": author, "published": published,
            "id": file.rsplit("-", 1)[1].split(".")[0], "url": "https://pixabay.com/sound-effects/" + page + "/",
            "licence": LICENCE}


SOURCES = {
    "beam": _src("kalle_kula-teleportation-beam-112787.mp3",
                 "ea4019b14c631ef4e8911f8bc58ac8a0ac9313cb7b9e82db3c429c7d82e142e8", "Teleportation beam", "Kalle_Kula", "2022-06-06",
                 "film-special-effects-teleportation-beam-112787"),
    "stars": _src("kitsunemusic-sci-fi-ambience-stars-are-blinking-270037.mp3",
                 "4b12a384fed6b9ece444ebba239bf884603327b0ddb0678a19bab5c609a083b1", "Sci-Fi Ambience - Stars Are Blinking",
                  "KitsuneMusic", "2024-11-29", "film-special-effects-sci-fi-ambience-stars-are-blinking-270037"),
    "circuits": _src("gregorquendel-sci-fi-sound-effect-designed-circuits-hum-24-200825.mp3",
                 "97470b680fb08c693433ded9ad2a239f3218ccd600894de08b701f61face0104",
                     "Sci-Fi Sound Effect - Designed Circuits - Hum 24", "GregorQuendel", "2024-04-08",
                     "film-special-effects-sci-fi-sound-effect-designed-circuits-hum-24-200825"),
    "whoosh": _src("rescopicsound-cinematic-designed-sci-fi-whoosh-transition-nexawave-228295.mp3",
                 "1ab09f917f98f8a8177c373da32e8b0be57719bcec1c27bed17b9946b1438bd9",
                   "Cinematic Designed Sci-Fi Whoosh - Transition - NexaWave", "RescopicSound", "2024-07-31",
                   "film-special-effects-cinematic-designed-sci-fi-whoosh-transition-nexawave-228295"),
    "flyby": _src("rescopicsound-sci-fi-weapon-projectile-flyby-plasma-02-233853.mp3",
                 "5926364ea61ee4d23956f6cab7e5ccf15d419b56842b3f894f162c19a7f1b507",
                  "Sci-Fi Weapon - Projectile - Flyby Plasma 02", "RescopicSound", "2024-08-21",
                  "film-special-effects-sci-fi-weapon-projectile-flyby-plasma-02-233853"),
    "chime": _src("dragon-studio-futuristic-transition-499653.mp3",
                 "5e2e9e6743e81efb8dc3a738567b24f067e1c045819ef2df82f56d1f35c290f4", "Futuristic Transition", "DRAGON-STUDIO",
                  "2026-03-12", "technology-futuristic-transition-499653"),
    "jump": _src("dragon-studio-sci-fi-portal-jump-04-416161.mp3",
                 "ccae72774ee44c47c574e027fa99132a8d689fef742c1c0c0675f1b1e9ef6541", "Sci-fi Portal Jump 04", "DRAGON-STUDIO",
                 "2025-10-13", "film-special-effects-sci-fi-portal-jump-04-416161"),
    "swipe": _src("dragon-studio-sci-fi-swipe-405451.mp3",
                 "8e3764f027c94ee166b8d5ed6c89341b83f7523758a948ee9ab2afefed6a90a0", "Sci-Fi Swipe", "DRAGON-STUDIO", "2025-09-17",
                  "film-special-effects-sci-fi-swipe-405451"),
}

MAJOR, STATE, WARN, CUE, SMALL, BODY, LOOP = -10.0, -12.5, -14.0, -16.0, -17.0, -18.5, -18.0

C4, D4, E4, G4, A4, C5, D5, E5, G5, C6, G6 = (261.63, 293.66, 329.63, 392.0, 440.0, 523.25, 587.33, 659.25, 783.99, 1046.5,
                                              1567.98)


class Library:
    def __init__(self, folder, ffmpeg):
        self.folder, self.ffmpeg, self.cache = folder, ffmpeg, {}

    def get(self, key):
        if self.folder is None:
            return None
        if key not in self.cache:
            s = SOURCES[key]
            path = os.path.join(self.folder, s["file"])
            if not os.path.isfile(path):
                sys.exit("missing recording %s (use --synth to build without recordings)" % path)
            with open(path, "rb") as fh:
                digest = hashlib.sha256(fh.read()).hexdigest()
            if digest != s["sha256"]:
                sys.exit("%s is not the file the palette was made with (sha256 %s)" % (path, digest))
            self.cache[key] = g.decode(path, self.ffmpeg)
        return self.cache[key]


def level(x, db=-12.0):
    return x * 10 ** ((db - g.loudness(x)) / 20)


def respeed(x, rate):
    if rate == 1.0:
        return x
    if rate > 1:
        x = g.filt(x, None, SR * 0.45 / rate)
    return np.interp(np.arange(0, len(x) - 1, rate), np.arange(len(x)), x)


class Mix:
    def __init__(self, name, dur, lib):
        self.name, self.lib, self.r = name, lib, g.R(name)
        self.synth, self.rec, self.used = np.zeros(int(dur * SR)), np.zeros(int(dur * SR)), []

    @property
    def n(self):
        return len(self.synth)

    def add(self, x, at=0.0, gain=1.0):
        g.place(self.synth, x, at, gain)
        return self

    def layer(self, key, span, at, db, alt, lo=None, hi=None, rate=1.0, reverse=False, fade=(0.02, 0.1), shape=None):
        src = self.lib.get(key)
        dur = (span[1] - span[0]) / rate
        if src is None:
            x = alt(dur)
        else:
            x = respeed(src[int(span[0] * SR):int(span[1] * SR)], rate)
            x = x[::-1].copy() if reverse else x.copy()
            self.used.append(key)
        x = g.fade(g.filt(x, lo, hi), *fade)
        if shape is not None:
            x = x * np.interp(np.linspace(0, 1, len(x)), np.linspace(0, 1, len(shape)), shape)
        g.place(self.synth if src is None else self.rec, level(x, db), at, 1.0)
        return self

    def share(self):
        a, b = (float(np.sum(g._kweight(v) ** 2)) for v in (self.synth, self.rec))
        return b / (a + b) if a + b > 0 else 0.0

    def out(self, target, fout=0.04):
        return g.master(self.synth + self.rec, target, fout=fout)


def brass(r, dur, f, decay=0.3):
    return g.modal(r, dur, f, g.BRASS_SOFT, decay, attack=0.002, hi=4500)


def clunk(r, f=120, dur=0.3, plate=340, bright=2600):
    x = g.osc(dur, f * 1.15, f, (1, 0.3), 0.045)
    g.place(x, g.nburst(r, 0.12, 60, 700, 0.025), 0, 0.5)
    g.place(x, g.modal(r, dur * 0.9, plate, g.PLATE, 0.05, hi=bright), 0.001, 0.32)
    return x


def latch(r, pitch=1.0):
    x = g.zeros(0.12)
    g.place(x, g.tk(r, 0.006, 900 * pitch, 5200 * pitch), 0.0, 0.8)
    g.place(x, g.modal(r, 0.09, 760 * pitch, g.PLATE, 0.02, hi=4200), 0.0, 0.25)
    g.place(x, g.tk(r, 0.006, 700 * pitch, 3800 * pitch), 0.034, 0.55)
    return x


def ratchet(r, dur, gap0, gap1, pitch=1.0):
    x, t = g.zeros(dur), 0.0
    while t < dur - 0.02:
        u = t / dur
        g.place(x, g.tk(r, 0.008, 700 * pitch, 3600 * pitch), t, r.uniform(0.5, 0.75))
        g.place(x, g.modal(r, 0.04, 520 * pitch, g.PLATE, 0.012, hi=3000), t, 0.16)
        t += gap0 * (gap1 / gap0) ** u
    return x


def steam(r, dur, band0, band1, attack, decay):
    x = g.tv_band(r.standard_normal(int(dur * SR)), lambda u: band0[0] * (band1[0] / band0[0]) ** u,
                  lambda u: band0[1] * (band1[1] / band0[1]) ** u)
    return x * g.env(dur, decay, attack)


def rush(r, up=0.55, lo=90, hi=1800):
    def make(dur):
        peak = lambda u: 1 - abs(u - up) / max(up, 1 - up)
        x = g.tv_band(r.standard_normal(int(dur * SR)), lambda u: lo, lambda u: lo * 2 + (hi - lo * 2) * max(0.0, peak(u)) ** 2)
        return x * np.interp(np.linspace(0, 1, len(x)), [0, up, 1], [0, 1, 0]) ** 2
    return make


def shimmer(r, freqs, width=0.012):
    def make(dur):
        x = g.zeros(dur)
        for i, f in enumerate(freqs):
            x += g.bn(r, dur, f * (1 - width), f * (1 + width)) / (1 + 0.35 * i) / np.sqrt(f * width)
        return x
    return make


def drone(dur, f0, f1, rise=1.5, hi=1600):
    x = g.sweep(dur, f0, f1, (1, 0.5, 0.33, 0.2, 0.1))
    u = np.linspace(0, 1, len(x))
    x = x * (u ** rise * np.clip((1 - u) * dur / 0.07, 0, 1) if rise > 0 else (1 - u) ** -rise)
    return g.filt(x, 40, hi)


def activate(m):
    r = m.r
    m.add(clunk(r, 105), 0, 0.5)
    m.add(ratchet(r, 1.55, 0.13, 0.030), 0.08, 0.55)
    m.add(drone(1.75, 65.4, 261.6), 0.08, 0.34)
    m.layer("beam", (9.6, 11.3), 0.12, -19, shimmer(r, (520, 960, 1500, 1830), 0.06), 350, 3200, fade=(0.9, 0.12))
    m.layer("whoosh", (0.45, 1.55), 0.72, -16, rush(r, 0.95), 70, 1600, fade=(0.5, 0.06))
    m.add(brass(r, 0.75, C5, 0.3), 1.72, 0.42)
    m.add(brass(r, 0.75, G4, 0.3), 1.72, 0.25)
    m.add(clunk(r, 78, 0.35, 260), 1.72, 0.6)
    return STATE


def deactivate(m):
    r = m.r
    m.add(clunk(r, 125), 0, 0.75)
    m.add(latch(r, 0.8), 0.07, 0.4)
    m.add(drone(1.25, 261.6, 58, -1.4), 0.03, 0.42)
    m.layer("whoosh", (1.45, 2.6), 0.03, -17, rush(r, 0.05, 80, 1200), 70, 1400, fade=(0.03, 0.5))
    m.add(ratchet(r, 0.8, 0.045, 0.16, 0.85), 0.2, 0.3)
    m.add(clunk(r, 70, 0.3, 220, 1500), 1.12, 0.32)
    return STATE - 1


def online(m):
    r = m.r
    for i, f in enumerate((C5, E5, G5)):
        m.add(brass(r, 1.0, f, 0.33), 0.03 + i * 0.13, 0.5)
    m.add(clunk(r, 88, 0.3, 300), 0.0, 0.45)
    m.add(g.osc(1.1, 130.8, None, (1, 0.5, 0.2), 0.4, 0.12), 0.05, 0.4)
    m.layer("chime", (0.02, 0.95), 0.12, -19, shimmer(r, (G6, G6 * 0.94)), 1200, 3000, fade=(0.08, 0.35))
    return STATE


def overflow(m):
    r = m.r
    m.add(g.nburst(r, 0.05, 500, 7500, 0.009), 0, 0.9)
    m.add(g.osc(0.5, 980, 165, (1, 0.4, 0.2), 0.15), 0.006, 0.55)
    m.add(g.arc(r, 0.55, 96, 0.1, 90, 2200) * g.env(0.55, 0.16), 0.03, 0.4)
    m.layer("jump", (0.30, 0.86), 0.0, -15, lambda d: g.osc(d, 62, 40, (1, 0.3), 0.18), 35, 900, fade=(0.004, 0.25))
    m.add(g.crackle(r, 0.6, 90, 8, 1800, 7000) * g.env(0.6, 0.25), 0.06, 0.16)
    return MAJOR - 1


def layer_lost(m):
    r = m.r
    m.add(g.nburst(r, 0.03, 700, 7500, 0.006), 0, 0.8)
    m.add(g.osc(0.5, 300, 82, (1, 0.5), 0.15), 0.005, 0.7)
    for _ in range(10):
        m.add(g.modal(r, 0.25, r.uniform(1500, 2900), g.GLASS, 0.05), r.uniform(0.02, 0.36), 0.075)
    m.layer("whoosh", (5.15, 5.95), 0.02, -17, rush(r, 0.2), 90, 2400, fade=(0.02, 0.35))
    m.add(brass(r, 0.6, E4, 0.25), 0.2, 0.32)
    return MAJOR - 1.5


def collapse(m):
    r = m.r
    m.add(g.nburst(r, 0.06, 300, 7000, 0.012), 0, 0.7)
    for _ in range(26):
        at = r.random() ** 2 * 0.75
        m.add(g.modal(r, 0.22, r.uniform(1300, 3000), g.GLASS, 0.045), at, 0.085)
        m.add(g.tk(r, 0.006, 2000, 7500), at + r.uniform(0, 0.03), 0.22)
    m.layer("jump", (0.30, 1.3), 0.0, -11.5, lambda d: g.osc(d, 58, 38, (1, 0.4), 0.3), 32, 700, fade=(0.004, 0.5))
    m.layer("whoosh", (10.75, 12.9), 0.04, -15, rush(r, 0.03, 60, 1500), 60, 1800, fade=(0.03, 1.2))
    m.add(drone(1.9, 392, 41, -1.7), 0.05, 0.5)
    m.add(ratchet(r, 1.15, 0.035, 0.24, 0.75), 0.55, 0.4)
    m.add(steam(r, 1.1, (900, 5200), (500, 1800), 0.03, 0.4), 1.05, 0.1)
    m.add(clunk(r, 62, 0.4, 190, 1400), 1.98, 0.75)
    m.add(latch(r, 0.7), 2.12, 0.3)
    return MAJOR


def reflect(m):
    r = m.r
    m.add(g.osc(0.3, 392, 1175, (1, 0.35), 0.13, 0.004), 0, 0.42)
    m.layer("flyby", (1.42, 2.05), 0.0, -14, rush(r, 0.1, 150, 2600), 120, 4200, reverse=False, fade=(0.004, 0.3))
    m.add(brass(r, 0.6, G5, 0.2), 0.03, 0.34)
    m.add(brass(r, 0.6, C6, 0.16), 0.075, 0.2)
    m.add(clunk(r, 150, 0.2, 420), 0, 0.28)
    return STATE


def hit_heavy(v):
    def make(m):
        r = m.r
        f = (66, 72, 61)[v]
        m.add(g.osc(0.7, f, f * 0.55, (1, 0.35), 0.2), 0, 1.0)
        m.add(g.nburst(r, 0.5, 45, 650, 0.1), 0, 0.75)
        m.add(g.nburst(r, 0.2, 1500, 6000, 0.03), 0.003, 0.2)
        m.add(g.modal(r, 0.9, (118, 126, 109)[v], g.PLATE, 0.22, hi=1500), 0.004, 0.3)
        m.add(brass(r, 0.9, (C5, D5, G4)[v], 0.28), 0.012, 0.13)
        m.layer("jump", (0.36, 0.95), 0.0, -17, lambda d: g.osc(d, f, f * 0.6, (1, 0.3), 0.2), 45, 1600,
                rate=(1.0, 1.12, 0.9)[v], fade=(0.004, 0.3))
        return STATE + 0.7
    return make


def lens_click(m):
    r = m.r
    for i in range(3):
        m.add(latch(r, 1.0 + 0.06 * i), i * 0.055, 0.8 - 0.12 * i)
    m.add(g.modal(r, 0.26, 1568, g.GLASS, 0.07), 0.17, 0.2)
    return CUE


def low_energy(m):
    r = m.r
    m.add(latch(r, 0.75), 0, 0.5)
    m.add(brass(r, 0.55, G4, 0.16), 0.02, 0.45)
    m.add(brass(r, 0.65, E4, 0.2), 0.24, 0.5)
    m.add(latch(r, 0.65), 0.24, 0.35)
    m.add(drone(0.75, 165, 98, -1.0, 700), 0.05, 0.3)
    m.layer("circuits", (4.0, 4.7), 0.05, -23, lambda d: g.osc(d, 90, 82, (1, 0.6, 0.4)), 70, 900, fade=(0.05, 0.4))
    return WARN - 1


def redistribute(m):
    r = m.r
    m.add(latch(r, 0.9), 0, 0.6)
    m.layer("whoosh", (5.2, 5.75), 0.02, -17, rush(r, 0.6, 120, 1900), 110, 2200, rate=1.15, fade=(0.12, 0.15))
    m.add(g.osc(0.45, 131, 196, (1, 0.5, 0.25), 0.25, 0.06), 0.03, 0.4)
    m.add(clunk(r, 110, 0.22, 330), 0.42, 0.4)
    return CUE


def repel(v):
    def make(m):
        r = m.r
        f = (147, 165)[v]
        m.add(g.osc(0.32, f, f * 1.5, (1, 0.35, 0.1), 0.1, 0.008), 0, 0.8)
        m.add(g.bn(r, 0.3, 200, 1300) * g.env(0.3, 0.07, 0.012), 0, 0.28)
        m.layer("swipe", (0.14, 0.44), 0.0, -23, rush(r, 0.5, 600, 2600), 500, 3000, rate=0.95 + 0.1 * v, fade=(0.05, 0.12))
        return SMALL
    return make


def body_dome(v):
    def make(m):
        r = m.r
        f = (73.4, 82.4)[v]
        m.add(g.modal(r, 1.1, f, ((1, 1, 1), (2.02, 0.5, 0.7), (3.01, 0.3, 0.5), (4.6, 0.12, 0.3)), 0.34, 0.03), 0, 0.8)
        m.add(g.bn(r, 0.9, 60, 420) * g.env(0.9, 0.22, 0.05), 0.02, 0.3)
        m.add(brass(r, 0.8, f * 4, 0.3), 0.09, 0.07)
        return BODY
    return make


def body_bubble(v):
    def make(m):
        t = g.t_axis(0.75)
        f = (174.6, 196.0)[v]
        ph = 2 * np.pi * np.cumsum(f * (1 + 0.16 * np.exp(-t / 0.2) * np.sin(2 * np.pi * (9.5 + v) * t))) / SR
        m.add((np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.1 * np.sin(3 * ph)) * g.env(0.75, 0.17, 0.012), 0, 0.7)
        m.add(g.bn(m.r, 0.5, 300, 1100) * g.env(0.5, 0.1, 0.03), 0, 0.1)
        return BODY
    return make


def body_hull(v):
    def make(m):
        r = m.r
        f = (131, 147)[v]
        m.add(g.modal(r, 0.55, f, g.PLATE, 0.11, hi=1800), 0, 0.7)
        m.add(g.osc(0.3, 88, 70, (1, 0.3), 0.07), 0, 0.5)
        for i in range(3):
            m.add(g.modal(r, 0.12, r.uniform(480, 760), g.PLATE, 0.02, hi=2600), 0.05 + i * r.uniform(0.035, 0.06), 0.13)
        return BODY
    return make


def periodic(freq, dur):
    return round(freq * dur) / dur


def tone(dur, f, amp, detune=0.0):
    t = g.t_axis(dur)
    a = np.sin(2 * np.pi * periodic(f, dur) * t)
    return amp * (a if not detune else 0.7 * a + 0.3 * np.sin(2 * np.pi * (periodic(f, dur) + max(1, round(detune * dur)) / dur) * t))


def bed(r, dur, lo, hi, tilt=0.8):
    n = int(dur * SR)
    f = np.fft.rfftfreq(n, 1 / SR)
    spec = np.zeros(len(f), dtype=complex)
    b = (f > lo * 0.5) & (f < hi * 2)
    mag = 1 / (1 + (lo / f[b]) ** 4) / (1 + (f[b] / hi) ** 4) / f[b] ** tilt
    spec[b] = np.exp(1j * r.uniform(0, 2 * np.pi, b.sum())) * mag
    x = np.fft.irfft(spec, n)
    return x / np.sqrt(np.mean(x * x))


def loop_layer(m, key, span, db, alt, lo, hi, rate=1.0):
    n, src = m.n, m.lib.get(key)
    if src is None:
        x = alt
        into = m.synth
    else:
        x = respeed(src[int(span[0] * SR):int(span[1] * SR)], rate)
        k = min(len(x) // 2, int(1.5 * SR))
        while len(x) < n + k:
            u = np.linspace(0, 1, k)
            x = np.concatenate([x[:-k], x[-k:] * np.sqrt(1 - u) + x[:k] * np.sqrt(u), x[k:]])
        u = np.linspace(0, 1, k)
        tail = x[n:n + k]
        x = x[:n].copy()
        x[:k] = x[:k] * np.sqrt(u) + tail * np.sqrt(1 - u)
        into = m.rec
        m.used.append(key)
    x = g.fft_filter(x, lo, hi)
    e = np.sqrt(np.maximum(1e-12, np.fft.irfft(np.fft.rfft(x * x) * (np.fft.rfftfreq(n, 1 / SR) < 1.2), n)))
    x = x / np.maximum(e, 0.25 * np.mean(e))
    into += level(x, db)
    return m


def sway(dur, cycles, depth_db, phase=0.0):
    return 10 ** (depth_db * np.sin(2 * np.pi * cycles * g.t_axis(dur) / dur + phase) / 20)


def hum_dome(m):
    d = m.n / SR
    x = tone(d, 65.4, 0.8, 0.25) + tone(d, 130.8, 0.7, 0.4) + tone(d, 196, 0.3, 0.25) + tone(d, 261.6, 0.16) + tone(d, 392, 0.05)
    m.add(level((x + 0.10 * bed(m.r, d, 90, 500)) * sway(d, 2, 0.8), -18))
    loop_layer(m, "stars", (1.0, 13.5), -24, bed(m.r, d, 180, 520), 120, 600, C4 / D4)
    return LOOP


def hum_bubble(m):
    d = m.n / SR
    x = tone(d, 98, 0.8, 0.4) + tone(d, 196, 0.6, 0.6) + tone(d, 293.7, 0.25, 0.4) + tone(d, 392, 0.12, 0.6)
    m.add(level(x * sway(d, 3, 1.4) + 0.08 * bed(m.r, d, 200, 900) * sway(d, 3, 3, 1.5), -18))
    loop_layer(m, "beam", (9.5, 13.6), -28, bed(m.r, d, 450, 1300), 380, 1500)
    return LOOP


def hum_hull(m):
    d = m.n / SR
    x = tone(d, 49, 0.7) + tone(d, 98, 0.8, 0.25) + tone(d, 147, 0.45) + tone(d, 245, 0.18, 0.25) + tone(d, 343, 0.07)
    m.add(level(x + 0.14 * bed(m.r, d, 70, 420), -18))
    loop_layer(m, "circuits", (0.6, 3.7), -23, bed(m.r, d, 60, 420), 60, 700, 49 / 45)
    return LOOP


def hum_strained(m):
    d = m.n / SR
    x = tone(d, 61.7, 0.8, 0.75) + tone(d, 123.5, 0.7, 1.25) + tone(d, 185, 0.35, 0.75) + tone(d, 247, 0.2, 1.25)
    m.add(level(x * sway(d, 6, 1.8) + 0.12 * bed(m.r, d, 90, 700), -18))
    loop_layer(m, "circuits", (0.6, 3.7), -22, bed(m.r, d, 70, 500) * sway(d, 6, 3), 70, 900, 61.7 / 45)
    return LOOP


def hum_critical(m):
    d = m.n / SR
    x = tone(d, 55, 0.9, 0.5) + tone(d, 110, 0.8, 1.5) + tone(d, 155.6, 0.35, 1.0) + tone(d, 220, 0.2, 1.5)
    m.add(level(x * sway(d, 12, 2.6) * sway(d, 28, 0.8) + 0.16 * bed(m.r, d, 90, 800) * sway(d, 12, 3, 1.0), -18))
    sparks = g.zeros(d)
    for t in np.arange(0.5, d - 0.5, 0.62):
        g.place(sparks, g.crackle(m.r, 0.1, 90, 20, 900, 3000) * g.env(0.1, 0.03), t + m.r.uniform(-0.2, 0.2), 1.0)
    m.add(level(sparks, -33))
    return LOOP


def machine_loop(m):
    d = m.n / SR
    x = tone(d, 58.3, 0.7, 0.33) + tone(d, 116.7, 0.7, 0.33) + tone(d, 175, 0.3) + tone(d, 350, 0.09, 0.67) * sway(d, 12, 2)
    m.add(level(x + 0.16 * bed(m.r, d, 100, 700) * sway(d, 12, 2.0), -18))
    loop_layer(m, "circuits", (0.6, 3.7), -25, bed(m.r, d, 80, 600), 80, 900, 58.3 / 45)
    return LOOP


def machine_loop_heavy(m):
    d = m.n / SR
    x = tone(d, 41.2, 0.8) + tone(d, 82.4, 0.9, 0.33) + tone(d, 123.6, 0.45, 0.33) + tone(d, 206, 0.14)
    m.add(level(x + 0.2 * bed(m.r, d, 70, 380), -18))
    m.add(level(bed(m.r, d, 350, 1100, 0.6) * sway(d, 6, 3.5), -29))
    loop_layer(m, "stars", (2.0, 12.0), -25, bed(m.r, d, 110, 330), 90, 480, E4 / D4)
    strokes = g.zeros(d)
    for i in range(int(d)):
        g.place(strokes, g.osc(0.3, 70, 52, (1, 0.3), 0.07, 0.015), i + 0.35, 1.0)
    m.add(level(strokes, -23))
    return LOOP


def perk_hit_cap(v):
    def make(m):
        m.add(clunk(m.r, (92, 104)[v], 0.35, (230, 260)[v], 2000), 0, 0.8)
        m.add(latch(m.r, 0.7), 0.05, 0.5)
        m.add(brass(m.r, 0.4, G4, 0.1), 0.012, 0.16)
        return CUE
    return make


def perk_deep_skirt(m):
    r = m.r
    m.add(g.osc(0.6, 74, 43, (1, 0.4), 0.16), 0, 0.9)
    m.add(g.bn(r, 0.7, 50, 330) * g.env(0.7, 0.17, 0.01), 0, 0.55)
    for _ in range(9):
        m.add(g.tk(r, 0.01, 300, 1500), r.uniform(0.08, 0.5), r.uniform(0.08, 0.2))
    return CUE + 1


def perk_sentry(m):
    r = m.r
    m.add(latch(r, 1.1), 0, 0.5)
    m.add(brass(r, 0.55, D5, 0.16), 0.05, 0.3)
    m.add(brass(r, 0.6, A4 * 2, 0.18), 0.17, 0.24)
    m.layer("swipe", (0.05, 0.5), 0.02, -25, rush(r, 0.5, 700, 3000), 600, 3500, fade=(0.1, 0.2))
    return CUE


def perk_hearth(m):
    r = m.r
    for f, a in ((130.8, 0.5), (196, 0.4), (261.6, 0.32), (329.6, 0.2)):
        m.add(g.osc(1.3, f, None, (1, 0.25, 0.08), 0.5, 0.16), 0, a)
    m.layer("stars", (4.0, 5.16), 0.0, -23, lambda d: g.bn(r, d, 200, 600), 160, 800, rate=C4 / D4, fade=(0.3, 0.7))
    m.add(g.crackle(r, 0.9, 14, 6, 500, 2600) * g.env(0.9, 0.5, 0.05), 0.15, 0.06)
    return CUE - 1


def perk_second_dawn(m):
    r = m.r
    m.add(clunk(r, 84, 0.3, 250), 0, 0.5)
    m.add(drone(1.25, 98, 196, 1.2, 900), 0.04, 0.4)
    m.layer("beam", (11.2, 12.7), 0.05, -20, shimmer(r, (510, 960, 1500), 0.06), 300, 2400, fade=(0.8, 0.3))
    m.layer("chime", (0.02, 0.9), 0.85, -21, shimmer(r, (G6, G6 * 0.94)), 1200, 2800, fade=(0.12, 0.4))
    m.add(brass(r, 0.8, C5, 0.3), 1.02, 0.34)
    m.add(brass(r, 0.8, G5, 0.3), 1.2, 0.3)
    return WARN + 0.5


def perk_cool_hits(v):
    def make(m):
        r = m.r
        m.add(steam(r, 0.55, (700, 3200), (350, 1300), 0.02, 0.15), 0, 0.45)
        m.add(g.osc(0.35, (294, 330)[v], (220, 247)[v], (1, 0.3), 0.12, 0.01), 0, 0.25)
        m.layer("swipe", (0.2, 0.6), 0.0, -24, rush(r, 0.2, 500, 2500), 450, 3000, rate=0.85, fade=(0.03, 0.25))
        return SMALL
    return make


def perk_elastic(v):
    def make(m):
        t = g.t_axis(0.6)
        f0 = (165, 147)[v]
        f = f0 * (1 - 0.35 * np.exp(-t / 0.05)) * (1 + 0.07 * np.exp(-t / 0.22) * np.sin(2 * np.pi * 7 * t))
        ph = 2 * np.pi * np.cumsum(f) / SR
        m.add((np.sin(ph) + 0.4 * np.sin(2 * ph) + 0.15 * np.sin(3 * ph)) * g.env(0.6, 0.18, 0.015), 0, 0.7)
        m.layer("whoosh", (4.75, 5.3), 0.0, -21, rush(m.r, 0.7, 100, 900), 90, 1100, reverse=True, fade=(0.02, 0.2))
        return CUE
    return make


def perk_memory(m):
    r = m.r
    for i, f in enumerate((G4, G4, G4 * 2)):
        m.add(latch(r, 1.0), i * 0.085, 0.4)
        m.add(brass(r, 0.45, f, 0.12), i * 0.085, 0.26 + 0.05 * i)
    return CUE


def perk_feather(v):
    def make(m):
        r = m.r
        m.add(g.bn(r, 0.45, 120, 900) * g.env(0.45, 0.1, 0.03), 0, 0.4)
        m.add(g.osc(0.4, (196, 220)[v], (131, 147)[v], (1, 0.25), 0.12, 0.02), 0, 0.5)
        m.layer("swipe", (0.12, 0.5), 0.0, -26, rush(r, 0.4, 500, 2200), 450, 2600, rate=0.8, fade=(0.08, 0.2))
        return SMALL
    return make


def perk_chain_blast(v):
    def make(m):
        r = m.r
        for i in range(4):
            m.add(clunk(r, (112, 122)[v] - 8 * i, 0.18, 360 - 25 * i, 1900), i * 0.042, 0.65 * 0.78 ** i)
        m.add(g.nburst(r, 0.3, 60, 420, 0.06), 0, 0.4)
        return CUE
    return make


def perk_ram_energy(m):
    r = m.r
    m.add(g.osc(0.5, 86, 48, (1, 0.45), 0.12), 0, 0.9)
    m.add(g.modal(r, 0.9, 98, g.PLATE, 0.2, hi=1500), 0.002, 0.55)
    m.add(g.nburst(r, 0.2, 90, 1200, 0.03), 0, 0.4)
    m.add(ratchet(r, 0.4, 0.05, 0.075, 0.7), 0.2, 0.45)
    m.add(clunk(r, 72, 0.3, 210, 1500), 0.6, 0.45)
    m.layer("jump", (0.36, 0.9), 0.0, -18, lambda d: g.osc(d, 60, 42, (1, 0.3), 0.15), 40, 900, fade=(0.004, 0.3))
    return WARN


def perk_slipstream(m):
    r = m.r
    m.layer("flyby", (0.75, 1.95), 0.0, -17, rush(r, 0.6, 120, 1500), 110, 2200, fade=(0.45, 0.4))
    m.add(g.osc(1.0, 98, 147, (1, 0.4, 0.15), 0.6, 0.35), 0.08, 0.35)
    m.add(g.bn(r, 1.1, 250, 1500) * g.hump(1.1, 2), 0.03, 0.12)
    m.add(latch(r, 0.9), 0.02, 0.2)
    return SMALL


def perk_dock(m):
    r = m.r
    m.add(clunk(r, 96, 0.3, 280), 0, 0.7)
    m.add(clunk(r, 88, 0.3, 255), 0.19, 0.6)
    m.add(ratchet(r, 0.42, 0.06, 0.06, 0.9), 0.36, 0.38)
    m.add(steam(r, 0.6, (500, 2400), (300, 1100), 0.03, 0.16), 0.42, 0.13)
    m.add(brass(r, 0.6, C5, 0.2), 0.78, 0.2)
    return CUE


def perk_silent(m):
    r = m.r
    m.add(drone(0.95, 196, 65, -1.2, 600), 0, 0.5)
    m.layer("whoosh", (0.35, 1.4), 0.0, -20, rush(r, 0.1, 70, 700), 60, 800, reverse=True, fade=(0.03, 0.6))
    m.add(latch(r, 0.6), 0.78, 0.28)
    m.add(clunk(r, 66, 0.25, 190, 900), 0.8, 0.24)
    return CUE - 1


def perk_silent_end(m):
    r = m.r
    m.add(latch(r, 0.8), 0, 0.4)
    m.add(drone(0.55, 82, 196, 0.8, 900) * np.interp(np.linspace(0, 1, int(0.55 * SR)), [0, 0.8, 1], [1, 1, 0]), 0.02, 0.45)
    m.layer("swipe", (0.0, 0.45), 0.08, -22, rush(r, 0.6, 500, 2600), 450, 3000, fade=(0.12, 0.12))
    return CUE


def cell_in(m):
    r = m.r
    m.add(g.bn(r, 0.16, 500, 2400) * g.hump(0.16), 0, 0.14)
    m.add(clunk(r, 118, 0.26, 420), 0.13, 0.7)
    m.add(latch(r, 0.95), 0.25, 0.6)
    m.add(brass(r, 0.4, C5, 0.1), 0.27, 0.15)
    return CUE


def cell_out(m):
    r = m.r
    m.add(latch(r, 1.05), 0, 0.6)
    m.add(clunk(r, 135, 0.2, 470), 0.07, 0.45)
    m.add(g.bn(r, 0.2, 450, 2200) * g.hump(0.2), 0.1, 0.16)
    m.add(brass(r, 0.35, G4, 0.08), 0.02, 0.1)
    return SMALL


def cell_charged(m):
    r = m.r
    m.add(latch(r, 0.9), 0, 0.45)
    m.add(brass(r, 0.6, C5, 0.18), 0.02, 0.36)
    m.add(brass(r, 0.65, G5, 0.2), 0.12, 0.3)
    m.layer("chime", (0.05, 0.65), 0.03, -24, shimmer(r, (G6, G6 * 0.94)), 1200, 2800, fade=(0.08, 0.3))
    return CUE


def discharge(m):
    r = m.r
    m.add(clunk(r, 88, 0.35, 240, 2200), 0, 0.9)
    m.add(g.nburst(r, 0.05, 600, 5200, 0.009), 0, 0.35)
    m.add(g.osc(0.75, 65, 131, (1, 0.6, 0.35, 0.2), 0.35, 0.05), 0.02, 0.7)
    m.layer("whoosh", (0.75, 1.95), 0.02, -13.5, rush(r, 0.3, 80, 2000), 70, 2200, fade=(0.12, 0.6))
    m.layer("beam", (9.6, 10.7), 0.08, -20, shimmer(r, (520, 960, 1500), 0.06), 350, 2800, fade=(0.1, 0.8))
    for f, a in ((130.8, 0.4), (196, 0.34), (261.6, 0.24)):
        m.add(g.osc(0.95, f, None, (1, 0.3, 0.1), 0.4, 0.1), 0.42, a)
    m.add(brass(r, 0.8, C5, 0.28), 0.48, 0.2)
    m.add(latch(r, 0.8), 0.95, 0.25)
    return MAJOR - 1


def link_receive(m):
    r = m.r
    m.layer("swipe", (0.0, 0.62), 0.0, -19, rush(r, 0.65, 400, 2800), 380, 3600, rate=0.9, fade=(0.2, 0.15))
    m.add(g.osc(0.55, 98, 196, (1, 0.5, 0.2), 0.4, 0.2), 0.06, 0.4)
    m.add(clunk(r, 100, 0.3, 300), 0.56, 0.6)
    m.add(brass(r, 0.6, G4, 0.2), 0.58, 0.26)
    m.add(brass(r, 0.6, C5, 0.2), 0.66, 0.22)
    return WARN


def m_startup(m):
    r = m.r
    m.add(clunk(r, 98), 0, 0.7)
    m.add(ratchet(r, 1.2, 0.12, 0.04, 0.9), 0.12, 0.5)
    m.add(drone(1.45, 41, 116.7, 1.1, 900), 0.1, 0.5)
    m.layer("circuits", (0.05, 1.5), 0.12, -20, lambda d: g.osc(d, 60, 90, (1, 0.6, 0.4)), 60, 900, fade=(0.8, 0.25))
    m.add(clunk(r, 80, 0.3, 250), 1.4, 0.5)
    return STATE - 1.5


def m_shutdown(m):
    r = m.r
    m.add(latch(r, 0.8), 0, 0.5)
    m.add(clunk(r, 104), 0.05, 0.55)
    m.add(drone(1.3, 116.7, 36, -1.3, 800), 0.06, 0.55)
    m.add(ratchet(r, 1.0, 0.05, 0.2, 0.8), 0.15, 0.4)
    m.add(steam(r, 0.5, (450, 1900), (300, 900), 0.03, 0.13), 0.9, 0.1)
    return STATE - 2


def m_vent(v):
    def make(m):
        r = m.r
        m.add(clunk(r, (140, 128)[v], 0.2, 480), 0, 0.45)
        m.add(steam(r, 1.05, (380, 3600), (260, 1300), 0.05, 0.36), 0.03, 0.42)
        m.layer("swipe", (0.1, 0.75), 0.03, -20, rush(r, 0.25, 350, 2600), 320, 3200, rate=(0.62, 0.7)[v], fade=(0.06, 0.6))
        m.add(clunk(r, 110, 0.2, 380), (0.98, 0.94)[v], 0.22)
        return WARN - 0.5
    return make


def m_scram(m):
    r = m.r
    m.add(clunk(r, 68, 0.4, 180, 1600), 0, 0.9)
    m.add(ratchet(r, 0.22, 0.02, 0.03, 0.8), 0.03, 0.5)
    m.add(drone(1.5, 116.7, 41, -1.0, 700), 0.05, 0.35)
    for i in range(3):
        t = g.t_axis(0.3)
        for f, a in ((A4, 0.5), (A4 * 0.7492, 0.45)):
            h = sum(np.sin(2 * np.pi * f * k * t) / k ** 1.6 for k in (1, 2, 3, 4, 5))
            m.add(g.filt(h, 150, 2400) * np.minimum(1, t / 0.03) * np.clip((0.3 - t) / 0.09, 0, 1), 0.3 + i * 0.42, a * 0.62)
    return MAJOR - 1.5


def m_link_lost(m):
    r = m.r
    m.add(latch(r, 0.9), 0, 0.5)
    m.add(brass(r, 0.45, C5, 0.13), 0.01, 0.38)
    m.add(brass(r, 0.5, A4 * 0.944, 0.15), 0.17, 0.38)
    m.layer("chime", (0.1, 0.7), 0.1, -23, shimmer(r, (240, 1300)), 200, 1800, rate=0.8, reverse=True, fade=(0.1, 0.05))
    for t in (0.62, 0.74, 0.93):
        m.add(latch(r, 0.7), t, 0.24)
    return WARN - 0.5


def m_link_found(m):
    r = m.r
    m.add(latch(r, 0.7), 0, 0.24)
    m.add(latch(r, 0.95), 0.1, 0.5)
    m.add(brass(r, 0.5, G4, 0.14), 0.1, 0.34)
    m.add(brass(r, 0.6, C5, 0.18), 0.24, 0.36)
    m.add(clunk(r, 110, 0.22, 330), 0.24, 0.26)
    return CUE


def m_strain(v):
    def make(m):
        r = m.r
        t = g.t_axis(0.95)
        f = (52, 47, 56)[v] * (1 - 0.22 * np.sin(np.pi * t / 0.95)) * (1 + 0.02 * np.sin(2 * np.pi * (11 + v) * t))
        ph = np.cumsum(f) / SR
        saw = 2 * (ph % 1) - 1
        m.add(g.filt(saw, 45, 620) * g.hump(0.95, 0.8), 0, 0.55)
        m.add(g.filt(r.standard_normal(len(t)) * np.maximum(0, saw), 200, 1000) * g.hump(0.95), 0, 0.2)
        m.add(latch(r, 0.65), (0.4, 0.52, 0.34)[v], 0.45)
        return SMALL
    return make


def m_latch(v):
    def make(m):
        m.add(latch(m.r, (0.85, 0.95)[v]), 0, 0.8)
        m.add(clunk(m.r, (150, 165)[v], 0.16, 520), 0.03, 0.35)
        return SMALL
    return make


def mooring_join(m):
    r = m.r
    m.add(g.bn(r, 0.24, 350, 1700) * g.hump(0.24, 1.5), 0, 0.13)
    m.add(clunk(r, 102, 0.3, 310), 0.2, 0.75)
    m.add(ratchet(r, 0.26, 0.055, 0.05, 0.85), 0.31, 0.5)
    m.add(clunk(r, 122, 0.24, 390), 0.57, 0.6)
    m.add(steam(r, 0.6, (260, 1100), (420, 2300), 0.12, 0.2), 0.58, 0.14)
    m.add(g.osc(0.6, 82, 123, (1, 0.4, 0.15), 0.3, 0.1), 0.6, 0.3)
    m.add(brass(r, 0.5, C5, 0.13), 0.6, 0.15)
    return CUE + 1


def mooring_release(m):
    r = m.r
    m.add(latch(r, 0.8), 0, 0.55)
    m.add(ratchet(r, 0.14, 0.045, 0.045, 0.9), 0.05, 0.4)
    m.add(clunk(r, 128, 0.2, 400), 0.2, 0.5)
    m.add(steam(r, 0.42, (500, 3000), (260, 1000), 0.008, 0.11), 0.2, 0.3)
    m.add(g.osc(0.35, 131, 82, (1, 0.4), 0.11, 0.01), 0.21, 0.3)
    m.add(clunk(r, 84, 0.26, 240, 1500), 0.52, 0.42)
    return CUE + 0.5


FILES = {}


def _reg(stem, recipe, dur, variants=1):
    if variants == 1:
        FILES[stem] = (recipe, dur)
    else:
        for i in range(variants):
            FILES["%s%d" % (stem, i + 1)] = (recipe(i), dur)


for _a in (
        ("field/activate", activate, 2.5), ("field/deactivate", deactivate, 1.45), ("field/online", online, 1.3),
        ("field/overflow", overflow, 0.75), ("field/layer_lost", layer_lost, 0.85), ("field/collapse", collapse, 2.4),
        ("field/reflect", reflect, 0.7), ("field/hit_heavy", hit_heavy, 1.0, 3), ("module/lens_click", lens_click, 0.45),
        ("field/low_energy", low_energy, 0.9), ("field/redistribute", redistribute, 0.7), ("field/repel", repel, 0.34, 2),
        ("field/body_dome", body_dome, 1.1, 2), ("field/body_bubble", body_bubble, 0.75, 2), ("field/body_hull", body_hull, 0.55, 2),
        ("field/hum", hum_dome, 8.0), ("field/hum_bubble", hum_bubble, 8.0), ("field/hum_hull", hum_hull, 8.0),
        ("field/hum_strained", hum_strained, 8.0), ("field/hum_critical", hum_critical, 8.0),
        ("perk/hit_cap", perk_hit_cap, 0.42, 2), ("perk/deep_skirt", perk_deep_skirt, 0.75), ("perk/sentry", perk_sentry, 0.8),
        ("perk/hearth", perk_hearth, 1.35), ("perk/second_dawn", perk_second_dawn, 2.0), ("perk/cool_hits", perk_cool_hits, 0.6, 2),
        ("perk/elastic", perk_elastic, 0.62, 2), ("perk/memory", perk_memory, 0.65), ("perk/feather", perk_feather, 0.5, 2),
        ("perk/chain_blast", perk_chain_blast, 0.4, 2), ("perk/ram_energy", perk_ram_energy, 0.95),
        ("perk/slipstream", perk_slipstream, 1.2), ("perk/dock", perk_dock, 1.4), ("perk/silent", perk_silent, 1.1),
        ("perk/silent_end", perk_silent_end, 0.6),
        ("emergency/cell_in", cell_in, 0.65), ("emergency/cell_out", cell_out, 0.42), ("emergency/cell_charged", cell_charged, 0.75),
        ("emergency/discharge", discharge, 1.45), ("emergency/link_receive", link_receive, 1.25),
        ("mooring/join", mooring_join, 1.25), ("mooring/release", mooring_release, 0.8),
        ("machine/startup", m_startup, 1.75), ("machine/shutdown", m_shutdown, 1.5), ("machine/vent", m_vent, 1.2, 2),
        ("machine/scram", m_scram, 1.65), ("machine/link_lost", m_link_lost, 1.05), ("machine/link_found", m_link_found, 0.85),
        ("machine/strain", m_strain, 0.95, 3), ("machine/latch", m_latch, 0.2, 2),
        ("machine/loop", machine_loop, 6.0), ("machine/loop_heavy", machine_loop_heavy, 6.0)):
    _reg(*_a)

LOOPS = {f for f in FILES if f.startswith("field/hum") or f.startswith("machine/loop")}


def seam_click(x):
    return 20 * np.log10(max(abs(x[0] - 2 * x[-1] + x[-2]), abs(x[-1] - 2 * x[0] + x[1])) + 1e-9)


def write_loop(x, ogg, ffmpeg, wav=None):
    best, cut, n, busy = 0.0, 0, len(x), np.abs(np.diff(x, prepend=x[-1]))
    near = [np.max(np.take(busy, range(k - SR // 5, k + SR // 5), mode="wrap")) for k in (i * n // 60 for i in range(60))]
    for i in range(60):
        k = i * n // 60
        if near[i] > 1.5 * np.median(near):
            continue
        g.encode(np.roll(x, -k), ogg, ffmpeg, quality=6)
        click = seam_click(g.decode(ogg, ffmpeg))
        if click < best:
            best, cut = click, k
        if best < -74:
            break
    return g.encode(np.roll(x, -cut), ogg, ffmpeg, wav, quality=6)


def build(name, lib):
    recipe, dur = FILES[name]
    m = Mix(name, dur, lib)
    target = recipe(m)
    if name in LOOPS:
        x = m.synth + m.rec
        return level(x - np.mean(x), target), m
    return m.out(target), m


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("resources")
    src = ap.add_mutually_exclusive_group(required=True)
    src.add_argument("--samples")
    src.add_argument("--synth", action="store_true")
    ap.add_argument("--only")
    ap.add_argument("--sheet")
    ap.add_argument("--wav-dir")
    ap.add_argument("--manifest", default=MANIFEST)
    ap.add_argument("--ffmpeg", default=shutil.which("ffmpeg") or "ffmpeg")
    a = ap.parse_args()
    g.check_table()
    lib = Library(None if a.synth else a.samples, a.ffmpeg)
    prefixes = tuple(p.strip() for p in (a.only or "").split(",") if p.strip())
    names = [n for n in FILES if not prefixes or n.startswith(prefixes)]
    man = {"files": {}}
    if prefixes and os.path.isfile(a.manifest):
        with open(a.manifest, encoding="utf-8") as fh:
            man = json.load(fh)
    sheet = []
    for name in names:
        x, m = build(name, lib)
        if not name[-1].isdigit() or name.endswith("1"):
            sheet.append((name, x))
        size = (write_loop if name in LOOPS else g.encode)(x, os.path.join(a.resources, "assets", "create_bulwark", "sounds", name + ".ogg"), a.ffmpeg,
                        a.wav_dir and os.path.join(a.wav_dir, name.replace("/", "_") + ".wav"))
        used = sorted(set(m.used))
        man["files"][name] = {"seconds": round(len(x) / SR, 2), "loudness_db": round(float(g.loudness(x)), 1),
                              "sources": [SOURCES[k]["id"] for k in used], "recorded_share": round(m.share(), 2)}
        print("%-26s %.2f s  peak %5.1f  loud %5.1f  %6.1f kB  %s" % (
            name, len(x) / SR, 20 * np.log10(np.max(np.abs(x)) + 1e-12), g.loudness(x), size / 1024,
            "synth" if not used else "%s (%d %%)" % ("+".join(used), round(100 * m.share()))))
    man["sources"] = {s["id"]: {k: s[k] for k in ("title", "author", "url", "licence", "published", "file", "sha256")}
                      for s in SOURCES.values()}
    man["files"] = dict(sorted((k, v) for k, v in man["files"].items() if k in FILES))
    with open(a.manifest, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(man, fh, indent=1, ensure_ascii=False)
        fh.write("\n")
    if a.sheet:
        g.contact_sheet(sheet, a.sheet, title="Create: Bulwark - machine and field-state sounds (waveform; spectrogram "
                                              "40 Hz-16 kHz, log), tools/gen_sound_palette.py")


if __name__ == "__main__":
    main()
