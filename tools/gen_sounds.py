import argparse
import os
import shutil
import subprocess
import sys
import tempfile
import wave
import zlib

import numpy as np

SR = 44100


def t_axis(dur):
    return np.arange(int(dur * SR)) / SR


def env_exp(n, decay_s, attack_s=0.003):
    t = np.arange(n) / SR
    a = np.clip(t / max(attack_s, 1e-4), 0, 1)
    return a * np.exp(-t / max(decay_s, 1e-4))


def fft_filter(x, lo=None, hi=None):
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / SR)
    m = np.ones_like(f)
    if lo:
        m *= 1 / (1 + (lo / np.maximum(f, 1)) ** 4)
    if hi:
        m *= 1 / (1 + (f / hi) ** 4)
    return np.fft.irfft(spec * m, len(x))


def sweep(dur, f0, f1, harmonics=(1.0,), curve="exp"):
    t = t_axis(dur)
    if curve == "exp":
        f = f0 * (f1 / f0) ** (t / dur)
    else:
        f = f0 + (f1 - f0) * t / dur
    phase = 2 * np.pi * np.cumsum(f) / SR
    out = np.zeros_like(t)
    for k, amp in enumerate(harmonics, start=1):
        out += amp * np.sin(k * phase)
    return out


def place(dst, src, at_s, gain=1.0):
    i = int(at_s * SR)
    if i >= len(dst):
        return
    j = min(len(dst), i + len(src))
    dst[i:j] += src[:j - i] * gain


def fade(x, fin=0.004, fout=0.03):
    n = len(x)
    a, b = int(fin * SR), int(fout * SR)
    if a:
        x[:a] *= np.linspace(0, 1, a)
    if b:
        x[-b:] *= np.linspace(1, 0, b)
    return x


BRASS = ((1.0, 1.0, 1.0), (2.76, 0.45, 0.45), (5.40, 0.25, 0.25), (8.93, 0.12, 0.12))
BRASS_SOFT = ((1.0, 1.0, 1.0), (2.0, 0.25, 0.5), (2.76, 0.18, 0.35), (5.40, 0.05, 0.15))
PLATE = ((1.0, 1.0, 1.0), (1.594, 0.75, 0.8), (2.136, 0.6, 0.6), (2.296, 0.5, 0.55), (2.653, 0.4, 0.45),
         (2.918, 0.3, 0.4), (3.6, 0.2, 0.3))
GLASS = ((1.0, 1.0, 1.0), (1.0035, 0.4, 0.85), (2.32, 0.3, 0.35), (4.25, 0.12, 0.15), (6.63, 0.05, 0.08))
PURE = ((1.0, 1.0, 1.0),)


def R(name):
    return np.random.default_rng(zlib.crc32(name.encode("utf-8")))


def zeros(dur):
    return np.zeros(int(dur * SR))


def filt(x, lo=None, hi=None, pad=0.2):
    p = int(pad * SR)
    return fft_filter(np.concatenate([np.zeros(p), x, np.zeros(p)]), lo, hi)[p:p + len(x)]


def taper(n, frac=0.2, most=0.02):
    out = np.ones(n)
    k = max(1, min(int(most * SR), int(n * frac)))
    out[-k:] = np.linspace(1, 0, k)
    return out


def env(dur, decay, attack=0.002):
    n = int(dur * SR)
    return env_exp(n, decay, attack) * taper(n)


def bn(r, dur, lo=None, hi=None):
    return filt(r.standard_normal(int(dur * SR)), lo, hi)


def nburst(r, dur, lo, hi, decay, attack=0.0005):
    return bn(r, dur, lo, hi) * env(dur, decay, attack)


def tk(r, dur=0.005, lo=2000, hi=9000):
    n = max(8, int(dur * SR))
    return filt(r.standard_normal(n), lo, hi) * env_exp(n, dur / 4, 0.0002)


def osc(dur, f0, f1=None, harmonics=(1.0,), decay=None, attack=0.002):
    x = sweep(dur, f0, f1 if f1 else f0, harmonics)
    return x * env(dur, decay, attack) if decay else x


def modal(r, dur, f0, table, decay, attack=0.0004, hi=None):
    t = t_axis(dur)
    out = np.zeros_like(t)
    for ratio, amp, d in table:
        f = f0 * ratio
        if f < SR * 0.45:
            out += amp * np.sin(2 * np.pi * f * t + r.uniform(0, 2 * np.pi)) * np.exp(-t / (decay * d))
    out *= np.clip(t / attack, 0, 1) * taper(len(t))
    return filt(out, None, hi) if hi else out


def crackle(r, dur, rate0, rate1, lo=1800, hi=11000, shape=1.0):
    n = int(dur * SR)
    imp = np.zeros(n)
    t = r.exponential(1 / rate0)
    while t < dur:
        imp[min(n - 1, int(t * SR))] += r.choice((-1.0, 1.0)) * min(4.0, 0.25 + r.pareto(2.2))
        rate = rate0 + (rate1 - rate0) * (t / dur) ** shape
        t += r.exponential(1 / max(rate, 1.0))
    k = int(0.0015 * SR)
    kern = r.standard_normal(k) * env_exp(k, 0.0004, 0.0001)
    return filt(np.convolve(imp, kern)[:n], lo, hi)


