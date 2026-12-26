import os
import sys

from PIL import Image, ImageDraw

SRC = sys.argv[1] if len(sys.argv) > 1 else "build/preview"
OUT = sys.argv[2] if len(sys.argv) > 2 else "docs/v2_reports/session3"
PER = int(sys.argv[3]) if len(sys.argv) > 3 else 8

clips = os.path.join(SRC, "clips")
os.makedirs(os.path.join(OUT, "clips"), exist_ok=True)
os.makedirs(os.path.join(OUT, "strips"), exist_ok=True)
for name in sorted(os.listdir(clips)) if os.path.isdir(clips) else []:
    d = os.path.join(clips, name)
    frames = sorted(f for f in os.listdir(d) if f.endswith(".png"))
    if not frames:
        continue
    imgs = [Image.open(os.path.join(d, f)).convert("RGB") for f in frames]
    step = 2 if name.startswith(("boot_", "dome_strain", "dome_overheat", "umbrella", "ring_", "hull_")) else 1
    small = [im.resize((im.width // 2 * 2 // 2, im.height // 2 * 2 // 2)) for im in imgs]
    pal = [im.quantize(colors=128, method=Image.Quantize.MEDIANCUT) for im in small]
    pal[0].save(os.path.join(OUT, "clips", name + ".gif"), save_all=True, append_images=pal[1:],
                duration=50 * step, loop=0, optimize=True)
    idx = [round(i * (len(imgs) - 1) / max(1, PER - 1)) for i in range(min(PER, len(imgs)))]
    w, h = imgs[0].width // 2, imgs[0].height // 2
    strip = Image.new("RGB", (w * len(idx), h + 16), (30, 34, 38))
    dr = ImageDraw.Draw(strip)
    for k, i in enumerate(idx):
        strip.paste(imgs[i].resize((w, h)), (k * w, 16))
        dr.text((k * w + 4, 2), "%s  t+%d" % (name if k == 0 else "", i * step), fill=(230, 230, 230))
    strip.save(os.path.join(OUT, "strips", name + ".png"))
print("clips:", len(os.listdir(os.path.join(OUT, "clips"))))
