#!/usr/bin/env python3
"""Brand store-material generator for 灯下回信 / Letters Under the Lamp.

The canonical committed store-image pipeline is ``tools/make_poster.py``,
which composites the JVM-rendered real Compose screens under
``store/screens/real-*.png`` (and accepts real-headset screenshot overrides).
This script is the all-procedural alternative: it draws original, on-brand
marketing artwork with the app's own warm lamp/paper palette and the real UI
copy (no network, Pillow only), and it also writes the brand mark source
``store/source/icon-source-1024.png``:

  store/source/icon-source-1024.png   transparent 1024 mark (lamp + sealed letter)
  store/poster-2560x1440.jpg          required wide poster
  store/detail-1.jpg .. detail-3.jpg  2560x1440 feature images
  store/square-poster-1024.jpg        Space Program square poster

After writing the icon source, run the canonical R1001 pipeline:

  python3 tools/make_icon.py --source store/source/icon-source-1024.png --accent '#C05F3C'

which regenerates store/icon-1024.jpg, the launcher PNG and the three-layer
R1001 icons + SDF masks.

Requirements: Pillow (``python3 -m pip install pillow``).
"""

from __future__ import annotations

import io
import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
STORE = ROOT / "store"
FONT_SANS = ROOT / "tools/fonts/NotoSansSC-VF.ttf"
FONT_SERIF = ROOT / "app/src/main/assets/fonts/NotoSerifSC.ttf"

W, H = 2560, 1440
SQUARE = 1024
MAX_JPG = 5 * 1024 * 1024

# ---- App palette (mirrors tokens/LampTokens.kt + DeskScene.kt) -------------
WALL_TOP = (242, 235, 219)
WALL_BOT = (228, 214, 188)
DESK_TOP = (176, 138, 94)
DESK_BOT = (126, 92, 58)
PAPER = (255, 253, 248)
PAPER_BOT = (241, 232, 214)
INK = (35, 32, 26)
INK2 = (76, 70, 60)
INK3 = (107, 99, 84)
CLAY = (192, 95, 60)
CLAY_DEEP = (168, 78, 46)
ESPRESSO = (46, 41, 32)
BRONZE = (58, 49, 40)
BRONZE_LIGHT = (87, 74, 58)
SHADE_DARK = (46, 41, 32)
SHADE_LIGHT = (74, 63, 49)
WARM = (255, 214, 150)
WHITE = (255, 255, 255)
# Small footer copy on the warm gradient needs >=4.5:1 (INK3 is ~4.2:1).
FOOTER_INK = (92, 84, 70)  # #5C5446


# --------------------------------------------------------------------------- #
# Helpers
# --------------------------------------------------------------------------- #

def font(size: int, weight: int = 700, serif: bool = False) -> ImageFont.FreeTypeFont:
    path = FONT_SERIF if serif else FONT_SANS
    try:
        f = ImageFont.truetype(str(path), max(10, int(size)))
        try:
            f.set_variation_by_axes([weight])
        except Exception:
            try:
                f.set_variation_by_name("Bold" if weight >= 600 else "Regular")
            except Exception:
                pass
        return f
    except Exception:
        return ImageFont.load_default()


def text_w(draw: ImageDraw.ImageDraw, text: str, f: ImageFont.ImageFont) -> float:
    box = draw.textbbox((0, 0), text, font=f)
    return box[2] - box[0]


def vgrad(size: tuple[int, int], top: tuple[int, int, int], bottom: tuple[int, int, int]) -> Image.Image:
    w, h = size
    col = Image.new("RGB", (1, h))
    px = col.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
    return col.resize((w, h), Image.Resampling.BILINEAR)


def vgrad_rgba(size: tuple[int, int], top: tuple[int, int, int, int], bottom: tuple[int, int, int, int]) -> Image.Image:
    w, h = size
    col = Image.new("RGBA", (1, h))
    px = col.load()
    for y in range(h):
        t = y / max(1, h - 1)
        px[0, y] = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(4))
    return col.resize((w, h), Image.Resampling.BILINEAR)


def rounded(draw: ImageDraw.ImageDraw, box, r: int, fill=None, outline=None, width: int = 2) -> None:
    draw.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)


def shadow_card(canvas: Image.Image, box, r: int, blur: int = 28, alpha: int = 80, dy: int = 22) -> None:
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = box
    d.rounded_rectangle((x0, y0 + dy, x1, y1 + dy), radius=r, fill=(42, 34, 24, alpha))
    layer = layer.filter(ImageFilter.GaussianBlur(blur))
    canvas.alpha_composite(layer)


def glass_card(canvas: Image.Image, box, r: int, fill=(253, 251, 247, 242),
               outline=(255, 255, 255, 220), width: int = 4, shadow: bool = True) -> ImageDraw.ImageDraw:
    if shadow:
        shadow_card(canvas, box, r)
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)
    canvas.alpha_composite(layer)
    return ImageDraw.Draw(canvas)


def wrap_cjk(draw: ImageDraw.ImageDraw, text: str, f: ImageFont.ImageFont, max_w: int) -> list[str]:
    lines: list[str] = []
    cur = ""
    for ch in text:
        if ch == "\n":
            lines.append(cur)
            cur = ""
            continue
        cand = cur + ch
        if text_w(draw, cand, f) <= max_w or not cur:
            cur = cand
        else:
            lines.append(cur)
            cur = ch
    if cur:
        lines.append(cur)
    return lines