def arc(r, dur, f=110, jitter=0.12, lo=180, hi=6000):
    n = int(dur * SR)
    j = filt(r.standard_normal(n), None, 25)
    j /= np.std(j) or 1
    ph = np.cumsum(f * (1 + jitter * j)) / SR
    saw = 2 * (ph % 1.0) - 1
    fl = filt(r.standard_normal(n), None, 120)
    fl /= np.max(np.abs(fl)) or 1
    return filt(saw * (0.55 + 0.45 * fl) + 0.25 * r.standard_normal(n), lo, hi)


def tv_band(x, lo_fn, hi_fn, frame=1024, hop=256):
    n = len(x)
    w = np.hanning(frame)
    xp = np.concatenate([np.zeros(frame), x, np.zeros(frame)])
    out = np.zeros(len(xp))
    norm = np.zeros(len(xp))
    f = np.maximum(np.fft.rfftfreq(frame, 1 / SR), 1)
    for s in range(0, len(xp) - frame, hop):
        u = min(1.0, max(0.0, (s + frame / 2 - frame) / n))
        m = 1 / (1 + (lo_fn(u) / f) ** 4) / (1 + (f / hi_fn(u)) ** 4)
        out[s:s + frame] += np.fft.irfft(np.fft.rfft(xp[s:s + frame] * w) * m, frame) * w
        norm[s:s + frame] += w * w
    return (out / np.maximum(norm, 1e-6))[frame:frame + n]


def hump(dur, power=1.0):
    return np.sin(np.linspace(0, np.pi, int(dur * SR))) ** power


def squash(x, drive):
    x = x / (np.max(np.abs(x)) or 1)
    return np.tanh(drive * x) / np.tanh(drive)


def _kweight(x):
    spec = np.fft.rfft(x)
    f = np.maximum(np.fft.rfftfreq(len(x), 1 / SR), 1)
    return np.fft.irfft(spec / (1 + (60 / f) ** 4) * (1 + (10 ** 0.2 - 1) / (1 + (1500 / f) ** 2)), len(x))


def loudness(x, win=0.1):
    y = _kweight(x)
    n = int(win * SR)
    if len(y) < n:
        y = np.pad(y, (0, n - len(y)))
    c = np.concatenate([[0.0], np.cumsum(y * y)])
    return 10 * np.log10(np.max(c[n:] - c[:-n]) / n + 1e-12)


def master(x, target_db, peak_db=-1.0, fout=0.03):
    x = fade(filt(x, 20, None), 0.0005, fout)
    x = x * 10 ** ((target_db - loudness(x)) / 20)
    lim = 10 ** (peak_db / 20)
    p = np.max(np.abs(x))
    if p > 2 * lim:
        x *= 2 * lim / p
    k = 0.6 * lim
    a = np.abs(x)
    over = a > k
    a[over] = k + (lim - k) * np.tanh((a[over] - k) / (lim - k))
    return np.sign(x) * a


def impact_light(v):
    r = R("impact_light%d" % v)
    out = zeros(0.32)
    place(out, tk(r, 0.006, 2200, 9000), 0.0, 0.9)
    place(out, modal(r, 0.3, (1480, 1660, 1320)[v], BRASS, 0.09, hi=10000), 0.0015, 0.5)
    place(out, nburst(r, 0.08, 3000, 9000, 0.02), 0.004, 0.18)
    place(out, osc(0.09, 950 + 60 * v, 620, (1, 0.3), decay=0.03), 0.002, 0.28)
    return master(out, -15)


def _kinetic_body(r, v, f0=115):
    out = zeros(0.55)
    place(out, osc(0.4, f0 + 8 * v, 52, (1, 0.25), decay=0.085, attack=0.0015), 0, 1.0)
    place(out, nburst(r, 0.2, 50, 520, 0.045, 0.0008), 0, 0.7)
    place(out, nburst(r, 0.03, 900, 4500, 0.006), 0, 0.35)
    return out


def impact_kinetic(v):
    r = R("impact_kinetic%d" % v)
    out = _kinetic_body(r, v)
    place(out, modal(r, 0.45, (210, 236, 188)[v], PLATE, 0.11, hi=3200), 0.002, 0.28)
    place(out, osc(0.25, 340, 300, (1, 0.4), decay=0.07), 0.006, 0.10)
    place(out, nburst(r, 0.1, 2500, 7000, 0.025), 0.004, 0.07)
    return master(squash(out, 1.8), -12)


def impact_piercing(v):
    r = R("impact_piercing%d" % v)
    out = zeros(0.24)
    place(out, nburst(r, 0.05, 5000, 15000, 0.008, 0.0002), 0, 1.0)
    place(out, nburst(r, 0.09, 4200, 11000, 0.022, 0.003), 0.004, 0.35)
    place(out, tk(r, 0.004, 1800, 5500), 0.042 + 0.006 * v, 0.45)
    place(out, osc(0.07, (7200, 6800, 7600)[v], 4300, decay=0.022, attack=0.0005), 0.001, 0.22)
    place(out, modal(r, 0.12, (5200, 4800, 5600)[v], PURE, 0.04), 0.002, 0.12)
    return master(out, -15)


