"""Move the status-bar clock and icons of each app capture inward.

The captures come from an emulator with a square screen; inside the rounded
phone frame of the Play Store artboards the icons end up in the corners.
Usage: python inset_statusbar.py <src_dir> <dst_dir>
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image

DX = 44   # px inward, per side, at capture scale (1080 wide)
DY = 10   # px down
Y0, Y1 = 4, 62            # rows that hold the status bar content
LEFT = (28, 140)          # clock column span
RIGHT = (850, 1024)       # wifi + battery column span
PAD = 3                   # columns averaged for the background edges


def background(img, x0, x1):
    """Row-wise linear interpolation of the background across [x0, x1)."""
    left = img[Y0:Y1, x0 - PAD:x0].mean(axis=1)
    right = img[Y0:Y1, x1:x1 + PAD].mean(axis=1)
    t = np.linspace(0.0, 1.0, x1 - x0)[None, :, None]
    return left[:, None, :] * (1 - t) + right[:, None, :] * t


def process(path_in, path_out):
    img = np.asarray(Image.open(path_in).convert("RGB")).astype(np.float64)
    out = img.copy()
    layers = []
    for (x0, x1), dx in ((LEFT, DX), (RIGHT, -DX)):
        bg = background(img, x0, x1)
        fg = img[Y0:Y1, x0:x1]
        alpha = np.clip((fg - bg) / np.maximum(255.0 - bg, 1.0), 0, 1).max(axis=2)
        alpha[alpha < 0.03] = 0
        out[Y0:Y1, x0:x1] = bg          # erase the original glyphs
        layers.append((x0 + dx, Y0 + DY, alpha))
    for x, y, a in layers:
        h, w = a.shape
        region = out[y:y + h, x:x + w]
        out[y:y + h, x:x + w] = region * (1 - a[..., None]) + 255.0 * a[..., None]
    Image.fromarray(np.clip(out + 0.5, 0, 255).astype(np.uint8)).save(path_out)


if __name__ == "__main__":
    src, dst = Path(sys.argv[1]), Path(sys.argv[2])
    dst.mkdir(parents=True, exist_ok=True)
    for p in sorted(src.glob("*.png")):
        process(p, dst / p.name)
        print("ok", p.name)
