#!/usr/bin/env python3
"""Store-material pipeline for 灯下回信 / Letters Under the Lamp.

Composes the PICO Vibe Lab / Space Program marketing images from the REAL
Compose screens rendered on the JVM by the Roborazzi/Robolectric screenshot
tests (``app/src/test/.../screenshot/StoreScreenScreenshotTest.kt``):

  store/screens/real-desk-default-zh.png   desk window, default season (winter)
  store/screens/real-desk-autumn-zh.png    desk window, Autumn theme
  store/screens/real-desk-en.png           desk window, English locale
  store/screens/real-reader-zh.png         opened letter, Noto Serif SC body
  store/screens/real-writing-future-zh.png  writing desk, future date picker
  store/screens/real-reader-future-zh.png  preview-due future letter + ritual banner

Regenerate the screenshots first:

  JAVA_HOME=$HOME/.local/share/mise/installs/java/temurin-21 \\
  ANDROID_HOME=$HOME/Library/Android/sdk \\
  ./gradlew --no-daemon :app:recordStoreScreens

Then build the store JPGs (Pillow required; the repo uses a local venv):

  /tmp/lamp-assets-venv/bin/python tools/make_poster.py

Outputs (all exact pixel sizes, JPEG <= 5 MiB):

  store/poster-2560x1440.jpg        wide poster, title left / real desk right
  store/detail-1.jpg                desk window (2560x1440)
  store/detail-2.jpg                letter reader (2560x1440)
  store/detail-3.jpg                writing desk + future date picker (2560x1440)
  store/detail-4.jpg                future-letter expiry ritual banner (2560x1440)
  store/square-poster-1024.jpg      Space Program square poster with the icon

``--screenshot PATH`` overrides the desk image used for the poster and
detail-1 (e.g. a future real-headset capture); ``--desk/--reader/--writing``
override the detail-1..3 source images independently. detail-4 always uses
``store/screens/real-reader-future-zh.png``.
"""

from __future__ import annotations

import argparse
import io
import sys
from pathlib import Path

try:
    from PIL import Image, ImageDraw, ImageFilter, ImageFont
except ImportError:  # pragma: no cover
    sys.stderr.write(
        "ERROR: Pillow is required by tools/make_poster.py.\n"
        "Use the project venv:  /tmp/lamp-assets-venv/bin/python tools/make_poster.py\n"
        "or create one:  python3 -m venv .venv && .venv/bin/pip install pillow\n"
    )
    raise SystemExit(2)

W, H = 2560, 1440
SQUARE = 1024
MAX_JPG_BYTES = 5 * 1024 * 1024

# ---- Lamp brand palette (mirrors app/src/main/.../tokens/LampTokens.kt) ----
INK = (35, 32, 26)          # LampTokens.Ink1 warm near-black
INK_SECONDARY = (76, 70, 60)  # Ink2
INK_MUTED = (107, 99, 84)  # Ink3
CLAY = (192, 95, 60)       # LampTokens.Accent
CLAY_DEEP = (168, 78, 46)  # LampTokens.AccentPressed / PrimaryAction #A84E2E
# Darker pressed clay for the large English poster title (Glass P2-6):
# #93401F is LampTokens.PrimaryActionPressed. On the sampled warm gradient
# behind the 88px title it measures ~5.2:1 (AA for large text and then some),
# versus ~4.0:1 for CLAY_DEEP at that position.
CLAY_DEEPER = (147, 64, 31)  # LampTokens.PrimaryActionPressed #93401F
ESPRESSO = (46, 41, 32)    # PrimaryButtonTop
CREAM = (255, 253, 248)    # Paper2
PAPER_TOP = (250, 248, 243)  # Paper1
PAPER_BOTTOM = (226, 214, 192)  # warm desk-wall gradient end
WARM_GLOW = (214, 160, 96)
HAIRLINE = (214, 200, 178)
# Small footer copy sits directly on the warm gradient; Ink3 (107, 99, 84)
# measures only ~4.2:1 there, so use a deeper warm gray (~5.2:1 on the
# sampled gradient bottom) to keep 28px regular text at WCAG AA.
FOOTER_INK = (92, 84, 70)  # #5C5446


# --------------------------------------------------------------------------- #
# Fonts and text
# --------------------------------------------------------------------------- #