def impact_thermal(v):
    r = R("impact_thermal%d" % v)
    out = zeros(0.75)
    place(out, nburst(r, 0.06, 300, 1500, 0.02, 0.001), 0, 0.5)
    place(out, bn(r, 0.7, 2600, 10000) * env(0.7, 0.2 + 0.04 * v, 0.008), 0.003, 0.35)
    place(out, crackle(r, 0.7, 900 - 200 * v, 60, 2500, 10000) * env(0.7, 0.25, 0.004), 0.004, 0.9)
    place(out, bn(r, 0.5, 150, 600) * env(0.5, 0.12, 0.01), 0.0, 0.18)
    return master(out, -13)


def _energy_core(r, v, freqs=(2600, 2900, 2400), buzz=(118, 134, 104)):
    out = zeros(0.5)
    place(out, tk(r, 0.004, 1200, 12000), 0, 1.0)
    place(out, osc(0.18, freqs[v % len(freqs)], 340, (1, 0.5, 0.33, 0.25), decay=0.05, attack=0.0008), 0.0, 0.45)
    place(out, arc(r, 0.3, buzz[v % len(buzz)]) * env(0.3, 0.09, 0.002), 0.003, 0.35)
    place(out, crackle(r, 0.35, 400, 40, 2000, 11000) * env(0.35, 0.12, 0.001), 0.002, 0.6)
    return out


def impact_energy(v):
    return master(_energy_core(R("impact_energy%d" % v), v), -12)


def impact_shrapnel(v):
    r = R("impact_shrapnel%d" % v)
    out = zeros(0.5)
    place(out, nburst(r, 0.08, 100, 700, 0.03), 0, 0.35)
    for _ in range((16, 13)[v]):
        at = 0.32 * r.random() ** 1.7
        g = r.uniform(0.35, 1.0) * (1 - 0.6 * at / 0.32)
        place(out, tk(r, r.uniform(0.003, 0.006), 2200, 9500), at, g)
        place(out, modal(r, 0.08, r.uniform(2600, 6200), ((1, 1, 1), (2.4, 0.4, 0.5)), 0.025, hi=12000), at + 0.0005, 0.22 * g)
    return master(out, -13)


def _explosive_body(r, v):
    out = zeros(1.1)
    place(out, osc(0.7, (96, 88)[v], 31, (1, 0.35, 0.12), decay=0.2, attack=0.003), 0, 1.3)
    place(out, nburst(r, 0.4, 40, 420, 0.075, 0.002), 0, 1.0)
    place(out, nburst(r, 0.05, 600, 4200, 0.014), 0, 0.45)
    place(out, bn(r, 1.0, 28, 220) * env(1.0, 0.33, 0.03), 0.02, 0.5)
    return squash(out, 2.6)


def impact_explosive(v):
    r = R("impact_explosive%d" % v)
    out = _explosive_body(r, v)
    place(out, modal(r, 0.9, (147, 139)[v], BRASS, 0.35, hi=3000), 0.004, 0.10)
    place(out, bn(r, 0.6, 3000, 8000) * env(0.6, 0.18, 0.01), 0.01, 0.04)
    return master(out, -10)


def boom_far(v):
    r = R("boom_far%d" % v)
    out = zeros(2.3)
    place(out, bn(r, 1.6, 22, 210) * env(1.6, 0.42, 0.028), 0, 1.0)
    place(out, osc(1.2, (44, 39)[v], 33, (1, 0.3), decay=0.45, attack=0.02), 0, 0.7)
    lfo = filt(r.standard_normal(int(1.8 * SR)), None, 6)
    lfo /= np.max(np.abs(lfo)) or 1
    place(out, bn(r, 1.8, 18, 120) * env(1.8, 0.8, 0.12) * (0.6 + 0.4 * lfo), 0.08, 0.55)
    dry = out.copy()
    place(out, filt(dry, None, 160), 0.33 + 0.05 * v, 0.32)
    place(out, filt(dry, None, 120), 0.74 + 0.08 * v, 0.14)
    return master(filt(out, 18, 380), -12, fout=0.2)


def crackle_near(v):
    r = R("crackle_near%d" % v)
    out = zeros(0.9)
    place(out, crackle(r, 0.85, 1400, 30, 1500, 12000, shape=0.6) * env(0.85, 0.3, 0.002), 0, 1.0)
    place(out, arc(r, 0.5, (98, 112)[v], 0.2, 200, 3200) * env(0.5, 0.14, 0.003), 0, 0.3)
    place(out, bn(r, 0.5, 4000, 12000) * env(0.5, 0.16, 0.002), 0, 0.10)
    return master(out, -12)


