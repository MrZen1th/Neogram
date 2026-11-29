#!/usr/bin/env python3
"""
Generate Neogram v6 Ultra-Clean Obsidian-Black + Pure Luminous White Crystal App Icons.
Matches sleek dark/monochrome launcher aesthetics (OxygenOS / OneUI / Pixel):
  - Pure deep jet-black (#050608) full-bleed background (ZERO muddy grey circle, ZERO crooked inner square!)
  - Bold, high-contrast, razor-sharp pure white (#FFFFFF) sculpted 3-facet crystal paper-plane
  - Full Android 13+ Adaptive Icon XML with <background>, <foreground>, AND <monochrome>
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFilter


def render_plane_layer(S: int, monochrome: bool = False) -> Image.Image:
    fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fg)

    # Perfectly centered inside Android Adaptive Icon 66% safe zone
    tip = (S * 0.72, S * 0.28)
    left = (S * 0.23, S * 0.48)
    mid_l = (S * 0.43, S * 0.56)
    mid_b = (S * 0.46, S * 0.70)
    mid_r = (S * 0.49, S * 0.60)
    bot_r = (S * 0.62, S * 0.74)

    if monochrome:
        # Pure crisp white silhouette with clean negative-space fold cut for Material You / OxygenOS monochrome
        fd.polygon([tip, left, mid_l], fill=(255, 255, 255, 255))
        fd.polygon([tip, mid_r, bot_r], fill=(255, 255, 255, 255))
        fd.polygon([tip, mid_l, mid_b, mid_r], fill=(255, 255, 255, 130))
        return fg

    # Subtle razor-clean white optical bloom right behind the plane (not muddy grey!)
    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.polygon([tip, left, mid_l, mid_b, bot_r], fill=(210, 236, 255, 42))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=S * 0.032))
    fg = Image.alpha_composite(glow, fg)
    fd = ImageDraw.Draw(fg)

    # Main upper razor-white crystal wing
    fd.polygon([tip, left, mid_l], fill=(255, 255, 255, 255))
    # Lower luminous white-ice wing
    fd.polygon([tip, mid_r, bot_r], fill=(238, 246, 255, 255))
    # Deep sculpted geometric shadow fold (crisp contrast against pure white wings!)
    fd.polygon([tip, mid_l, mid_b, mid_r], fill=(115, 132, 152, 245))
    # Crisp dark bevel separator line so the 3D geometry reads cleanly even at 48px
    w_line = max(2, int(S * 0.011))
    fd.line([tip, mid_l], fill=(10, 12, 16, 210), width=w_line)
    fd.line([tip, mid_r], fill=(10, 12, 16, 180), width=w_line)
    return fg


def render_neogram_icon(size: int, round_mask: bool = False, fg_only: bool = False, monochrome: bool = False) -> Image.Image:
    S = max(256, size * 4)
    if fg_only or monochrome:
        img = render_plane_layer(S, monochrome=monochrome)
    else:
        # Pure luxury jet-black obsidian background (matches dark launcher icons seamlessly!)
        img = Image.new("RGBA", (S, S), (6, 7, 10, 255))
        plane = render_plane_layer(S, monochrome=False)
        img = Image.alpha_composite(img, plane)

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
        icon_fg = render_neogram_icon(int(px * 2.25), fg_only=True)
        icon_mono = render_neogram_icon(int(px * 2.25), monochrome=True)

        icon_sq.save(os.path.join(d, "ic_launcher.webp"), "WEBP", quality=98)
        icon_fg.save(os.path.join(d, "ic_launcher_foreground.webp"), "WEBP", quality=98)
        icon_mono.save(os.path.join(d, "ic_launcher_monochrome.webp"), "WEBP", quality=98)
        p_round = os.path.join(d, "ic_launcher_round.webp")
        if os.path.exists(p_round):
            icon_rd.save(p_round, "WEBP", quality=98)
        print(f"[ICON] Generated crisp Obsidian-White Neogram v6 icon for {folder} ({px}px)")

    # Write clean Adaptive Icon XML with pure obsidian background + crisp foreground + monochrome
    anydpi = os.path.join(res_appicons, "mipmap-anydpi-v26")
    os.makedirs(anydpi, exist_ok=True)
    values_dir = os.path.join(tmsg, "src", "main", "res", "values")
    os.makedirs(values_dir, exist_ok=True)
    with open(os.path.join(values_dir, "neogram_icon_colors.xml"), "w", encoding="utf-8") as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="neogram_icon_bg">#06070A</color>\n</resources>\n')

    adaptive_xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/neogram_icon_bg" />
    <foreground android:drawable="@mipmap/ic_launcher_foreground" />
    <monochrome android:drawable="@mipmap/ic_launcher_monochrome" />
</adaptive-icon>
"""
    for fname in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(anydpi, fname), "w", encoding="utf-8") as f:
            f.write(adaptive_xml)
    print("[ICON] Wrote Adaptive + Monochrome Icon XMLs")


if __name__ == "__main__":
    main()