def draw_paragraph(draw: ImageDraw.ImageDraw, text: str, xy, f: ImageFont.ImageFont,
                   fill, max_w: int, line_gap: int = 14) -> int:
    x, y = xy
    for line in wrap_cjk(draw, text, f, max_w):
        draw.text((x, y), line, font=f, fill=fill)
        y += f.size + line_gap
    return y - line_gap


def save_jpg(img: Image.Image, path: Path, max_bytes: int = MAX_JPG) -> int:
    path.parent.mkdir(parents=True, exist_ok=True)
    q = 92
    while q >= 55:
        buf = io.BytesIO()
        img.convert("RGB").save(buf, format="JPEG", quality=q, optimize=True)
        data = buf.getvalue()
        if len(data) <= max_bytes or q == 55:
            path.write_bytes(data)
            return len(data)
        q -= 6
    raise RuntimeError("jpeg too large")


def grad_rounded_layer(w: int, h: int, radius: int, top, bottom) -> Image.Image:
    """Vertical-gradient RGBA layer clipped to a rounded rectangle (local coords)."""
    layer = vgrad_rgba((max(1, int(w)), max(1, int(h))), top + (255,), bottom + (255,))
    mask = Image.new("L", (int(w), int(h)), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, int(w) - 1, int(h) - 1), radius=int(radius), fill=255)
    out = Image.new("RGBA", (int(w), int(h)), (0, 0, 0, 0))
    out.paste(layer, (0, 0), mask)
    return out


def grad_ellipse_layer(w: int, h: int, top, bottom) -> Image.Image:
    """Vertical-gradient RGBA layer clipped to an ellipse (local coords)."""
    layer = vgrad_rgba((max(1, int(w)), max(1, int(h))), top + (255,), bottom + (255,))
    mask = Image.new("L", (int(w), int(h)), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, int(w) - 1, int(h) - 1), fill=255)
    out = Image.new("RGBA", (int(w), int(h)), (0, 0, 0, 0))
    out.paste(layer, (0, 0), mask)
    return out


# --------------------------------------------------------------------------- #
# Brand mark: warm desk lamp lighting a sealed envelope (1024 design space)
# --------------------------------------------------------------------------- #