def recharge_start(v):
    r = R("recharge_start%d" % v)
    out = zeros(1.35)
    place(out, osc(0.08, 160, 120, (1, 0.4), decay=0.022, attack=0.001), 0, 0.7)
    place(out, nburst(r, 0.05, 120, 1000, 0.016), 0, 0.55)
    place(out, tk(r, 0.007, 2000, 7000), 0.001, 0.8)
    place(out, tk(r, 0.005, 2500, 8000), 0.038, 0.35)
    d = 1.15
    t = t_axis(d)
    f = 520 * (2300 / 520) ** ((t / d) ** 1.3) * (1 + 0.004 * np.sin(2 * np.pi * 6 * t))
    ph = 2 * np.pi * np.cumsum(f) / SR
    a = (t / d) ** 1.1 * np.clip((d - t) / 0.18, 0, 1)
    place(out, (np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.12 * np.sin(3 * ph)) * a, 0.05, 0.22)
    hum_up = sweep(1.2, 70, 150, (1, 0.5, 0.3, 0.15)) * np.linspace(0.15, 1, int(1.2 * SR)) ** 1.2
    hum_up *= np.clip((1.2 - t_axis(1.2)) / 0.2, 0, 1)
    place(out, filt(hum_up, 40, 2000), 0.03, 0.35)
    tt, gap = 0.15, 0.11
    while tt < 1.05:
        place(out, tk(r, 0.004, 1500, 6000), tt, 0.18)
        tt += gap
        gap = max(0.03, gap * 0.85)
    return master(out, -13)


def recharge_full(v):
    r = R("recharge_full%d" % v)
    out = zeros(1.0)
    place(out, osc(0.1, 130, 105, (1, 0.35), decay=0.03, attack=0.001), 0, 0.75)
    place(out, nburst(r, 0.05, 90, 800, 0.018), 0, 0.5)
    place(out, tk(r, 0.006, 1800, 6000), 0.0, 0.5)
    place(out, modal(r, 0.9, 523.25, BRASS_SOFT, 0.4, attack=0.002, hi=4500), 0.03, 0.5)
    place(out, modal(r, 0.85, 783.99, BRASS_SOFT, 0.36, attack=0.002, hi=4500), 0.11, 0.42)
    place(out, osc(0.7, 261.63, harmonics=(1, 0.3)) * hump(0.7, 1.5), 0.02, 0.1)
    return master(out, -12, fout=0.08)


def overheat(v):
    r = R("overheat%d" % v)
    out = zeros(1.45)
    place(out, tk(r, 0.01, 700, 4200), 0, 0.5)
    place(out, nburst(r, 0.3, 140, 900, 0.1, 0.004), 0, 0.4)
    d = 1.2
    t = t_axis(d)
    hiss = tv_band(r.standard_normal(len(t)), lambda u: 1500 - 500 * u, lambda u: 9500 - 3500 * u)
    turb = filt(r.standard_normal(len(t)), None, 18)
    turb /= np.max(np.abs(turb)) or 1
    a = np.clip(t / 0.04, 0, 1) * np.where(t < 0.55, 1.0, np.exp(-(t - 0.55) / 0.22)) * (0.85 + 0.15 * turb)
    place(out, hiss * a, 0.01, 0.6)
    for k, at in enumerate((0.62, 0.86, 1.13) if v == 0 else (0.55, 0.97, 1.2)):
        g = 0.35 - 0.07 * k
        place(out, tk(r, 0.004, 2500, 9000), at, g)
        place(out, modal(r, 0.12, r.uniform(2300, 3400), ((1, 1, 1), (2.7, 0.3, 0.4)), 0.03, hi=12000), at, g * 0.6)
    return master(out, -12, fout=0.06)


def critical(v):
    r = R("critical%d" % v)
    out = zeros(0.5)

    def beat(f0, f1):
        return osc(0.2, f0, f1, (1, 0.25), decay=0.05, attack=0.006) + nburst(r, 0.2, 40, 260, 0.03, 0.004) * 0.35

    place(out, beat(82, 52), 0.0, 1.0)
    place(out, beat(90, 58), 0.17, 0.72)
    ta = t_axis(0.32)
    tail = np.clip((0.32 - ta) / 0.08, 0, 1)
    alarm = osc(0.32, 880, harmonics=(1, 0, 0.3, 0, 0.12)) * np.clip(ta / 0.02, 0, 1) * tail
    second = ta >= 0.16
    alarm[second] = (osc(0.32, 740, harmonics=(1, 0, 0.3, 0, 0.12)) * tail)[second]
    place(out, filt(alarm, 300, 3500), 0.02, 0.09)
    place(out, osc(0.4, 110, harmonics=(1, 0.5, 0.25)) * hump(0.4, 2), 0.0, 0.12)
    return master(out, -13, fout=0.05)


