#!/usr/bin/env python3
"""
Generate matching Obsidian-Black + Pure White Crystal Desktop icons for Tauri v2 (Windows 10/11 & Linux Mint).
Produces all exact Tauri bundle icons: 32x32.png, 128x128.png, 128x128@2x.png, icon.png, icon.ico, favicon.ico.
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFilter


def render_desktop_icon(size: int) -> Image.Image:
    S = max(512, size * 2)
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # Pure obsidian squircle matching Android Neogram v6
    pad = int(S * 0.04)
    rad = int(S * 0.22)
    d.rounded_rectangle([pad, pad, S - pad, S - pad], radius=rad, fill=(6, 7, 10, 255))
    d.rounded_rectangle(
        [pad, pad, S - pad, S - pad],
        radius=rad,
        outline=(225, 238, 255, 62),
        width=max(2, int(S * 0.012)),
    )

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
    resampling = getattr(Image, "Resampling", Image)
    return img.resize((size, size), resampling.LANCZOS)


def main():
    out_dir = sys.argv[1] if len(sys.argv) > 1 else "."
    os.makedirs(out_dir, exist_ok=True)
    for name, sz in [
        ("32x32.png", 32),
        ("128x128.png", 128),
        ("128x128@2x.png", 256),
        ("icon.png", 512),
        ("Square30x30Logo.png", 30),
        ("Square44x44Logo.png", 44),
        ("Square71x71Logo.png", 71),
        ("Square89x89Logo.png", 89),
        ("Square107x107Logo.png", 107),
        ("Square142x142Logo.png", 142),
        ("Square150x150Logo.png", 150),
        ("Square284x284Logo.png", 284),
        ("Square310x310Logo.png", 310),
        ("StoreLogo.png", 50),
    ]:
        render_desktop_icon(sz).save(os.path.join(out_dir, name), "PNG")

    ico_src = render_desktop_icon(256)
    ico_src.save(
        os.path.join(out_dir, "icon.ico"),
        format="ICO",
        sizes=[(16, 16), (24, 24), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)],
    )
    print(f"[DESKTOP ICON] Generated complete Tauri v2 Obsidian-White icon set in {out_dir}")


if __name__ == "__main__":
    main()
