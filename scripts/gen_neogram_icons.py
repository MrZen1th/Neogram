#!/usr/bin/env python3
"""
Generate Neogram Liquid Glass launcher icons (WEBP + adaptive foreground/background)
across all Android mipmap densities using Pillow.
"""
import math
import os
import sys
from PIL import Image, ImageDraw, ImageFilter


def render_neogram_icon(size: int, round_mask: bool = False) -> Image.Image:
    # Supersample 2x for ultra-crisp anti-aliased edges
    S = size * 2
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    px = img.load()

    # Minimalist Smoked Silver Crystal Studio background (zero mud/soap)
    for y in range(S):
        ny = y / float(S)
        for x in range(S):
            nx = x / float(S)
            base = int(14 + 34 * (1.0 - ny) + 22 * nx)
            # Crisp upper-right brushed titanium sheen
            dx = nx - 0.78
            dy = ny - 0.18
            d = math.sqrt(dx * dx + dy * dy)
            glow = max(0.0, 1.0 - d * 1.45) ** 2.3
            r = min(255, int(base + glow * 88))
            g = min(255, int(base + 2 + glow * 94))
            b = min(255, int(base + 6 + glow * 104))
            px[x, y] = (r, g, b, 255)

    # Crisp machined crystal inner squircle (thin 1px-feel rim, not soapy)
    card = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    cd = ImageDraw.Draw(card)
    pad = int(S * 0.12)
    rad = int(S * 0.24)
    cd.rounded_rectangle([pad, pad, S - pad, S - pad], radius=rad, fill=(255, 255, 255, 20))
    cd.rounded_rectangle(
        [pad, pad, S - pad, S - pad],
        radius=rad,
        outline=(240, 246, 255, 195),
        width=max(2, int(S * 0.012)),
    )
    img = Image.alpha_composite(img, card)

    # Clean luminous white crystal paper-plane glyph
    fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fg)
    fd.polygon(
        [
            (S * 0.77, S * 0.25),
            (S * 0.21, S * 0.48),
            (S * 0.44, S * 0.57),
        ],
        fill=(252, 254, 255, 255),
    )
    fd.polygon(
        [
            (S * 0.77, S * 0.25),
            (S * 0.50, S * 0.61),
            (S * 0.64, S * 0.76),
        ],
        fill=(226, 234, 244, 245),
    )
    fd.polygon(
        [
            (S * 0.77, S * 0.25),
            (S * 0.44, S * 0.57),
            (S * 0.47, S * 0.71),
            (S * 0.50, S * 0.61),
        ],
        fill=(148, 163, 184, 225),
    )
    img = Image.alpha_composite(img, fg)

    if round_mask:
        mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(mask).ellipse([0, 0, S - 1, S - 1], fill=255)
        img.putalpha(mask)

    return img.resize((size, size), Image.Resampling.LANCZOS)


def main():
    if len(sys.argv) < 2:
        print("Usage: gen_neogram_icons.py <TMessagesProj_dir>")
        sys.exit(1)

    tmsg = sys.argv[1]
    res_appicons = os.path.join(tmsg, "src", "main", "res-appicons")

    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }

    for folder, px in densities.items():
        d = os.path.join(res_appicons, folder)
        if not os.path.isdir(d):
            continue
        icon_sq = render_neogram_icon(px, round_mask=False)
        icon_rd = render_neogram_icon(px, round_mask=True)
        for name in ("ic_launcher.webp", "ic_launcher_foreground.webp"):
            p = os.path.join(d, name)
            if os.path.exists(p) or name == "ic_launcher.webp":
                icon_sq.save(p, "WEBP", quality=95)
        p_round = os.path.join(d, "ic_launcher_round.webp")
        if os.path.exists(p_round):
            icon_rd.save(p_round, "WEBP", quality=95)
        print(f"[ICON] Generated Neogram Liquid Glass icon for {folder} ({px}px)")

    # Update adaptive icon XML if present so our raster icon shows crisply
    anydpi = os.path.join(res_appicons, "mipmap-anydpi-v26")
    for fname in ("ic_launcher.xml", "ic_launcher_round.xml"):
        p = os.path.join(anydpi, fname)
        if os.path.exists(p):
            os.remove(p)
            print(f"[ICON] Removed adaptive override {fname} to display full Liquid Glass mipmap")


if __name__ == "__main__":
    main()
