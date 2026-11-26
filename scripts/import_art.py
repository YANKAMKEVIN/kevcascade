#!/usr/bin/env python3
"""Importe les illustrations Codex (PNG) vers public/assets en WebP optimisés.
Usage : python3 scripts/import_art.py <dossier_out_codex>
- sprites : recadrés au plus près de l'alpha, 512 px max, WebP qualité 85 ;
- fonds : 1080 px de large max, WebP qualité 80.
"""
import sys, pathlib
from PIL import Image

SRC = pathlib.Path(sys.argv[1])
DST = pathlib.Path(__file__).resolve().parent.parent / 'public' / 'assets'
DST.mkdir(parents=True, exist_ok=True)

def remove_flat_background(im, tol=38):
    """Repli si l'image n'a pas de vraie transparence : détoure le fond uni depuis les bords."""
    from collections import deque
    w, h = im.size
    px = im.load()
    seen = bytearray(w * h)
    q = deque()
    for x in range(w):
        q.append((x, 0)); q.append((x, h - 1))
    for y in range(h):
        q.append((0, y)); q.append((w - 1, y))
    ref = [px[0, 0], px[w - 1, 0], px[0, h - 1], px[w - 1, h - 1]]
    def near(c):
        return any(abs(c[0] - r[0]) + abs(c[1] - r[1]) + abs(c[2] - r[2]) < tol * 3 for r in ref)
    while q:
        x, y = q.popleft()
        i = y * w + x
        if seen[i]:
            continue
        seen[i] = 1
        c = px[x, y]
        if not near(c):
            continue
        px[x, y] = (c[0], c[1], c[2], 0)
        if x > 0: q.append((x - 1, y))
        if x < w - 1: q.append((x + 1, y))
        if y > 0: q.append((x, y - 1))
        if y < h - 1: q.append((x, y + 1))
    return im

for png in sorted(SRC.glob('*.png')):
    im = Image.open(png).convert('RGBA')
    name = png.stem
    if name.startswith('fond_'):
        im = im.convert('RGB')
        if im.width > 1080:
            im = im.resize((1080, round(im.height * 1080 / im.width)), Image.LANCZOS)
        im.save(DST / f'{name}.webp', 'WEBP', quality=80, method=6)
    else:
        if im.getchannel('A').getextrema()[0] > 200:
            im = remove_flat_background(im)
        alpha = im.getchannel('A')
        opaque = alpha.point(lambda a: 255 if a > 24 else 0)
        box = opaque.getbbox()
        if box:
            pad = 6
            box = (max(0, box[0] - pad), max(0, box[1] - pad), min(im.width, box[2] + pad), min(im.height, box[3] + pad))
            im = im.crop(box)
        im.thumbnail((512, 512), Image.LANCZOS)
        im.save(DST / f'{name}.webp', 'WEBP', quality=85, method=6)
    print(f'{name}: {im.size}')