def load_font(size: int, weight: int = 700, font_path: Path | None = None) -> ImageFont.FreeTypeFont:
    candidates = []
    if font_path is not None:
        candidates.append(font_path)
    root = Path(__file__).resolve().parent.parent
    candidates.append(root / "tools/fonts/NotoSansSC-VF.ttf")
    candidates.extend(
        [
            Path("/System/Library/Fonts/PingFang.ttc"),
            Path("/System/Library/Fonts/Hiragino Sans GB.ttc"),
            Path("/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc"),
            Path("/usr/share/fonts/truetype/noto/NotoSansSC-Regular.ttf"),
        ]
    )
    for path in candidates:
        try:
            font = ImageFont.truetype(str(path), size)
            try:
                font.set_variation_by_axes([weight])
            except Exception:
                try:
                    font.set_variation_by_name("Bold" if weight >= 600 else "Regular")
                except Exception:
                    pass
            return font
        except Exception:
            continue
    return ImageFont.load_default()


def text_width(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont) -> float:
    box = draw.textbbox((0, 0), text, font=font)
    return box[2] - box[0]


def _tokenize(text: str) -> list[tuple[str, str]]:
    """Split text into CJK characters, Latin words, whitespace and newlines."""
    tokens: list[tuple[str, str]] = []
    i = 0
    while i < len(text):
        ch = text[i]
        if ch == "\n":
            tokens.append(("nl", ch))
            i += 1
        elif ch.isspace():
            j = i
            while j < len(text) and text[j].isspace():
                j += 1
            tokens.append(("space", text[i:j]))
            i = j
        elif ord(ch) > 0x2E7F:  # CJK ideographs and full-width punctuation
            tokens.append(("cjk", ch))
            i += 1
        else:
            j = i
            while j < len(text) and not text[j].isspace() and ord(text[j]) <= 0x2E7F:
                j += 1
            tokens.append(("word", text[i:j]))
            i = j
    return tokens


def wrap_cjk(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont, max_width: int) -> list[str]:
    """Greedy wrap that breaks CJK per character but keeps Latin words intact."""
    lines: list[str] = []
    current = ""
    for kind, token in _tokenize(text):
        if kind == "nl":
            lines.append(current.rstrip())
            current = ""
            continue
        if kind == "space":
            if current and not current.endswith(" "):
                current += " "
            continue
        candidate = current + token
        if text_width(draw, candidate, font) <= max_width or not current.strip():
            current = candidate
        else:
            lines.append(current.rstrip())
            current = token
    if current.strip():
        lines.append(current.rstrip())
    return lines


def draw_text_block(
    draw: ImageDraw.ImageDraw,
    text: str,
    xy: tuple[int, int],
    font: ImageFont.ImageFont,
    fill: tuple[int, int, int],
    max_width: int | None = None,
    line_gap: int = 12,
) -> int:
    x, y = xy
    if max_width is None:
        draw.text((x, y), text, font=font, fill=fill)
        return y + font.size
    lines = wrap_cjk(draw, text, font, max_width)
    for line in lines:
        draw.text((x, y), line, font=font, fill=fill)
        y += font.size + line_gap
    return y - line_gap


def rounded_pill(
    draw: ImageDraw.ImageDraw,
    xy: tuple[int, int, int, int],
    fill: tuple[int, int, int, int] | None,
    outline: tuple[int, int, int, int] | None = None,
    width: int = 2,
    radius: int | None = None,
) -> None:
    x0, y0, x1, y1 = xy
    r = radius if radius is not None else (y1 - y0) // 2
    draw.rounded_rectangle(xy, radius=r, fill=fill, outline=outline, width=width)


# --------------------------------------------------------------------------- #
# Backgrounds and frames
# --------------------------------------------------------------------------- #

def gradient_bg(size: tuple[int, int], top=PAPER_TOP, bottom=PAPER_BOTTOM) -> Image.Image:
    w, h = size
    column = Image.new("RGB", (1, h))
    px = column.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))  # type: ignore
    return column.resize((w, h), Image.Resampling.BILINEAR)