def type_change(v):
    r = R("type_change%d" % v)
    out = zeros(1.3)
    tt, gap = 0.0, 0.026
    for i in range(7):
        place(out, tk(r, 0.008, 900, 5500), tt, 0.55 - 0.03 * i)
        tt += gap
        gap *= 1.18
    place(out, modal(r, 0.3, 310, PLATE, 0.05, hi=5000), 0.33, 0.45)
    place(out, nburst(r, 0.06, 150, 1200, 0.02), 0.33, 0.5)
    down = sweep(0.38, 260, 115, (1, 0.5, 0.3)) * np.linspace(1, 0, int(0.38 * SR)) ** 1.3
    place(out, filt(down, 60, 2500), 0.0, 0.32)
    place(out, tv_band(bn(r, 0.4), lambda u: 3000 - 2200 * u, lambda u: 7000 - 4500 * u) * hump(0.4), 0.0, 0.12)
    up = sweep(0.5, 140, 330, (1, 0.5, 0.3, 0.2)) * np.linspace(0, 1, int(0.5 * SR)) ** 1.4
    up *= np.clip((0.5 - t_axis(0.5)) / 0.08, 0, 1)
    place(out, filt(up, 60, 3000), 0.40, 0.32)
    place(out, tv_band(bn(r, 0.5), lambda u: 700 + 2300 * u, lambda u: 2200 + 6000 * u)
          * np.linspace(0, 1, int(0.5 * SR)) ** 2 * np.clip((0.5 - t_axis(0.5)) / 0.06, 0, 1), 0.40, 0.10)
    place(out, modal(r, 0.4, 659.25, BRASS_SOFT, 0.22, attack=0.001, hi=6000), 0.88, 0.35)
    return master(out, -11, fout=0.06)


def leak(v):
    r = R("leak%d" % v)
    out = zeros(0.55)
    if v == 0:
        lo, hi = (lambda u: 500 + 1900 * u), (lambda u: (500 + 1900 * u) * 2.2)
    else:
        lo, hi = (lambda u: 600 + 2400 * np.sin(np.pi * u * 0.6)), (lambda u: (600 + 2400 * np.sin(np.pi * u * 0.6)) * 2.4)
    place(out, tv_band(bn(r, 0.5), lo, hi) * hump(0.5, 1.6), 0, 1.0)
    for i in range(6):
        place(out, tk(r, 0.003, 4000, 9500), 0.17 + i * 0.016 + r.uniform(0, 0.006), 0.05)
    place(out, osc(0.4, 1150, 1500) * hump(0.4, 2), 0.05, 0.04)
    return master(out, -17)


def rain(v):
    r = R("rain%d" % v)
    out = zeros(0.12)
    place(out, tk(r, 0.003, 3000, 10500), 0, 1.0)
    place(out, nburst(r, 0.1, 4000, 11000, 0.022, 0.002), 0.002, 0.28)
    place(out, crackle(r, 0.06, 300, 50, 4000, 11000) * env(0.06, 0.02), 0.004, 0.25)
    return master(out, -24, fout=0.02)


def glass_light(v):
    r = R("glass/impact_light%d" % v)
    out = zeros(0.6)
    place(out, tk(r, 0.003, 4000, 11000), 0, 0.3)
    place(out, modal(r, 0.6, (1760, 1975.5, 2217.5)[v], GLASS, 0.22, hi=15000), 0.0008, 0.9)
    return master(out, -15, fout=0.08)


def glass_kinetic(v):
    r = R("glass/impact_kinetic%d" % v)
    out = zeros(0.6)
    f0 = (660, 740)[v]
    place(out, osc(0.2, 120, 70, decay=0.04), 0, 0.6)
    place(out, nburst(r, 0.08, 80, 500, 0.025), 0, 0.5)
    place(out, modal(r, 0.6, f0, GLASS, 0.18, hi=12000), 0.001, 0.75)
    place(out, modal(r, 0.4, f0 * 2.95, GLASS[:2], 0.06), 0.001, 0.15)
    return master(out, -12, fout=0.08)


def glass_shrapnel(v):
    r = R("glass/impact_shrapnel%d" % v)
    out = zeros(0.5)
    for _ in range((18, 14)[v]):
        at = 0.3 * r.random() ** 1.6
        g = r.uniform(0.3, 1.0) * (1 - 0.5 * at / 0.3)
        place(out, tk(r, 0.002, 4000, 12000), at, 0.4 * g)
        place(out, modal(r, 0.15, r.uniform(2800, 6500), GLASS, 0.03, hi=16000), at, g)
    return master(out, -13)


def glass_rain(v):
    r = R("glass/rain%d" % v)
    out = zeros(0.12)
    place(out, tk(r, 0.002, 5000, 12000), 0, 0.4)
    place(out, modal(r, 0.12, (4300, 5100, 5900)[v], GLASS[:3], 0.02, hi=16000), 0.0005, 1.0)
    return master(out, -24, fout=0.02)


def metal_light(v):
    r = R("metal/impact_light%d" % v)
    out = zeros(0.45)
    place(out, tk(r, 0.004, 2500, 9000), 0, 0.7)
    place(out, modal(r, 0.45, (620, 700, 560)[v], PLATE, 0.13, hi=9000), 0.0005, 0.6)
    place(out, modal(r, 0.3, 140 + 10 * v, PLATE[:3], 0.05, hi=1500), 0.001, 0.25)
    return master(out, -14, fout=0.06)


