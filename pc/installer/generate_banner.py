"""Generate Inno Setup wizard-banner.bmp synced directly to MyAppVersion in ClipFetch.iss."""
from __future__ import annotations

import os
import re
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ISS_PATH = os.path.join(HERE, "ClipFetch.iss")
ICON_PATH = os.path.join(ROOT, "web", "static", "icon-512.png")
OUT_PATH = os.path.join(HERE, "wizard-banner.bmp")

W, H = 328, 628
BG = (19, 21, 33)
ACCENT_TOP = (255, 71, 71)
ACCENT_BOT = (208, 50, 82)
PILL_BG = (28, 18, 30)
PILL_BORDER = (208, 50, 82)
PILL_TEXT = (255, 130, 148)
DIVIDER = (46, 52, 74)
TEXT_MAIN = (245, 247, 252)
TEXT_SUB = (182, 190, 210)
TEXT_MUTED = (130, 140, 165)


def read_iss_version() -> str:
    with open(ISS_PATH, "r", encoding="utf-8") as f:
        text = f.read()
    m = re.search(r'#define\s+MyAppVersion\s+"([^"]+)"', text)
    if not m:
        raise RuntimeError(f"Could not find MyAppVersion in {ISS_PATH}")
    return m.group(1)


def load_font(name: str, size: int) -> ImageFont.FreeTypeFont:
    font_path = os.path.join(r"C:\Windows\Fonts", name)
    return ImageFont.truetype(font_path, size)


def draw_centered(draw: ImageDraw.ImageDraw, text: str, y: int, font: ImageFont.FreeTypeFont, fill: tuple[int, int, int]) -> None:
    bbox = draw.textbbox((0, 0), text, font=font)
    tw = bbox[2] - bbox[0]
    x = (W + 4 - tw) // 2
    draw.text((x, y), text, font=font, fill=fill)


def main() -> None:
    version = f"v{read_iss_version()}"
    # Render at 2x for crisp anti-aliased edges, then downsample
    scale = 2
    img = Image.new("RGB", (W * scale, H * scale), BG)
    draw = ImageDraw.Draw(img)

    # Left vertical gradient accent stripe (4px wide at 1x)
    stripe_w = 5 * scale
    for py in range(H * scale):
        t = py / max(1, H * scale - 1)
        r = int(ACCENT_TOP[0] + (ACCENT_BOT[0] - ACCENT_TOP[0]) * t)
        g = int(ACCENT_TOP[1] + (ACCENT_BOT[1] - ACCENT_TOP[1]) * t)
        b = int(ACCENT_TOP[2] + (ACCENT_BOT[2] - ACCENT_TOP[2]) * t)
        draw.line([(0, py), (stripe_w - 1, py)], fill=(r, g, b))

    # App icon
    icon = Image.open(ICON_PATH).convert("RGBA")
    icon_size = 114 * scale
    icon = icon.resize((icon_size, icon_size), Image.Resampling.LANCZOS)
    ix = (W * scale + stripe_w - icon_size) // 2
    iy = 96 * scale
    img.paste(icon, (ix, iy), icon)

    f_title = load_font("segoeuib.ttf", 38 * scale)
    f_pill = load_font("segoeuib.ttf", 14 * scale)
    f_sub = load_font("segoeuib.ttf", 14 * scale)
    f_body = load_font("segoeui.ttf", 12 * scale)
    f_small = load_font("segoeui.ttf", 11 * scale)
    f_author = load_font("segoeuib.ttf", 11 * scale)

    def dc(text: str, y: int, font: ImageFont.FreeTypeFont, fill: tuple[int, int, int]) -> None:
        bbox = draw.textbbox((0, 0), text, font=font)
        tw = bbox[2] - bbox[0]
        x = (W * scale + stripe_w - tw) // 2 - bbox[0]
        draw.text((x, y * scale), text, font=font, fill=fill)

    # Title
    dc("ClipFetch", 232, f_title, TEXT_MAIN)

    # Version pill
    pill_w, pill_h = 112 * scale, 28 * scale
    px0 = (W * scale + stripe_w - pill_w) // 2
    py0 = 290 * scale
    draw.rounded_rectangle(
        [px0, py0, px0 + pill_w, py0 + pill_h],
        radius=14 * scale,
        fill=PILL_BG,
        outline=PILL_BORDER,
        width=int(1.5 * scale),
    )
    bbox = draw.textbbox((0, 0), version, font=f_pill)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    draw.text(
        (px0 + (pill_w - tw) // 2 - bbox[0], py0 + (pill_h - th) // 2 - bbox[1]),
        version,
        font=f_pill,
        fill=PILL_TEXT,
    )

    # Divider 1
    draw.line([(32 * scale, 350 * scale), ((W - 28) * scale, 350 * scale)], fill=DIVIDER, width=scale)

    # Tagline + all 7 platforms
    dc("Multi-Platform Downloader", 370, f_sub, TEXT_SUB)
    dc("YouTube  ·  Instagram  ·  Facebook", 404, f_body, TEXT_MUTED)
    dc("X  ·  Spotify  ·  Snapchat  ·  TikTok", 424, f_body, TEXT_MUTED)

    # Divider 2
    draw.line([(32 * scale, 462 * scale), ((W - 28) * scale, 462 * scale)], fill=DIVIDER, width=scale)

    # Feature highlights
    dc("Exact Sizes  ·  HD Preview", 482, f_body, TEXT_SUB)
    dc("Fast Trimming  ·  No Ads", 502, f_body, TEXT_SUB)
    dc("Stories  ·  VPN / Proxy Control", 522, f_body, TEXT_SUB)

    # Footer
    dc("By Parth Sharma", 568, f_author, TEXT_SUB)
    dc("MIT License  ·  © 2026", 588, f_small, TEXT_MUTED)

    out = img.resize((W, H), Image.Resampling.LANCZOS)
    out.save(OUT_PATH, format="BMP")
    print(f"Generated {OUT_PATH} ({out.size[0]}x{out.size[1]}) for {version}")


if __name__ == "__main__":
    main()