def draw_brand_mark(size: int = 1024, supersample: int = 3, ambient_glow: bool = True) -> Image.Image:
    """Transparent RGBA mark; artwork is authored on the 1024 design grid.

    The supersampled canvas always covers the full 1024 grid; the result is
    downscaled to the requested ``size`` so callers can reuse the mark at 600px
    (square poster) or 1024 (icon source / mini desk).

    ``ambient_glow=False`` omits the broad warm halo and light-cone wash so the
    alpha>=128 bounding box is the solid lamp+envelope silhouette; this is the
    clean front mark expected by ``tools/make_icon.py``'s card auto-fit (the
    template commit 3c212da ships the same kind of clean source).
    """
    ss = supersample
    s = 1024 * ss
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    def X(v: float) -> float:
        return v * ss

    def W(v: float) -> float:
        return max(1.0, v * ss)

    if ambient_glow:
        # Soft warm halo around the shade.
        halo = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        hd = ImageDraw.Draw(halo)
        hc = (X(492), X(300))
        hr = X(300)
        hd.ellipse((hc[0] - hr, hc[1] - hr, hc[0] + hr, hc[1] + hr), fill=(255, 196, 120, 60))
        halo = halo.filter(ImageFilter.GaussianBlur(X(60)))
        img.alpha_composite(halo)

        # Light cone from shade to envelope.
        cone = Image.new("RGBA", (s, s), (0, 0, 0, 0))
        cd = ImageDraw.Draw(cone)
        cd.polygon([
            (X(402), X(322)), (X(582), X(322)),
            (X(706), X(540)), (X(298), X(540)),
        ], fill=(255, 205, 130, 34))
        cone = cone.filter(ImageFilter.GaussianBlur(X(10)))
        img.alpha_composite(cone)

    # ---- Envelope (the letter) ----
    env_x0, env_y0, env_x1, env_y1 = X(236), X(500), X(788), X(792)
    env_w, env_h = env_x1 - env_x0, env_y1 - env_y0
    shadow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle((env_x0, env_y0 + X(26), env_x1, env_y1 + X(26)),
                         radius=X(28), fill=(42, 34, 24, 90))
    shadow = shadow.filter(ImageFilter.GaussianBlur(X(26)))
    img.alpha_composite(shadow)

    env_layer = grad_rounded_layer(env_w, env_h, X(28), PAPER, PAPER_BOT)
    img.alpha_composite(env_layer, (int(env_x0), int(env_y0)))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((env_x0, env_y0, env_x1, env_y1), radius=X(28),
                        outline=(94, 82, 64, 110), width=W(3))

    # Closed flap.
    flap = [(X(236), X(528)), (X(512), X(688)), (X(788), X(528))]
    flap_layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    fd = ImageDraw.Draw(flap_layer)
    fd.polygon(flap, fill=(239, 228, 206, 255))
    flap_grad = vgrad_rgba((s, s), (247, 238, 220, 255), (222, 207, 178, 255))
    flap_mask = Image.new("L", (s, s), 0)
    ImageDraw.Draw(flap_mask).polygon(flap, fill=255)
    flap_layer.paste(flap_grad, (0, 0), flap_mask)
    img.alpha_composite(flap_layer)
    d = ImageDraw.Draw(img)
    d.line(flap + [flap[0]], fill=(94, 82, 64, 120), width=W(3), joint="curve")

    # Wax seal with the brand character 灯.
    seal_c = (X(512), X(660))
    seal_r = X(52)
    seal_glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ImageDraw.Draw(seal_glow).ellipse(
        (seal_c[0] - seal_r * 1.25, seal_c[1] - seal_r * 1.25,
         seal_c[0] + seal_r * 1.25, seal_c[1] + seal_r * 1.25),
        fill=CLAY + (70,))
    seal_glow = seal_glow.filter(ImageFilter.GaussianBlur(X(14)))
    img.alpha_composite(seal_glow)
    seal_layer = grad_ellipse_layer(seal_r * 2, seal_r * 2, CLAY, CLAY_DEEP)
    img.alpha_composite(seal_layer, (int(seal_c[0] - seal_r), int(seal_c[1] - seal_r)))
    d = ImageDraw.Draw(img)
    d.ellipse((seal_c[0] - seal_r, seal_c[1] - seal_r, seal_c[0] + seal_r, seal_c[1] + seal_r),
              outline=(255, 240, 226, 150), width=W(3))
    seal_font = font(int(58 * ss), 700, serif=True)
    tb = d.textbbox((0, 0), "灯", font=seal_font)
    tw, th = tb[2] - tb[0], tb[3] - tb[1]
    d.text((seal_c[0] - tw / 2 - tb[0], seal_c[1] - th / 2 - tb[1] - X(4)),
           "灯", font=seal_font, fill=(255, 248, 242, 255))

    # ---- Lamp (bronze silhouette, matching DeskScene) ----
    # Base ellipse.
    base_c = (X(600), X(498))
    base_rx, base_ry = X(98), X(24)
    base_layer = grad_ellipse_layer(base_rx * 2, base_ry * 2, BRONZE_LIGHT, BRONZE)
    img.alpha_composite(base_layer, (int(base_c[0] - base_rx), int(base_c[1] - base_ry)))
    d = ImageDraw.Draw(img)

    def line(p0, p1, width, color):
        d.line([(X(p0[0]), X(p0[1])), (X(p1[0]), X(p1[1]))],
               fill=color + (255,), width=W(width), joint="curve")

    line((600, 486), (628, 380), 26, BRONZE)
    d.ellipse((X(628) - X(16), X(380) - X(16), X(628) + X(16), X(380) + X(16)), fill=BRONZE + (255,))
    line((628, 380), (520, 312), 22, BRONZE_LIGHT)
    d.ellipse((X(520) - X(14), X(312) - X(14), X(520) + X(14), X(312) + X(14)), fill=BRONZE + (255,))

    # Shade trapezoid.
    shade = [(414, 218), (570, 218), (610, 318), (374, 318)]
    shade_layer = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sd2 = ImageDraw.Draw(shade_layer)
    sd2.polygon([(X(x), X(y)) for x, y in shade], fill=SHADE_DARK + (255,))
    shade_grad = vgrad_rgba((s, s), SHADE_LIGHT + (255,), SHADE_DARK + (255,))
    smask2 = Image.new("L", (s, s), 0)
    ImageDraw.Draw(smask2).polygon([(X(x), X(y)) for x, y in shade], fill=255)
    shade_layer.paste(shade_grad, (0, 0), smask2)
    img.alpha_composite(shade_layer)
    d = ImageDraw.Draw(img)
    d.line([(X(x), X(y)) for x, y in shade] + [(X(shade[0][0]), X(shade[0][1]))],
           fill=(255, 240, 219, 110), width=W(3))

    # Glowing bulb underside.
    bulb_glow = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    ImageDraw.Draw(bulb_glow).ellipse(
        (X(380), X(292), X(604), X(344)), fill=WARM + (120,))
    bulb_glow = bulb_glow.filter(ImageFilter.GaussianBlur(X(18)))
    img.alpha_composite(bulb_glow)
    d = ImageDraw.Draw(img)
    d.ellipse((X(398), X(300), X(586), X(336)), fill=(255, 226, 178, 240))

    return img.resize((size, size), Image.Resampling.LANCZOS)


# --------------------------------------------------------------------------- #
# Mini desk UI mock (used inside the wide poster frame and detail-1)
# --------------------------------------------------------------------------- #