def metal_kinetic(v):
    r = R("metal/impact_kinetic%d" % v)
    out = zeros(1.0)
    place(out, osc(0.3, 75, 48, (1, 0.3), decay=0.07, attack=0.0015), 0, 1.0)
    place(out, nburst(r, 0.15, 60, 600, 0.04, 0.0008), 0, 0.7)
    place(out, nburst(r, 0.02, 400, 3500, 0.006), 0, 0.5)
    place(out, modal(r, 1.0, (96, 110, 86)[v], PLATE, 0.3, hi=4000), 0.001, 0.55)
    place(out, modal(r, 0.25, (380, 420, 350)[v], PLATE, 0.05, hi=6000), 0.002, 0.3)
    return master(squash(out, 1.8), -11, fout=0.12)


def metal_shrapnel(v):
    r = R("metal/impact_shrapnel%d" % v)
    out = zeros(0.5)
    for _ in range((14, 11)[v]):
        at = 0.3 * r.random() ** 1.6
        g = r.uniform(0.35, 1.0) * (1 - 0.5 * at / 0.3)
        place(out, tk(r, 0.004, 2000, 9000), at, g)
        place(out, modal(r, 0.15, r.uniform(900, 2600), PLATE, 0.04, hi=10000), at, 0.35 * g)
    place(out, osc(0.22, 3300, 1400, (1, 0.25), decay=0.09, attack=0.004), 0.05 + 0.04 * v, 0.16)
    return master(out, -13)


def metal_explosive(v):
    r = R("metal/impact_explosive%d" % v)
    out = _explosive_body(r, v)
    place(out, modal(r, 1.0, (62, 70)[v], PLATE, 0.5, hi=3000), 0.002, 0.45)
    place(out, modal(r, 0.3, (330, 290)[v], PLATE, 0.06, hi=6000), 0.004, 0.25)
    return master(out, -10)


def storm_light(v):
    r = R("storm/impact_light%d" % v)
    out = zeros(0.2)
    place(out, tk(r, 0.003, 1500, 13000), 0, 1.0)
    place(out, osc(0.05, (4200, 3800, 4600)[v], 1100, (1, 0.5, 0.33), decay=0.012, attack=0.0003), 0.0, 0.5)
    place(out, crackle(r, 0.08, 600, 100, 2500, 12000) * env(0.08, 0.025), 0.002, 0.5)
    place(out, arc(r, 0.06, 150 + 20 * v) * env(0.06, 0.02), 0.001, 0.2)
    return master(out, -14, fout=0.02)


def storm_kinetic(v):
    r = R("storm/impact_kinetic%d" % v)
    out = zeros(0.5)
    place(out, osc(0.3, (110, 128)[v], (55, 62)[v], (1, 0.25), decay=(0.07, 0.055)[v], attack=0.0015), 0, 0.8)
    place(out, nburst(r, 0.15, 50, 500, 0.04), 0, 0.5)
    place(out, tk(r, 0.004, 1200, 12000), 0, 0.8)
    place(out, arc(r, 0.25, 125 + 15 * v, 0.2) * env(0.25, 0.07), 0.002, 0.45)
    place(out, crackle(r, 0.25, 500, 40, 2000, 11000) * env(0.25, 0.08), 0.002, 0.5)
    return master(out, -12)


def storm_energy(v):
    r = R("storm/impact_energy%d" % v)
    out = zeros(0.65)
    for at in (0.0, 0.06 + 0.01 * v, 0.15):
        place(out, tk(r, 0.004, 1200, 13000), at + r.uniform(0, 0.01), 0.8)
    g = filt(r.standard_normal(int(0.45 * SR)), None, 40)
    gate = filt((g > -0.3 * np.std(g)).astype(float), None, 300)
    place(out, arc(r, 0.45, 96 + 12 * v, 0.25, 150, 7000) * env(0.45, 0.18, 0.004) * (0.4 + 0.6 * gate), 0.002, 0.5)
    place(out, osc(0.25, (3000, 2500)[v], (250, 320)[v], (1, 0.5, 0.33), decay=0.08, attack=0.0008), 0.0, 0.4)
    place(out, crackle(r, 0.45, 600, 30, 2000, 12000) * env(0.45, 0.15, 0.001), 0.002, 0.6)
    return master(out, -11)


def storm_rain(v):
    r = R("storm/rain%d" % v)
    out = zeros(0.1)
    place(out, tk(r, 0.002, 2000, 12000), 0, 1.0)
    place(out, osc(0.02, (5000, 5600, 4400)[v], 2000, decay=0.006, attack=0.0003), 0.0, 0.35)
    place(out, crackle(r, 0.03, 600, 100, 3000, 12000) * env(0.03, 0.01), 0.002, 0.4)
    return master(out, -24, fout=0.015)


def soft_light(v):
    r = R("soft/impact_light%d" % v)
    out = zeros(0.3)
    place(out, nburst(r, 0.1, 180, 1400, 0.025, 0.002), 0, 0.8)
    place(out, osc(0.15, (430, 390)[v], 350, (1, 0.2), decay=0.04, attack=0.004), 0, 0.5)
    place(out, modal(r, 0.2, 1800 + 150 * v, PURE, 0.05), 0.003, 0.04)
    return master(out, -16)