def add_glows(canvas: Image.Image) -> None:
    """Soft warm lamp-light glows (the poster's ambient lighting)."""
    w, h = canvas.size
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.ellipse((-w * 0.18, -h * 0.28, w * 0.5, h * 0.55), fill=CLAY + (34,))
    d.ellipse((w * 0.62, h * 0.55, w * 1.2, h * 1.25), fill=WARM_GLOW + (42,))
    d.ellipse((w * 0.35, -h * 0.2, w * 0.9, h * 0.35), fill=(255, 226, 180, 34))
    layer = layer.filter(ImageFilter.GaussianBlur(120))
    canvas.alpha_composite(layer)


def decorative_rings(canvas: Image.Image, box: tuple[int, int, int, int]) -> None:
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    for r, alpha, width in ((760, 22, 6), (620, 30, 4), (480, 20, 3)):
        d.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CLAY + (alpha,), width=width)
    canvas.alpha_composite(layer)


def cover_fit(image: Image.Image, box_w: int, box_h: int) -> Image.Image:
    """Scale image to cover box, center-crop to exact box size."""
    src_w, src_h = image.size
    scale = max(box_w / src_w, box_h / src_h)
    new_w, new_h = max(1, round(src_w * scale)), max(1, round(src_h * scale))
    resized = image.resize((new_w, new_h), Image.Resampling.LANCZOS)
    left = (new_w - box_w) // 2
    top = (new_h - box_h) // 2
    return resized.crop((left, top, left + box_w, top + box_h))


def rounded_frame(
    canvas: Image.Image,
    content: Image.Image,
    box: tuple[int, int, int, int],
    radius: int,
    shadow: bool = True,
    border: bool = True,
) -> None:
    """Paste ``content`` cover-fitted into ``box`` with a rounded mask, warm
    shadow and a light reflective rim (mirrors LampTokens glass surfaces)."""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    if shadow:
        shadow_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow_layer)
        sd.rounded_rectangle((x0, y0 + 26, x1, y1 + 26), radius=radius, fill=(66, 50, 30, 96))
        shadow_layer = shadow_layer.filter(ImageFilter.GaussianBlur(34))
        canvas.alpha_composite(shadow_layer)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), radius=radius, fill=255)
    fitted = cover_fit(content.convert("RGBA"), w, h)
    canvas.paste(fitted, (x0, y0), mask)
    if border:
        bd = ImageDraw.Draw(canvas)
        bd.rounded_rectangle(box, radius=radius, outline=(255, 255, 255, 235), width=4)
        bd.rounded_rectangle(
            (x0 + 3, y0 + 3, x1 - 3, y1 - 3), radius=radius - 3, outline=CLAY + (56,), width=2
        )


def measure_bullet_list(draw: ImageDraw.ImageDraw, items: list[str],
                        font: ImageFont.ImageFont, max_text_width: int, gap: int = 40) -> int:
    """Total pixel height of [draw_bullet_list] for the same inputs."""
    line_h = font.size + 14
    total = 0
    for item in items:
        lines = wrap_cjk(draw, item, font, max_text_width - 44)
        total += len(lines) * line_h + gap - 14
    return total


def draw_bullet_list(
    draw: ImageDraw.ImageDraw,
    items: list[str],
    xy: tuple[int, int],
    max_width: int,
    font: ImageFont.ImageFont,
    gap: int = 34,
    marker_color: tuple[int, int, int] = CLAY,
    text_fill: tuple[int, int, int] = INK_SECONDARY,
) -> int:
    """Draw clay-dot feature lines with CJK wrapping; returns the y after."""
    x, y = xy
    line_h = font.size + 14
    for item in items:
        lines = wrap_cjk(draw, item, font, max_width - 44)
        dot_cy = y + font.size // 2 + 4
        draw.ellipse((x, dot_cy - 7, x + 14, dot_cy + 7), fill=marker_color)
        ty = y
        for line in lines:
            draw.text((x + 34, ty), line, font=font, fill=text_fill)
            ty += line_h
        y = ty + gap - 14
    return y


# --------------------------------------------------------------------------- #
# Compositions
# --------------------------------------------------------------------------- #

POSTER_CHIPS = [
    "注视 1 秒启封",
    "未来信日期封存",
    "春夏秋冬主题",
    "2200–4000K 色温",
    "字号 18–34sp",
    "行距 1.5–2.2",
    "TXT / PNG 导出",
    "离线 · 无账号",
    "中文 / English",
]