def draw_mini_desk(canvas: Image.Image, box: tuple[int, int, int, int], rounded: bool = True) -> None:
    """Draws a stylized main-desk UI mock clipped to ``box`` on ``canvas``."""
    x0, y0, x1, y1 = box
    w, h = x1 - x0, y1 - y0
    radius = int(min(w, h) * 0.045) if rounded else 0

    scene = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    sd = ImageDraw.Draw(scene)
    scale = h / 1440.0  # design grid is 2560x1440

    def L(x: float, y: float) -> tuple[float, float]:
        """Map 2560x1440 design coordinates into the local frame."""
        return (x * w / 2560.0, y * h / 1440.0)

    # Wall + desk.
    wall = vgrad((w, h), WALL_TOP, WALL_BOT).convert("RGBA")
    scene.paste(wall, (0, 0))
    desk_y = int(h * 0.66)
    desk = vgrad((w, h - desk_y), DESK_TOP, DESK_BOT).convert("RGBA")
    scene.paste(desk, (0, desk_y))
    sd.line([(0, desk_y), (w, desk_y)], fill=(255, 240, 219, 170), width=max(2, int(3 * scale)))

    # Window upper-left (local coords).
    wx0, wy0 = L(250, 120)
    wx1, wy1 = L(980, 620)
    sd.rounded_rectangle((wx0 - 14 * scale, wy0 - 14 * scale, wx1 + 14 * scale, wy1 + 14 * scale),
                         radius=int(26 * scale), fill=(227, 211, 180, 255))
    sky = vgrad((int(wx1 - wx0), int(wy1 - wy0)), (220, 235, 216), (242, 215, 213)).convert("RGBA")
    scene.paste(sky, (int(wx0), int(wy0)))
    sd.rounded_rectangle((wx0, wy0, wx1, wy1), radius=int(18 * scale), outline=(255, 255, 255, 120), width=2)
    for cx, cy, rr, col in [
        (0.30, 0.82, 0.22, (157, 191, 154, 150)),
        (0.55, 0.95, 0.30, (157, 191, 154, 120)),
        (0.85, 0.80, 0.18, (157, 191, 154, 90)),
    ]:
        ccx = wx0 + (wx1 - wx0) * cx
        ccy = wy0 + (wy1 - wy0) * cy
        sd.ellipse((ccx - (wx1 - wx0) * rr, ccy - (wy1 - wy0) * rr,
                    ccx + (wx1 - wx0) * rr, ccy + (wy1 - wy0) * rr), fill=col)
    sd.line([((wx0 + wx1) / 2, wy0), ((wx0 + wx1) / 2, wy1)], fill=(94, 82, 64, 140), width=max(2, int(5 * scale)))
    sd.line([(wx0, (wy0 + wy1) / 2), (wx1, (wy0 + wy1) / 2)], fill=(94, 82, 64, 140), width=max(2, int(5 * scale)))

    # Brand lamp mark at the app's new anchor area; UI cards composite on top.
    mark = draw_brand_mark(1024, supersample=2)
    mark_size = int(h * 0.62)
    mark = mark.resize((mark_size, mark_size), Image.Resampling.LANCZOS)
    scene.alpha_composite(mark, (int(w * 0.50) - mark_size // 2, int(h * 0.16)))

    # ---- Foreground UI: shelf title + envelope cards (left) ----
    ui = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ud = ImageDraw.Draw(ui)
    f_title = font(int(34 * scale), 700)
    f_meta = font(int(24 * scale), 500)
    f_btn = font(int(26 * scale), 700)
    pad = int(40 * scale)
    ud.text((pad, int(36 * scale)), "信匣 · 注视信封一秒启封", font=f_title, fill=INK + (255,))

    card_w = int(300 * scale)
    card_h = int(330 * scale)
    card_y = int(110 * scale)
    card_titles = ["赤子孤独", "老之将至", "与妻书"]
    card_metas = ["傅雷 · 致 傅聪", "朱生豪 · 致 宋清如", "林觉民 · 致 意映"]
    for i, (ct, cm) in enumerate(zip(card_titles, card_metas)):
        cx = pad + i * (card_w + int(24 * scale))
        cy = card_y
        shadow_card(ui, (cx, cy, cx + card_w, cy + card_h), int(26 * scale),
                    blur=int(18 * scale), alpha=70, dy=int(14 * scale))
        ud.rounded_rectangle((cx, cy, cx + card_w, cy + card_h), radius=int(26 * scale),
                             fill=(255, 253, 248, 232), outline=(255, 255, 255, 200), width=3)
        ax0, ay0 = cx + int(24 * scale), cy + int(24 * scale)
        ax1, ay1 = cx + card_w - int(24 * scale), cy + int(150 * scale)
        ud.rounded_rectangle((ax0, ay0 + 20 * scale, ax1, ay1 + 20 * scale), radius=int(14 * scale),
                             fill=PAPER_BOT + (255,), outline=(94, 82, 64, 90), width=2)
        ud.polygon([(ax0, ay0 + 24 * scale), ((ax0 + ax1) / 2, ay1 + 60 * scale), (ax1, ay0 + 24 * scale)],
                   fill=(232, 219, 196, 255), outline=(94, 82, 64, 100))
        seal_c = ((ax0 + ax1) / 2, ay1 + 30 * scale)
        ud.ellipse((seal_c[0] - 18 * scale, seal_c[1] - 18 * scale, seal_c[0] + 18 * scale, seal_c[1] + 18 * scale),
                   fill=CLAY + (255,))
        ud.text((cx + 24 * scale, cy + int(180 * scale)), ct, font=font(int(30 * scale), 700), fill=INK + (255,))
        ud.text((cx + 24 * scale, cy + int(222 * scale)), cm, font=f_meta, fill=INK3 + (255,))
        btn_box = (cx + 24 * scale, cy + card_h - int(72 * scale),
                   cx + card_w - int(24 * scale), cy + card_h - int(16 * scale))
        ud.rounded_rectangle(btn_box, radius=int(16 * scale), fill=ESPRESSO + (255,))
        bw = text_w(ud, "启封", f_btn)
        ud.text((btn_box[0] + (btn_box[2] - btn_box[0] - bw) / 2, btn_box[1] + int(10 * scale)),
                "启封", font=f_btn, fill=(251, 247, 239, 255))

    # ---- Right rail: lamp card + stats card ----
    rail_w = int(308 * scale)
    rx1 = w - pad
    rx0 = rx1 - rail_w
    ry = int(36 * scale)
    rail_h1 = int(300 * scale)
    shadow_card(ui, (rx0, ry, rx1, ry + rail_h1), int(24 * scale), blur=int(20 * scale), alpha=70)
    ud.rounded_rectangle((rx0, ry, rx1, ry + rail_h1), radius=int(24 * scale),
                         fill=(255, 253, 248, 214), outline=(255, 255, 255, 190), width=3)
    ud.text((rx0 + 24 * scale, ry + 22 * scale), "台灯与季节", font=font(int(30 * scale), 700), fill=INK + (255,))
    for j, (label, val, frac) in enumerate([("台灯亮度", "80%", 0.8), ("色温", "2700K", 0.29)]):
        ly = ry + int(96 * scale) + j * int(96 * scale)
        ud.text((rx0 + 24 * scale, ly), label, font=f_meta, fill=INK2 + (255,))
        vw = text_w(ud, val, f_meta)
        ud.text((rx1 - 24 * scale - vw, ly), val, font=font(int(24 * scale), 700), fill=CLAY_DEEP + (255,))
        track = (rx0 + 24 * scale, ly + int(44 * scale), rx1 - 24 * scale, ly + int(56 * scale))
        ud.rounded_rectangle(track, radius=int(6 * scale), fill=(94, 82, 64, 40))
        fw = (track[2] - track[0]) * frac
        ud.rounded_rectangle((track[0], track[1], track[0] + fw, track[3]), radius=int(6 * scale), fill=CLAY + (255,))
    ry2 = ry + rail_h1 + int(20 * scale)
    rail_h2 = int(120 * scale)
    shadow_card(ui, (rx0, ry2, rx1, ry2 + rail_h2), int(24 * scale), blur=int(18 * scale), alpha=60)
    ud.rounded_rectangle((rx0, ry2, rx1, ry2 + rail_h2), radius=int(24 * scale),
                         fill=(255, 253, 248, 214), outline=(255, 255, 255, 190), width=3)
    for k, (num, lab) in enumerate([("3", "信件"), ("1", "封存中"), ("2", "已读")]):
        bx = rx0 + rail_w * (k + 0.5) / 3
        nf = font(int(44 * scale), 700)
        ud.text((bx - text_w(ud, num, nf) / 2, ry2 + int(20 * scale)), num, font=nf, fill=CLAY_DEEP + (255,))
        lw = text_w(ud, lab, f_meta)
        ud.text((bx - lw / 2, ry2 + int(78 * scale)), lab, font=f_meta, fill=INK3 + (255,))

    # ---- Bottom capsule ----
    cap_texts = ["写信", "设置", "English", "冬", "音效"]
    cf = font(int(28 * scale), 700)
    cap_w = sum(text_w(ud, t, cf) + int(64 * scale) for t in cap_texts) + int(24 * scale) * (len(cap_texts) - 1)
    cap_h = int(84 * scale)
    cap_box = ((w - cap_w) / 2, h - cap_h - int(36 * scale), (w + cap_w) / 2, h - int(36 * scale))
    shadow_card(ui, cap_box, cap_h / 2, blur=int(20 * scale), alpha=80, dy=int(14 * scale))
    ud.rounded_rectangle(cap_box, radius=cap_h / 2, fill=(253, 251, 247, 235),
                         outline=(255, 255, 255, 220), width=3)
    cx = cap_box[0] + int(24 * scale)
    cy = cap_box[1] + (cap_h - cf.size) / 2 - int(4 * scale)
    for i, t in enumerate(cap_texts):
        tw = text_w(ud, t, cf)
        if i == 0:
            pw = tw + int(56 * scale)
            ud.rounded_rectangle((cx - int(16 * scale), cap_box[1] + int(10 * scale),
                                  cx + pw + int(16 * scale), cap_box[3] - int(10 * scale)),
                                 radius=int(20 * scale), fill=ESPRESSO + (255,))
            ud.text((cx + int(28 * scale), cy), t, font=cf, fill=(251, 247, 239, 255))
            cx += pw + int(24 * scale)
        else:
            ud.text((cx, cy), t, font=cf, fill=INK + (255,))
            cx += tw + int(64 * scale)

    scene.alpha_composite(ui)

    # Clip the local scene to the frame (rounded or full rect) and composite.
    clip = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    clip.paste(scene, (x0, y0))
    frame_mask = Image.new("L", canvas.size, 0)
    mask_draw = ImageDraw.Draw(frame_mask)
    if rounded:
        mask_draw.rounded_rectangle(box, radius=radius, fill=255)
    else:
        mask_draw.rectangle(box, fill=255)
    clip.putalpha(frame_mask)
    canvas.alpha_composite(clip)


# --------------------------------------------------------------------------- #
# Poster compositions
# --------------------------------------------------------------------------- #

def make_wide_poster() -> Image.Image:
    canvas = vgrad((W, H), (250, 245, 234), (231, 216, 190)).convert("RGBA")
    d = ImageDraw.Draw(canvas)

    # Soft warm glows.
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((1150, -200, 2600, 1100), fill=CLAY + (46,))
    gd.ellipse((-300, 700, 900, 1700), fill=(255, 196, 120, 40))
    glow = glow.filter(ImageFilter.GaussianBlur(140))
    canvas.alpha_composite(glow)
    d = ImageDraw.Draw(canvas)

    lx = 150
    f_badge = font(32, 600)
    badge = "PICO SPATIAL COMPOSE · 空间写信"
    bw = text_w(d, badge, f_badge) + 64
    # Deep clay pill: WHITE on CLAY is only 4.25:1; CLAY_DEEP gives 5.53:1.
    rounded(d, (lx, 120, lx + bw, 196), 38, fill=CLAY_DEEP + (255,))
    d.text((lx + 32, 132), badge, font=f_badge, fill=WHITE + (255,))

    d.text((lx - 8, 250), "灯下回信", font=font(176, 700), fill=INK + (255,))
    d.text((lx + 4, 470), "Letters Under the Lamp", font=font(88, 700), fill=CLAY_DEEP + (255,))
    draw_paragraph(
        d,
        "暖色台灯下的安静空间写信应用：注视信封约一秒启封，信纸在独立窗口以衬线排版展开；"
        "写给未来的自己，约定启封日期，到期前只显示倒计时。",
        (lx, 640), font(40, 400), INK2 + (255,), max_w=1020, line_gap=16,
    )

    chips = ["注视 1 秒启封", "未来信日期封存", "春夏秋冬主题", "2200–4000K 色温",
             "字号 18–34sp", "行距 1.5–2.2", "TXT / PNG 导出", "离线 · 无账号", "中文 / English"]
    f_chip = font(30, 600)
    cx, cy = lx, 900
    for chip in chips:
        cw = int(text_w(d, chip, f_chip)) + 56
        ch = 72
        if cx + cw > 1230:
            cx = lx
            cy += 92
        rounded(d, (cx, cy, cx + cw, cy + ch), 36, fill=(255, 255, 255, 235),
                outline=(214, 196, 168, 255), width=2)
        d.ellipse((cx + 24, cy + 26, cx + 40, cy + 42), fill=CLAY + (255,))
        d.text((cx + 52, cy + 16), chip, font=f_chip, fill=INK + (255,))
        cx += cw + 24

    d.text((lx, 1310), "github.com/Boulea7/lamp-letters-xr   ·   MIT License   ·   PICO Space Pro / Vibe Lab",
           font=font(28, 400), fill=FOOTER_INK + (255,))

    # Right framed mini desk.
    frame = (1290, 210, 2430, 1230)
    shadow_card(canvas, frame, 48, blur=40, alpha=90, dy=30)
    draw_mini_desk(canvas, frame)
    cap_f = font(34, 700)
    cap = "三窗口协同 · 共享同一状态"
    cw = text_w(d, cap, cap_f) + 64
    rounded(d, (1290, 1252, 1290 + cw, 1322), 35, fill=INK + (235,))
    d.text((1322, 1266), cap, font=cap_f, fill=WHITE + (255,))

    return canvas


def make_detail_1() -> Image.Image:
    canvas = vgrad((W, H), WALL_TOP, WALL_BOT).convert("RGBA")
    # Leave the top 220px band for the caption so it never overlaps the shelf.
    draw_mini_desk(canvas, (0, 220, W, H), rounded=False)
    d = ImageDraw.Draw(canvas)
    # Caption panel top-left.
    title = "书桌主窗 · 暖色台灯与信匣"
    en = "The desk: lamp, envelope shelf and control rail"
    ft, fe = font(64, 700), font(34, 600)
    tw_, th_ = text_w(d, title, ft), ft.size
    pw = max(tw_, text_w(d, en, fe)) + 80
    rounded(d, (80, 56, 80 + pw, 56 + th_ + 78), 32, fill=(255, 253, 248, 235),
            outline=(255, 255, 255, 220), width=3)
    d.text((120, 80), title, font=ft, fill=INK + (255,))
    d.text((122, 80 + th_ + 10), en, font=fe, fill=CLAY_DEEP + (255,))
    return canvas


def make_detail_2() -> Image.Image:
    canvas = vgrad((W, H), (247, 241, 229), (226, 212, 186)).convert("RGBA")
    d = ImageDraw.Draw(canvas)
    d.text((110, 70), "信纸阅读窗 · 高级排版", font=font(72, 700), fill=INK + (255,))
    d.text((114, 186), "Serif Noto Serif SC · size/leading adjustable · TXT & PNG export",
           font=font(34, 600), fill=CLAY_DEEP + (255,))

    box = (880, 260, 1680, 1360)  # ~800x1100 reader card
    shadow_card(canvas, box, 44, blur=44, alpha=100, dy=30)
    glass_card(canvas, box, 44, fill=(253, 251, 247, 248), width=4)
    d = ImageDraw.Draw(canvas)
    x0, y0, x1, y1 = box
    pad = 56
    # Top bar.
    rounded(d, (x0 + pad, y0 + 40, x0 + pad + 190, y0 + 104), 32, fill=(255, 255, 255, 200),
            outline=(214, 196, 168, 255), width=2)
    d.text((x0 + pad + 34, y0 + 52), "关闭", font=font(30, 700), fill=INK + (255,))
    meta = "字号 22 · 行距 1.8"
    mw = text_w(d, meta, font(26, 500))
    d.text((x1 - pad - mw, y0 + 52), meta, font=font(26, 500), fill=INK3 + (255,))

    y = y0 + 140
    d.text((x0 + pad, y), "赤子孤独", font=font(64, 700, serif=True), fill=INK + (255,))
    y += 96
    for line in ["作者：傅雷", "收件人：傅聪", "时间：1954"]:
        d.text((x0 + pad, y), line, font=font(28, 600), fill=INK2 + (255,))
        y += 44
    y += 16
    # Source card.
    src_box = (x0 + pad, y, x1 - pad, y + 150)
    rounded(d, src_box, 22, fill=(241, 232, 214, 200), outline=(94, 82, 64, 60), width=2)
    d.text((x0 + pad + 28, y + 22), "出处与公有领域说明", font=font(28, 700), fill=INK + (255,))
    draw_paragraph(d, "傅雷 1966 年逝世，保护期于 2016-12-31 届满，2017 年起进入公有领域。",
                   (x0 + pad + 28, y + 64), font(24, 400), INK2 + (255,),
                   max_w=(x1 - x0) - pad * 2 - 56, line_gap=8)
    y += 180
    # Body excerpt (real seed text).
    body = ("亲爱的孩子：你走后第二天，就想写信，怕你嫌烦，也就罢了。可是没一天不想着你，"
            "每天清早六七点就醒，翻来覆去地睡不着。赤子孤独了，会创造一个世界，创造许多心灵的朋友。")
    y = draw_paragraph(d, body, (x0 + pad, y), font(34, 400, serif=True), INK + (255,),
                       max_w=(x1 - x0) - pad * 2, line_gap=26)
    # Toolbar rows pinned near card bottom.
    row1_y = y1 - 190
    labels1 = ["A−", "A+", "行距−", "行距+"]
    bw = (x1 - x0 - pad * 2 - 24 * 3) / 4
    for i, t in enumerate(labels1):
        bx = x0 + pad + i * (bw + 24)
        rounded(d, (bx, row1_y, bx + bw, row1_y + 76), 18, fill=(255, 255, 255, 210),
                outline=(214, 196, 168, 255), width=2)
        tw = text_w(d, t, font(30, 700))
        d.text((bx + (bw - tw) / 2, row1_y + 18), t, font=font(30, 700), fill=INK + (255,))
    row2_y = y1 - 100
    labels2 = ["导出文本", "导出图片", "关闭"]
    weights = [1, 1, 1]
    gap = 24
    total_w = x1 - x0 - pad * 2 - gap * 2
    bw2 = total_w / 3
    for i, t in enumerate(labels2):
        bx = x0 + pad + i * (bw2 + gap)
        primary = i == 2
        rounded(d, (bx, row2_y, bx + bw2, row2_y + 76), 18,
                fill=ESPRESSO + (255,) if primary else (255, 255, 255, 210),
                outline=None if primary else (214, 196, 168, 255), width=2)
        tw = text_w(d, t, font(30, 700))
        d.text((bx + (bw2 - tw) / 2, row2_y + 18), t, font=font(30, 700),
               fill=(251, 247, 239, 255) if primary else INK + (255,))
    return canvas


def make_detail_3() -> Image.Image:
    canvas = vgrad((W, H), (247, 241, 229), (226, 212, 186)).convert("RGBA")
    d = ImageDraw.Draw(canvas)
    d.text((110, 52), "写信台 · 写给未来的自己", font=font(64, 700), fill=INK + (255,))
    d.text((114, 132), "Ordinary letters archive instantly; future letters stay sealed until the chosen date",
           font=font(32, 600), fill=CLAY_DEEP + (255,))

    box = (180, 210, 2380, 1330)
    shadow_card(canvas, box, 40, blur=40, alpha=100, dy=28)
    glass_card(canvas, box, 40, fill=(253, 251, 247, 248), width=4)
    d = ImageDraw.Draw(canvas)
    x0, y0, x1, y1 = box
    pad = 56
    d.text((x0 + pad, y0 + 40), "写信台", font=font(52, 700), fill=INK + (255,))
    rounded(d, (x1 - pad - 220, y0 + 44, x1 - pad, y0 + 112), 20,
            fill=(255, 255, 255, 200), outline=(214, 196, 168, 255), width=2)
    d.text((x1 - pad - 180, y0 + 58), "关闭写信台", font=font(28, 700), fill=INK + (255,))

    # Segment switch.
    seg_y = y0 + 140
    seg_w = (x1 - x0 - pad * 2 - 24) / 2
    rounded(d, (x0 + pad, seg_y, x0 + pad + seg_w, seg_y + 84), 20, fill=(255, 255, 255, 200),
            outline=(214, 196, 168, 255), width=2)
    d.text((x0 + pad + 40, seg_y + 22), "普通信件", font=font(32, 700), fill=INK + (255,))
    sx = x0 + pad + seg_w + 24
    rounded(d, (sx, seg_y, sx + seg_w, seg_y + 84), 20, fill=CLAY + (255,))
    d.text((sx + 40, seg_y + 22), "写给未来的自己", font=font(32, 700), fill=WHITE + (255,))

    def field(label: str, value: str, fy: int, h: int = 96, multiline: bool = False):
        d.text((x0 + pad, fy), label, font=font(28, 700), fill=INK + (255,))
        fy += 44
        rounded(d, (x0 + pad, fy, x1 - pad, fy + h), 18, fill=(255, 255, 255, 190),
                outline=(214, 196, 168, 200), width=2)
        if value:
            if multiline:
                draw_paragraph(d, value, (x0 + pad + 28, fy + 20), font(30, 400), INK2 + (255,),
                               max_w=(x1 - x0) - pad * 2 - 56, line_gap=12)
            else:
                d.text((x0 + pad + 28, fy + 22), value, font=font(30, 400), fill=INK2 + (255,))
        return fy + h

    fy = seg_y + 120
    fy = field("标题", "给十年后的我", fy) + 28
    fy = field("收件人", "未来的自己", fy) + 28
    fy = field("正文", "见字如面。愿你仍在灯下写信，仍相信缓慢而安静的力量。", fy, h=220, multiline=True) + 28

    # Date row.
    d.text((x0 + pad, fy), "启封日期", font=font(28, 700), fill=INK + (255,))
    fy += 44
    date_btns = ["前一天", "2026-12-05", "后一天", "一年后"]
    bx = x0 + pad
    for i, t in enumerate(date_btns):
        f = font(30, 700)
        tw = text_w(d, t, f)
        bw = tw + 64 if i != 1 else tw + 80
        bh = 76
        primary_date = i == 1
        rounded(d, (bx, fy, bx + bw, fy + bh), 18,
                fill=CLAY_DEEP + (255,) if primary_date else (255, 255, 255, 210),
                outline=None if primary_date else (214, 196, 168, 255), width=2)
        d.text((bx + (bw - tw) / 2, fy + 18), t, font=f,
               fill=WHITE + (255,) if primary_date else INK + (255,))
        bx += bw + 24

    # Submit row.
    sy = y1 - 104
    rounded(d, (x0 + pad, sy, x0 + pad + 520, sy + 84), 20, fill=ESPRESSO + (255,))
    d.text((x0 + pad + 64, sy + 22), "封入信封", font=font(34, 700), fill=(251, 247, 239, 255))
    rounded(d, (x0 + pad + 544, sy, x1 - pad, sy + 84), 20, fill=(255, 255, 255, 210),
            outline=(214, 196, 168, 255), width=2)
    d.text((x0 + pad + 608, sy + 22), "关闭写信台", font=font(34, 700), fill=INK + (255,))

    # Seal confirm dialog overlay: dim only the writing card (the top caption
    # stays crisp and outside the modal).
    scrim = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd3 = ImageDraw.Draw(scrim)
    sd3.rounded_rectangle(box, radius=40, fill=(58, 50, 38, 120))
    canvas.alpha_composite(scrim)
    d = ImageDraw.Draw(canvas)
    dlg = (620, 470, 1940, 980)
    shadow_card(canvas, dlg, 40, blur=50, alpha=120, dy=34)
    glass_card(canvas, dlg, 40, fill=(253, 251, 247, 250), width=4)
    d = ImageDraw.Draw(canvas)
    dx0, dy0, dx1, dy1 = dlg
    d.text((dx0 + 64, dy0 + 56), "确认封存这封未来信？", font=font(52, 700), fill=INK + (255,))
    draw_paragraph(d, "《给十年后的我》将于 2026-12-05 启封。到期前它将保持封存，书桌上只显示倒计时，任何路径都无法提前阅读正文。",
                   (dx0 + 64, dy0 + 150), font(32, 400), INK2 + (255,),
                   max_w=(dx1 - dx0) - 128, line_gap=16)
    by = dy1 - 130
    rounded(d, (dx0 + 64, by, dx0 + 420, by + 84), 20, fill=(255, 255, 255, 220),
            outline=(214, 196, 168, 255), width=2)
    d.text((dx0 + 150, by + 22), "取消", font=font(34, 700), fill=INK + (255,))
    rounded(d, (dx1 - 484, by, dx1 - 64, by + 84), 20, fill=CLAY + (255,))
    d.text((dx1 - 400, by + 22), "确认封存", font=font(34, 700), fill=WHITE + (255,))
    return canvas


def make_square() -> Image.Image:
    canvas = vgrad((SQUARE, SQUARE), (250, 244, 232), (230, 212, 184)).convert("RGBA")
    glow = Image.new("RGBA", (SQUARE, SQUARE), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse((-160, -160, 1184, 1184), fill=CLAY + (34,))
    glow = glow.filter(ImageFilter.GaussianBlur(90))
    canvas.alpha_composite(glow)
    mark = draw_brand_mark(600, supersample=3)
    canvas.alpha_composite(mark, ((SQUARE - 600) // 2, 56))
    d = ImageDraw.Draw(canvas)
    title = "灯下回信"
    ft = font(108, 700)
    tw = text_w(d, title, ft)
    d.text(((SQUARE - tw) / 2, 668), title, font=ft, fill=INK + (255,))
    en = "Letters Under the Lamp"
    fe = font(46, 700)
    ew = text_w(d, en, fe)
    d.text(((SQUARE - ew) / 2, 800), en, font=fe, fill=CLAY_DEEP + (255,))
    tag = "PICO SPACE PRO · VIBE LAB"
    ftag = font(26, 600)
    tgw = text_w(d, tag, ftag)
    d.text(((SQUARE - tgw) / 2, 872), tag, font=ftag, fill=INK3 + (255,))
    return canvas


def main() -> int:
    STORE.mkdir(parents=True, exist_ok=True)
    source = draw_brand_mark(1024, supersample=4)
    source_path = STORE / "source/icon-source-1024.png"
    source_path.parent.mkdir(parents=True, exist_ok=True)
    source.save(source_path, format="PNG", optimize=True)
    print(f"[ok] {source_path.relative_to(ROOT)} ({source_path.stat().st_size // 1024} KiB)")

    outputs = [
        (make_wide_poster(), STORE / "poster-2560x1440.jpg"),
        (make_detail_1(), STORE / "detail-1.jpg"),
        (make_detail_2(), STORE / "detail-2.jpg"),
        (make_detail_3(), STORE / "detail-3.jpg"),
        (make_square(), STORE / "square-poster-1024.jpg"),
    ]
    for img, path in outputs:
        if img.size != (path.name.startswith("square") and SQUARE or W,
                        path.name.startswith("square") and SQUARE or H):
            print(f"[warn] unexpected size {img.size} for {path.name}")
        n = save_jpg(img, path)
        print(f"[ok] {path.relative_to(ROOT)} {img.size[0]}x{img.size[1]} JPEG {n // 1024} KiB")
    print("Brand assets complete. Now run: python3 tools/make_icon.py "
          "--source store/source/icon-source-1024.png --accent '#C05F3C'")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