def soft_kinetic(v):
    r = R("soft/impact_kinetic%d" % v)
    out = zeros(0.6)
    place(out, osc(0.4, (85, 98)[v], (52, 60)[v], (1, 0.2), decay=(0.11, 0.09)[v], attack=0.006), 0, 1.0)
    place(out, nburst(r, 0.2, 40, 320, 0.05, 0.004), 0, 0.6)
    t = t_axis(0.35)
    wub = osc(0.35, 165, 150, (1, 0.3)) * (0.5 + 0.5 * np.sin(2 * np.pi * (16 - 3 * v) * t)) * env(0.35, 0.1, 0.01)
    place(out, wub, 0.01, 0.22)
    return master(out, -13, fout=0.08)


def hex_light(v):
    r = R("hex/impact_light%d" % v)
    out = zeros(0.2)
    f = (1900, 2130, 1690)[v]
    place(out, tk(r, 0.002, 3000, 12000), 0, 0.45)
    place(out, osc(0.08, f, f * 0.8, (1, 0, 0.18), decay=0.028, attack=0.0008), 0, 0.6)
    place(out, osc(0.06, f * 1.26, f * 1.05, decay=0.02, attack=0.0008), 0.034, 0.28)
    return master(out, -15, fout=0.02)


def hex_kinetic(v):
    r = R("hex/impact_kinetic%d" % v)
    out = _kinetic_body(r, v, 110)
    place(out, tk(r, 0.003, 2000, 10000), 0, 0.5)
    place(out, osc(0.12, (760, 820)[v], 430, (1, 0, 0.2), decay=0.05, attack=0.0008), 0.002, 0.4)
    place(out, osc(0.1, (760, 820)[v] * 1.26, 540, decay=0.04, attack=0.0008), 0.042, 0.2)
    return master(out, -12)


def ghost_light(v):
    r = R("ghost/impact_light%d" % v)
    out = zeros(0.3)
    place(out, tv_band(bn(r, 0.25), lambda u: 900 + 1500 * u, lambda u: 2600 + 3000 * u) * env(0.25, 0.06, 0.012), 0, 1.0)
    place(out, modal(r, 0.3, 2200 + 180 * v, ((1, 1, 1), (1.004, 0.5, 0.9)), 0.1), 0.01, 0.05)
    return master(out, -18, fout=0.05)


def _variants(stem, fn, count):
    if count == 1:
        return {stem: (lambda: fn(0))}
    return {("%s%d" % (stem, i + 1)): (lambda i=i: fn(i)) for i in range(count)}


SOUNDS = {}
for _stem, _fn, _count in (
        ("field/impact_light", impact_light, 3), ("field/impact_kinetic", impact_kinetic, 3),
        ("field/impact_piercing", impact_piercing, 3), ("field/impact_thermal", impact_thermal, 2),
        ("field/impact_energy", impact_energy, 3), ("field/impact_shrapnel", impact_shrapnel, 2),
        ("field/impact_explosive", impact_explosive, 2), ("field/boom_far", boom_far, 2),
        ("field/crackle_near", crackle_near, 2), ("field/recharge_start", recharge_start, 1),
        ("field/recharge_full", recharge_full, 1), ("field/overheat", overheat, 2), ("field/critical", critical, 1),
        ("field/type_change", type_change, 1), ("field/leak", leak, 2), ("field/rain", rain, 3),
        ("field/glass/impact_light", glass_light, 3), ("field/glass/impact_kinetic", glass_kinetic, 2),
        ("field/glass/impact_shrapnel", glass_shrapnel, 2), ("field/glass/rain", glass_rain, 3),
        ("field/metal/impact_light", metal_light, 3), ("field/metal/impact_kinetic", metal_kinetic, 3),
        ("field/metal/impact_shrapnel", metal_shrapnel, 2), ("field/metal/impact_explosive", metal_explosive, 2),
        ("field/storm/impact_light", storm_light, 3), ("field/storm/impact_kinetic", storm_kinetic, 2),
        ("field/storm/impact_energy", storm_energy, 2), ("field/storm/rain", storm_rain, 3),
        ("field/soft/impact_light", soft_light, 2), ("field/soft/impact_kinetic", soft_kinetic, 2),
        ("field/hex/impact_light", hex_light, 3), ("field/hex/impact_kinetic", hex_kinetic, 2),
        ("field/ghost/impact_light", ghost_light, 2)):
    SOUNDS.update(_variants(_stem, _fn, _count))

def check_table():
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import gen_sound_palette
    import sound_table
    listed = {f for e in sound_table.EVENTS.values() for f in e["files"]}
    made = set(SOUNDS) | set(gen_sound_palette.FILES)
    missing, unused, twice = sorted(listed - made), sorted(made - listed), sorted(set(SOUNDS) & set(gen_sound_palette.FILES))
    assert not missing and not unused and not twice, "sound_table vs generators: missing %s, unused %s, made twice %s" % (
        missing, unused, twice)


def _palette(v):
    stops = np.array([[14, 17, 24], [22, 92, 110], [201, 161, 59], [250, 240, 214]], dtype=float)
    pos = np.array([0.0, 0.4, 0.75, 1.0])
    return np.stack([np.interp(v, pos, stops[:, c]) for c in range(3)], axis=-1).astype(np.uint8)


