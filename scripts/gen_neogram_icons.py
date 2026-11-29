#!/usr/bin/env python3
"""
Generate Neogram v5 Sleek Full-Bleed Liquid Glass App Icons (ZERO crooked inner borders!)
Uses Android Adaptive Icon safe-zone proportions so OxygenOS / Pixel / OneUI squircles
and circles crop cleanly with razor-sharp symmetry.
"""
import math
import os
import sys
from PIL import Image, ImageDraw, ImageFilter


def render_neogram_icon(size: int, round_mask: bool = False) -> Image.Image:
    # Supersample 4x for razor-sharp anti-aliased edges
    S = max(256, size * 4)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 255))
    px = img.load()

    # Edge-to-edge deep obsidian-sapphire Liquid Glass field (zero clunky outer borders!)
    for y in range(S):
        ny = y / float(S)
        for x in range(S):
            nx = x / float(S)
            # Smooth deep luxury obsidian -> midnight slate vertical gradient
            r_b = 9.0 + (1.0 - ny) * 18.0 + nx * 6.0
            g_b = 11.0 + (1.0 - ny) * 22.0 + nx * 10.0
            b_b = 16.0 + (1.0 - ny) * 32.0 + nx * 16.0

            # Soft luminous cyan-pearl ambient glow centered behind the crystal orb
            dx = nx - 0.52
            dy = ny - 0.44
            d = math.sqrt(dx * dx + dy * dy)
            orb_glow = max(0.0, 1.0 - d * 1.65) ** 2.2

            # Subtle upper-left silver studio highlight
            dx2 = nx - 0.24
            dy2 = ny - 0.20
            d2 = math.sqrt(dx2 * dx2 + dy2 * dy2)
            top_glow = max(0.0, 1.0 - d2 * 1.9) ** 2.6

            r = min(255, int(r_b + orb_glow * 44 + top_glow * 48))
            g = min(255, int(g_b + orb_glow * 108 + top_glow * 56))
            b = min(255, int(b_b + orb_glow * 148 + top_glow * 70))
            px[x, y] = (r, g, b, 255)

    # Centered translucent circular Liquid Glass lens (stays 100% inside Adaptive safe zone!)
    lens = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ld = ImageDraw.Draw(lens)
    pad = int(S * 0.19)
    ld.ellipse([pad, pad, S - pad, S - pad], fill=(255, 255, 255, 22))
    # Subtle soft top crescent sheen inside the circle
    sheen = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sheen)
    sd.ellipse([pad + int(S * 0.04), pad + int(S * 0.02), S - pad - int(S * 0.04), int(S * 0.56)], fill=(255, 255, 255, 20))
    sheen = sheen.filter(ImageFilter.GaussianBlur(radius=S * 0.035))
    # Mask sheen strictly inside the circle
    cmask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(cmask).ellipse([pad, pad, S - pad, S - pad], fill=255)
    sheen.putalpha(Image.eval(sheen.split()[3], lambda a: a))
    lens = Image.composite(Image.alpha_composite(lens, sheen), lens, cmask)
    # Razor-thin 1.2% circular crystal edge
    ImageDraw.Draw(lens).ellipse(
        [pad, pad, S - pad, S - pad],
        outline=(232, 244, 255, 130),
        width=max(2, int(S * 0.008)),
    )
    img = Image.alpha_composite(img, lens)

    # Soft drop shadow under paper plane
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    shd = ImageDraw.Draw(shadow)
    shd.polygon(
        [
            (S * 0.69, S * 0.34),
            (S * 0.28, S * 0.50),
            (S * 0.45, S * 0.57),
            (S * 0.48, S * 0.69),
            (S * 0.59, S * 0.72),
        ],
        fill=(0, 8, 20, 120),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(radius=S * 0.028))
    img = Image.alpha_composite(img, shadow)

    # Perfectly centered, sculpted 3-facet crystal Telegram plane
    fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fg)
    tip = (S * 0.68, S * 0.32)
    left = (S * 0.28, S * 0.49)
    mid_l = (S * 0.45, S * 0.56)
    mid_b = (S * 0.48, S * 0.67)
    mid_r = (S * 0.50, S * 0.59)
    bot_r = (S * 0.60, S * 0.70)

    # Main upper bright crystal wing
    fd.polygon([tip, left, mid_l], fill=(252, 254, 255, 255))
    # Lower luminous wing
    fd.polygon([tip, mid_r, bot_r], fill=(224, 238, 252, 248))
    # Inner metallic shadow fold
    fd.polygon([tip, mid_l, mid_b, mid_r], fill=(138, 172, 208, 235))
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
                icon_sq.save(p, "WEBP", quality=96)
        p_round = os.path.join(d, "ic_launcher_round.webp")
        if os.path.exists(p_round):
            icon_rd.save(p_round, "WEBP", quality=96)
        print(f"[ICON] Generated sleek Neogram v5 icon for {folder} ({px}px)")

    anydpi = os.path.join(res_appicons, "mipmap-anydpi-v26")
    for fname in ("ic_launcher.xml", "ic_launcher_round.xml"):
        p = os.path.join(anydpi, fname)
        if os.path.exists(p):
            os.remove(p)
            print(f"[ICON] Removed adaptive override {fname}")


if __name__ == "__main__":
    main()
