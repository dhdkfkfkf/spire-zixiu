#!/usr/bin/env python
"""给字修卡图裁「卡图区形状」的透明边。

StS 把卡图按矩形直接画到异形卡图区，不裁剪；卡图资源本身必须带卡图区形状的
透明边，否则会溢出、盖住类型条。这里的形状遮罩取自丰川祥子 / 风云同一套
（assets/card-masks/{attack,skill,power}.png，250x190）。

- 小卡：zixiu/images/cards/<ID>.png（250x190）
- 大图：zixiu/images/cards/<ID>_p.png（500x380，BaseMod 大图读 <img>_p.png）

用法：
    python -I scripts/apply-card-art-masks.py
"""
import os
import re
import sys

from PIL import Image, ImageChops

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CARDS_DIR = os.path.join(ROOT, "src", "main", "java", "zixiu", "cards")
IMG_DIR = os.path.join(ROOT, "src", "main", "resources", "zixiu", "images", "cards")
MASK_DIR = os.path.join(ROOT, "assets", "card-masks")
SMALL = (250, 190)
BIG = (500, 380)
SKIP = {"placeholder"}
TYPE_RE = re.compile(r"CardType\.(ATTACK|SKILL|POWER|STATUS|CURSE)")
ID_RE = re.compile(r'public\s+static\s+final\s+String\s+ID\s*=\s*"([^"]+)"')


def load_types():
    """ID -> attack/skill/power。STATUS / CURSE 用 skill 的卡图区形状。"""
    out = {}
    for name in sorted(os.listdir(CARDS_DIR)):
        if not name.endswith(".java"):
            continue
        s = open(os.path.join(CARDS_DIR, name), encoding="utf-8").read()
        mid = ID_RE.search(s)
        mtype = TYPE_RE.search(s)
        if not mid:
            continue
        t = (mtype.group(1) if mtype else "SKILL").lower()
        if t in ("status", "curse"):
            t = "skill"
        out[mid.group(1)] = t
    return out


def load_masks():
    out = {}
    for kind in ("attack", "skill", "power"):
        p = os.path.join(MASK_DIR, kind + ".png")
        im = Image.open(p).convert("L")
        out[kind] = im
        print("mask", kind, im.size)
    return out


def apply_mask(src, dst, mask, size):
    im = Image.open(src).convert("RGBA")
    m = mask if mask.size == im.size else mask.resize(im.size, Image.LANCZOS)
    im.putalpha(ImageChops.multiply(im.getchannel("A"), m))
    im.save(dst, optimize=True)
    return im.size


def main():
    types = load_types()
    masks = load_masks()
    smalls = sorted(
        f for f in os.listdir(IMG_DIR)
        if f.lower().endswith(".png") and not f.endswith("_p.png")
    )

    done = 0
    missing_type = []
    for f in smalls:
        cid = f[:-4]
        if cid in SKIP:
            continue
        kind = types.get(cid)
        if kind is None:
            missing_type.append(cid)
            kind = "attack"
        mask = masks[kind]

        small = os.path.join(IMG_DIR, f)
        big = os.path.join(IMG_DIR, cid + "_p.png")
        sm = apply_mask(small, small, mask, SMALL)
        bm = None
        if os.path.isfile(big):
            bm = apply_mask(big, big, mask, BIG)
        done += 1
        print("  %-24s %-7s small=%s big=%s" % (cid, kind, sm, bm))

    print("masked cards:", done)
    if missing_type:
        print("no CardType found (fell back to attack):", ", ".join(missing_type))
    return 0


if __name__ == "__main__":
    sys.exit(main())