def contact_sheet(items, path, cols=6, tw=300, wave_h=44, spec_h=96,
                  title="Create: Bulwark - impact, rain and style sounds (waveform; spectrogram 40 Hz-16 kHz, log). All "
                        "synthesised by tools/gen_sounds.py."):
    from PIL import Image, ImageDraw, ImageFont
    label_h = 18
    th = label_h + wave_h + spec_h + 10
    rows = (len(items) + cols - 1) // cols
    img = Image.new("RGB", (cols * tw, rows * th + 30), (10, 12, 16))
    d = ImageDraw.Draw(img)
    try:
        font = ImageFont.load_default(13)
    except TypeError:
        font = ImageFont.load_default()
    d.text((8, 8), title, fill=(200, 200, 200), font=font)
    for i, (name, x) in enumerate(items):
        ox, oy = (i % cols) * tw, (i // cols) * th + 30
        d.text((ox + 6, oy + 2), "%s  %.2fs" % (name, len(x) / SR), fill=(230, 210, 160), font=font)
        w = tw - 12
        cols_idx = np.linspace(0, len(x), w + 1).astype(int)
        mid = oy + label_h + wave_h // 2
        for c in range(w):
            seg = x[cols_idx[c]:max(cols_idx[c] + 1, cols_idx[c + 1])]
            lo, hi = float(seg.min()), float(seg.max())
            d.line([(ox + 6 + c, mid - hi * wave_h / 2), (ox + 6 + c, mid - lo * wave_h / 2)], fill=(95, 211, 255))
        frame = 1024
        hop = max(32, len(x) // w)
        xp = np.concatenate([np.zeros(frame // 2), x, np.zeros(frame)])
        frames = [np.abs(np.fft.rfft(xp[s:s + frame] * np.hanning(frame))) for s in range(0, len(x), hop)]
        S = 20 * np.log10(np.array(frames).T + 1e-6)
        f = np.fft.rfftfreq(frame, 1 / SR)
        rows_f = np.geomspace(40, 16000, spec_h)[::-1]
        S = np.array([np.interp(rows_f, f, S[:, j]) for j in range(S.shape[1])]).T
        S = np.clip((S - (S.max() - 70)) / 70, 0, 1)
        S = np.array([np.interp(np.linspace(0, S.shape[1] - 1, w), np.arange(S.shape[1]), row) for row in S])
        img.paste(Image.fromarray(_palette(S)), (ox + 6, oy + label_h + wave_h + 4))
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    img.quantize(colors=96, method=Image.Quantize.MEDIANCUT).save(path, optimize=True)


def write_wav(path, x):
    pcm = (np.clip(x, -1, 1) * 32767).astype("<i2")
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())


def decode(path, ffmpeg):
    raw = subprocess.run([ffmpeg, "-v", "error", "-i", path, "-ac", "1", "-ar", str(SR), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, dtype="<f4").astype(float)


def encode(x, ogg, ffmpeg, wav_copy=None, quality=5):
    os.makedirs(os.path.dirname(ogg), exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, "x.wav")
        write_wav(wav, x)
        if wav_copy:
            os.makedirs(os.path.dirname(os.path.abspath(wav_copy)), exist_ok=True)
            shutil.copy(wav, wav_copy)
        subprocess.run([ffmpeg, "-y", "-loglevel", "error", "-i", wav, "-ac", "1", "-c:a", "libvorbis", "-q:a", str(quality),
                        "-fflags", "+bitexact", "-flags:a", "+bitexact", "-map_metadata", "-1", ogg], check=True)
    return os.path.getsize(ogg)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("resources")
    ap.add_argument("--ffmpeg", default=shutil.which("ffmpeg") or "ffmpeg")
    ap.add_argument("--wav-dir")
    ap.add_argument("--only", help="comma-separated name prefixes")
    ap.add_argument("--sheet", help="also write a contact sheet PNG (first variant of each generated event)")
    a = ap.parse_args()
    check_table()
    out_root = os.path.join(a.resources, "assets", "create_bulwark", "sounds")
    prefixes = tuple(p.strip() for p in (a.only or "").split(",") if p.strip())
    sheet = []
    for name in (n for n in SOUNDS if not prefixes or n.startswith(prefixes)):
        x = SOUNDS[name]()
        if a.sheet and (not name[-1].isdigit() or name.endswith("1")):
            sheet.append((name, x))
        ogg = os.path.join(out_root, name + ".ogg")
        encode(x, ogg, a.ffmpeg, a.wav_dir and os.path.join(a.wav_dir, name.replace("/", "_") + ".wav"))
        print("%-32s %.2f s  peak %5.1f dB  loud %5.1f dB -> %s" % (
            name, len(x) / SR, 20 * np.log10(np.max(np.abs(x)) + 1e-12), loudness(x), os.path.relpath(ogg, a.resources)))
    if a.sheet:
        contact_sheet(sheet, a.sheet)
        print("contact sheet: %s (%d sounds)" % (a.sheet, len(sheet)))


if __name__ == "__main__":
    main()
