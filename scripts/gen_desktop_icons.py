#!/usr/bin/env python3
"""
Generate matching Obsidian-Black + Pure White Crystal Desktop icons (.ico for Windows 10/11, .png for Linux Mint).
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFilter


def render_desktop_icon(size: int) -> Image.Image:
    S = max(512, size * 2)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # Sleek obsidian squircle (rounded rectangle) matching Android Neogram v6
    pad = int(S * 0.04)
    rad = int(S * 0.22)
    d.rounded_rectangle([pad, pad, S - pad, S - pad], radius=rad, fill=(6, 7, 10, 255))
    # Razor-thin 1.5% crisp glass silver rim
    d.rounded_rectangle([pad, pad, S - pad, S - pad], radius=rad, outline=(220, 234, 255, 58), width=max(2, int(S * 0.012)))

    # Sculpted pure bright white crystal paper-plane
    fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    tip = (S * 0.74, S * 0.26)
    left = (S * 0.22, S * 0.47)
    mid_l = (S * 0.43, S * 0.56)
    mid_b = (S * 0.46, S * 0.71)
    mid_r = (S * 0.49, S * 0.60)
    bot_r = (S * 0.63, S * 0.75)

    glow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(glow).polygon([tip, left, mid_l, mid_b, bot_r], fill=(210, 236, 255, 45))
    glow = glow.filter(ImageFilter.GaussianBlur(radius=S * 0.03))
    fg = Image.alpha_composite(glow, fg)

    fd = ImageDraw.Draw(fg)
    fd.polygon([tip, left, mid_l], fill=(255, 255, 255, 255))
    fd.polygon([tip, mid_r, bot_r], fill=(238, 246, 255, 255))
    fd.polygon([tip, mid_l, mid_b, mid_r], fill=(115, 132, 152, 245))
    w_line = max(2, int(S * 0.012))
    fd.line([tip, mid_l], fill=(8, 10, 14, 215), width=w_line)
    fd.line([tip, mid_r], fill=(8, 10, 14, 185), width=w_line)

    img = Image.alpha_composite(img, fg)
    return img.resize((size, size), Image.Resampling.LANCZOS)


def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else "."
    os.makedirs(out_dir, exist_ok=True)
    png256 = render_desktop_icon(256)
    png512 = render_desktop_icon(512)
    png256.save(os.path.join(out_dir, "neogram-256.png"), "PNG")
    png512.save(os.path.join(out_dir, "neogram-512.png"), "PNG")
    png256.save(
        os.path.join(out_dir, "neogram.ico"),
        format="ICO",
        sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)],
    )
    print(f"[DESKTOP ICON] Generated neogram.ico, neogram-256.png, neogram-512.png in {out_dir}")


if __name__ == "__main__":
    main()