POSTER_SUBTITLE = (
    "暖色台灯下的安静空间写信应用：注视信封约一秒启封，信纸在独立窗口以衬线排版展开；"
    "写给未来的自己，约定启封日期，到期前只显示倒计时。"
)

POSTER_FOOTER = "github.com/Boulea7/lamp-letters-xr  ·  MIT License  ·  PICO Space Pro / Vibe Lab"


def make_wide_poster(desk: Image.Image, font_path: Path | None,
                     title_zh: str, title_en: str, subtitle: str) -> Image.Image:
    canvas = gradient_bg((W, H)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)

    font_badge = load_font(34, 600, font_path)
    font_title = load_font(176, 700, font_path)
    font_title_en = load_font(88, 700, font_path)
    font_sub = load_font(40, 400, font_path)
    font_chip = load_font(30, 600, font_path)
    font_footer = load_font(28, 400, font_path)
    font_caption = load_font(34, 600, font_path)

    left_x = 150
    # Brand badge. The 34px semibold cream label is small text: CREAM
    # #FFFDF8 on CLAY #C05F3C is only ~4.2:1 (below WCAG AA 4.5). The pill
    # therefore uses the deeper brand clay CLAY_DEEP #A84E2E (the app's
    # AccentPressed token / glass --accent-strong), which gives 5.44:1.
    badge_text = "PICO SPATIAL COMPOSE · 空间写信"
    bw = text_width(d, badge_text, font_badge) + 64
    rounded_pill(d, (left_x, 128, left_x + int(bw), 202), fill=CLAY_DEEP, radius=37)
    d.text((left_x + 32, 142), badge_text, font=font_badge, fill=CREAM)

    # Titles (title left; the real desk screen sits on the right).
    d.text((left_x - 8, 238), title_zh, font=font_title, fill=INK)
    # Glass P2-6: the 88px English title sits on the mid-gradient where
    # CLAY_DEEP #A84E2E only reaches ~4.0:1; CLAY_DEEPER #93401F (~5.2:1)
    # keeps the large title at WCAG AA with margin.
    d.text((left_x + 4, 468), title_en, font=font_title_en, fill=CLAY_DEEPER)

    # Subtitle.
    draw_text_block(d, subtitle, (left_x, 628), font_sub, INK_SECONDARY,
                    max_width=1010, line_gap=16)

    # Feature chips (wrap into rows within the left column).
    cx = left_x
    cy = 906
    for chip in POSTER_CHIPS:
        cw = int(text_width(d, chip, font_chip)) + 56
        ch = 72
        if cx + cw > 1200:
            cx = left_x
            cy += 92
        rounded_pill(d, (cx, cy, cx + cw, cy + ch), fill=(255, 255, 255, 238),
                     outline=HAIRLINE + (255,), width=2, radius=36)
        d.ellipse((cx + 26, cy + ch // 2 - 7, cx + 40, cy + ch // 2 + 7), fill=CLAY)
        d.text((cx + 52, cy + 16), chip, font=font_chip, fill=INK)
        cx += cw + 24

    d.text((left_x, 1306), POSTER_FOOTER, font=font_footer, fill=FOOTER_INK)

    # Right-side real desk screenshot in an aspect-matched glass frame.
    frame_box = (1230, 300, 2420, 1022)  # 1190x722 ~= desk 2240x1360 (1.647)
    decorative_rings(canvas, (1180, 240, 2470, 1140))
    rounded_frame(canvas, desk, frame_box, radius=44)

    # Floating caption pill under the frame. Glass P2-7: the pill is
    # right-aligned to the frame's right edge instead of pinned to the frame's
    # left x, which left the lower-right of the composition visually weightless.
    caption = "书桌 · 信纸 · 写信台  三窗口协同"
    cap_w = int(text_width(d, caption, font_caption)) + 64
    cap_x = frame_box[2] - cap_w
    rounded_pill(d, (cap_x, 1062, cap_x + cap_w, 1132), fill=ESPRESSO + (238,), radius=35)
    d.text((cap_x + 32, 1078), caption, font=font_caption, fill=CREAM)

    return canvas.convert("RGB")


def make_detail_wide(shot: Image.Image, font_path: Path | None,
                     caption_zh: str, caption_en: str) -> Image.Image:
    """Detail image for the wide desk shot: caption band + centered frame."""
    canvas = gradient_bg((W, H), (255, 253, 248), (224, 212, 188)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)

    font_cap = load_font(84, 700, font_path)
    font_cap_en = load_font(40, 700, font_path)
    d.text((110, 64), caption_zh, font=font_cap, fill=INK)
    d.text((114, 172), caption_en, font=font_cap_en, fill=CLAY_DEEP)

    # Aspect-preserving frame inside the band below the caption.
    area = (80, 268, 2480, 1408)
    ax0, ay0, ax1, ay1 = area
    aw, ah = ax1 - ax0, ay1 - ay0
    src_ar = shot.size[0] / shot.size[1]
    frame_h = ah
    frame_w = int(frame_h * src_ar)
    if frame_w > aw:
        frame_w = aw
        frame_h = int(frame_w / src_ar)
    fx0 = ax0 + (aw - frame_w) // 2
    fy0 = ay0 + (ah - frame_h) // 2
    frame_box = (fx0, fy0, fx0 + frame_w, fy0 + frame_h)
    decorative_rings(canvas, (fx0 - 120, fy0 - 80, fx0 + frame_w + 120, fy0 + frame_h + 80))
    rounded_frame(canvas, shot, frame_box, radius=40)
    return canvas.convert("RGB")


def make_detail_side(shot: Image.Image, font_path: Path | None,
                     caption_zh: str, caption_en: str, bullets: list[str],
                     frame_side: str) -> Image.Image:
    """Detail image for the portrait reader or the near-square writing shot:
    caption band, aspect-matched frame on one side, bullet list on the other."""
    canvas = gradient_bg((W, H), (255, 253, 248), (224, 212, 188)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)

    font_cap = load_font(76, 700, font_path)
    font_cap_en = load_font(38, 700, font_path)
    font_bullet = load_font(36, 500, font_path)
    d.text((110, 60), caption_zh, font=font_cap, fill=INK)
    d.text((114, 160), caption_en, font=font_cap_en, fill=CLAY_DEEP)

    top, bottom = 250, 1408
    if frame_side == "right":
        frame_area = (1500, top, 2470, bottom)
        bullet_x = 118
        bullet_max_w = 1300
    else:  # frame on the left, bullets on the right
        frame_area = (90, top, 1560, bottom)
        bullet_x = 1640
        bullet_max_w = 820

    ax0, ay0, ax1, ay1 = frame_area
    aw, ah = ax1 - ax0, ay1 - ay0
    src_ar = shot.size[0] / shot.size[1]
    frame_h = ah
    frame_w = int(frame_h * src_ar)
    if frame_w > aw:
        frame_w = aw
        frame_h = int(frame_w / src_ar)
    fx0 = ax0 + (aw - frame_w) // 2
    fy0 = ay0 + (ah - frame_h) // 2
    frame_box = (fx0, fy0, fx0 + frame_w, fy0 + frame_h)
    rounded_frame(canvas, shot, frame_box, radius=40)

    # Tight glass card around the bullet list, vertically centered on the frame.
    block_h = measure_bullet_list(d, bullets, font_bullet, bullet_max_w, gap=40)
    pad_x, pad_y = 36, 44
    card_w = bullet_max_w + 34 + pad_x * 2
    card_h = block_h + pad_y * 2
    card_x = bullet_x - pad_x
    card_y0 = int((frame_box[1] + frame_box[3]) / 2 - card_h / 2)
    card_layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    cd = ImageDraw.Draw(card_layer)
    cd.rounded_rectangle((card_x, card_y0, card_x + card_w, card_y0 + card_h),
                         radius=36, fill=(255, 255, 255, 214),
                         outline=HAIRLINE + (255,), width=2)
    canvas.alpha_composite(card_layer)
    draw_bullet_list(d, bullets, (bullet_x, card_y0 + pad_y), bullet_max_w,
                     font_bullet, gap=40)
    return canvas.convert("RGB")


def make_square_poster(icon: Image.Image | None, font_path: Path | None,
                       title_zh: str, title_en: str) -> Image.Image:
    canvas = gradient_bg((SQUARE, SQUARE), (250, 248, 243), (226, 214, 192)).convert("RGBA")
    add_glows(canvas)
    d = ImageDraw.Draw(canvas)
    if icon is not None:
        # Glass P3-12: the old 460px icon box left the 1024 square poster with
        # an empty middle band; enlarge the mark to 580px and re-center it.
        icon_size = 580
        icon_box = ((SQUARE - icon_size) // 2, 140,
                    (SQUARE + icon_size) // 2, 140 + icon_size)  # (222,140,802,720)
        icon_radius = int(icon_size * 104 / 460)  # keep the original corner ratio
        # Soft shadow under the icon.
        sh = Image.new("RGBA", (SQUARE, SQUARE), (0, 0, 0, 0))
        sd = ImageDraw.Draw(sh)
        sd.rounded_rectangle((icon_box[0], icon_box[1] + 30, icon_box[2], icon_box[3] + 30),
                              radius=icon_radius, fill=(66, 50, 30, 80))
        sh = sh.filter(ImageFilter.GaussianBlur(30))
        canvas.alpha_composite(sh)
        mask = Image.new("L", (icon_size, icon_size), 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, icon_size, icon_size),
                                               radius=icon_radius, fill=255)
        icon_fit = cover_fit(icon.convert("RGBA"), icon_size, icon_size)
        canvas.paste(icon_fit, (icon_box[0], icon_box[1]), mask)
        bd = ImageDraw.Draw(canvas)
        bd.rounded_rectangle(icon_box, radius=icon_radius, outline=(255, 255, 255, 235), width=4)

    font_title = load_font(118, 700, font_path)
    font_en = load_font(58, 700, font_path)
    font_tagline = load_font(32, 500, font_path)
    zh_w = text_width(d, title_zh, font_title)
    d.text(((SQUARE - zh_w) / 2, 742), title_zh, font=font_title, fill=INK)
    en_w = text_width(d, title_en, font_en)
    d.text(((SQUARE - en_w) / 2, 884), title_en, font=font_en, fill=CLAY_DEEP)
    # Quiet brand tagline under the English title (the app's en brandTagline).
    tagline = "A quiet desk for letters to time"
    tag_w = text_width(d, tagline, font_tagline)
    d.text(((SQUARE - tag_w) / 2, 956), tagline, font=font_tagline, fill=INK_SECONDARY)
    return canvas.convert("RGB")


def save_jpg_limited(image: Image.Image, path: Path, max_bytes: int) -> int:
    # Glass P3-17: start at q92 (was q90) to reduce JPEG ringing around the
    # CJK glyph edges; the loop still steps down until the <=5 MiB cap holds.
    quality = 92
    while quality >= 55:
        buf = io.BytesIO()
        image.save(buf, format="JPEG", quality=quality, optimize=True)
        data = buf.getvalue()
        if len(data) <= max_bytes or quality == 55:
            path.write_bytes(data)
            return len(data)
        quality -= 5
    raise RuntimeError("could not compress JPEG under limit")


def load_shot(path: Path, role: str) -> Image.Image:
    if not path.exists():
        print(f"ERROR: {role} screenshot not found: {path}", file=sys.stderr)
        print("       Generate the real Compose screens first:", file=sys.stderr)
        print("       ./gradlew --no-daemon :app:recordStoreScreens", file=sys.stderr)
        raise SystemExit(2)
    img = Image.open(path)
    print(f"[..] {role}: {path} ({img.size[0]}x{img.size[1]})")
    return img


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Generate 灯下回信 store poster/detail/square JPGs from real Compose screenshots.")
    default_root = Path(__file__).resolve().parent.parent
    parser.add_argument("--root", type=Path, default=default_root)
    parser.add_argument("--out-dir", type=Path, default=None, help="Output directory (default: <root>/store)")
    parser.add_argument("--screens-dir", type=Path, default=None, help="Screenshot directory (default: <root>/store/screens)")
    parser.add_argument("--desk", type=Path, default=None, help="Desk screenshot (default: store/screens/real-desk-default-zh.png)")
    parser.add_argument("--reader", type=Path, default=None, help="Reader screenshot (default: store/screens/real-reader-zh.png)")
    parser.add_argument("--writing", type=Path, default=None, help="Writing screenshot (default: store/screens/real-writing-future-zh.png)")
    parser.add_argument("--screenshot", type=Path, default=None,
                        help="Override the desk image for the poster and detail-1 (e.g. a headset capture)")
    parser.add_argument("--font", type=Path, default=None, help="TTF/OTF font (default: bundled Noto Sans SC)")
    parser.add_argument("--title", default="灯下回信")
    parser.add_argument("--title-en", default="Letters Under the Lamp")
    parser.add_argument("--subtitle", default=POSTER_SUBTITLE)
    args = parser.parse_args(argv)

    root = args.root.resolve()
    out_dir = (args.out_dir or (root / "store")).resolve()
    screens_dir = (args.screens_dir or (root / "store" / "screens")).resolve()
    out_dir.mkdir(parents=True, exist_ok=True)
    font_path = args.font.resolve() if args.font else None

    desk_path = (args.screenshot or args.desk or (screens_dir / "real-desk-default-zh.png")).resolve()
    reader_path = (args.reader or (screens_dir / "real-reader-zh.png")).resolve()
    writing_path = (args.writing or (screens_dir / "real-writing-future-zh.png")).resolve()

    desk = load_shot(desk_path, "desk")
    reader = load_shot(reader_path, "reader")
    writing = load_shot(writing_path, "writing")
    future_reader = load_shot(screens_dir / "real-reader-future-zh.png", "future reader")

    poster = make_wide_poster(desk, font_path, args.title, args.title_en, args.subtitle)
    detail1 = make_detail_wide(
        desk, font_path,
        "书桌主窗 · 暖色台灯与信匣",
        "The desk: lamp, envelope shelf and control rail",
    )
    detail2 = make_detail_side(
        reader, font_path,
        "信纸阅读窗 · 衬线排版与出处",
        "Letter reader: serif typography, source notes, export",
        [
            "Noto Serif SC 衬线正文，标题与书信同一体",
            "字号 18–34sp、行距 1.5–2.2 可调并记忆滚动",
            "三封公有领域名人书信，附出处与版权依据",
            "导出 UTF-8 文本与衬线排版 PNG",
        ],
        frame_side="right",
    )
    detail3 = make_detail_side(
        writing, font_path,
        "写信台 · 写给未来的自己",
        "Writing desk: ordinary letters or date-locked future letters",
        [
            "普通信件保存即入信匣",
            "未来信选择启封日期（最早明天）",
            "到期前信封只显示倒计时",
            "草稿自动保存，封存二次确认",
        ],
        frame_side="left",
    )
    # P3-18: the expiry climax (the ritual "letter from the past" banner on the
    # preview-due future reader) was missing from the detail feed; detail-4
    # composites the real real-reader-future-zh frame with its own bullet card.
    detail4 = make_detail_side(
        future_reader, font_path,
        "未来信到期 · 时间锁开启",
        "A future letter unlocks: the ritual banner",
        [
            "写给未来的自己，约定明天之后的启封日",
            "倒计时归零，仪式横幅展开「来自过去的信」",
            "到期前书桌上只留一枚倒计时",
            "中英双语横幅与日期",
        ],
        frame_side="left",
    )

    icon = None
    for candidate in (root / "store/icon-1024.jpg",
                      root / "app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png"):
        if candidate.exists():
            icon = Image.open(candidate)
            print(f"[..] icon: {candidate} ({icon.size[0]}x{icon.size[1]})")
            break
    square = make_square_poster(icon, font_path, args.title, args.title_en)

    outputs = [
        (poster, out_dir / "poster-2560x1440.jpg", (W, H)),
        (detail1, out_dir / "detail-1.jpg", (W, H)),
        (detail2, out_dir / "detail-2.jpg", (W, H)),
        (detail3, out_dir / "detail-3.jpg", (W, H)),
        (detail4, out_dir / "detail-4.jpg", (W, H)),
        (square, out_dir / "square-poster-1024.jpg", (SQUARE, SQUARE)),
    ]
    ok = True
    for image, path, expected_size in outputs:
        nbytes = save_jpg_limited(image, path, MAX_JPG_BYTES)
        with Image.open(path) as check:
            size_ok = check.size == expected_size
        size_ok = size_ok and nbytes <= MAX_JPG_BYTES
        ok = ok and size_ok
        print(f"[{'ok' if size_ok else 'FAIL'}] {path.relative_to(root)} "
              f"{expected_size[0]}x{expected_size[1]} JPEG {nbytes // 1024} KiB (limit 5 MiB)")
    if not ok:
        print("ERROR: poster pipeline verification failed.", file=sys.stderr)
        return 1
    print("Poster pipeline complete: all store images use real Compose JVM renders.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
