#!/usr/bin/env python3
"""Draws NOLX's bundled wallpapers (WebP, Pixel 9 Pro resolution) and their thumbnails.

Run from anywhere:  python3 nolx/tools/make_wallpapers.py
Writes app/src/main/assets/wallpapers/<id>.webp and app/src/main/assets/wallpapers/thumbs/<id>.webp.
Needs Pillow and numpy. Every wallpaper is drawn from code, so there are no third-party images.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1280, 2856
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "wallpapers")
rng = np.random.default_rng(7)

yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
U = xx / W  # 0..1 across
V = yy / H  # 0..1 down


def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def vgrad(*stops):
    """Vertical gradient. stops: (pos, '#rrggbb')."""
    img = np.zeros((H, W, 3), np.float32)
    pos = [p for p, _ in stops]
    cols = [hexc(c) for _, c in stops]
    for ch in range(3):
        img[..., ch] = np.interp(V, pos, [c[ch] for c in cols])
    return img


def glow(img, cx, cy, r, color, strength=1.0, aspect=1.0):
    """Adds a soft round light (gaussian falloff). cx, cy in 0..1, r in fraction of width."""
    d2 = ((xx - cx * W) / (r * W)) ** 2 + ((yy - cy * H) / (r * W * aspect)) ** 2
    img += np.exp(-d2)[..., None] * hexc(color) * strength
    return img


def blob_layer(img, blobs, blur=120, scale=4):
    """Big soft colour blobs painted at low resolution then blurred (fast, smooth)."""
    w, h = W // scale, H // scale
    layer = Image.new("RGB", (w, h), (0, 0, 0))
    mask = Image.new("L", (w, h), 0)
    for (cx, cy, rx, ry, color) in blobs:
        d = ImageDraw.Draw(layer)
        dm = ImageDraw.Draw(mask)
        box = [(cx - rx) * w, (cy - ry) * h, (cx + rx) * w, (cy + ry) * h]
        d.ellipse(box, fill=tuple(int(v) for v in hexc(color)))
        dm.ellipse(box, fill=255)
    layer = layer.filter(ImageFilter.GaussianBlur(blur / scale))
    mask = mask.filter(ImageFilter.GaussianBlur(blur / scale))
    layer = np.asarray(layer.resize((W, H), Image.BICUBIC), np.float32)
    m = np.asarray(mask.resize((W, H), Image.BICUBIC), np.float32)[..., None] / 255.0
    return img * (1 - m) + layer * m


def vignette(img, amount=0.55, power=2.2):
    d = np.sqrt(((U - 0.5) * 1.6) ** 2 + ((V - 0.5) * 1.1) ** 2)
    img *= (1 - amount * np.clip(d, 0, 1) ** power)[..., None]
    return img


def grain(img, amount=2.0):
    img += rng.normal(0, amount, (H, W, 1)).astype(np.float32)
    return img


def overlay(img, rgba):
    """Composites a PIL RGBA layer (same size, or 2x for anti-aliasing) on top."""
    if rgba.size != (W, H):
        rgba = rgba.resize((W, H), Image.LANCZOS)
    a = np.asarray(rgba, np.float32)
    al = a[..., 3:4] / 255.0
    return img * (1 - al) + a[..., :3] * al


def add_light(img, rgba, strength=1.0):
    """Additive light from a PIL RGBA layer (used for glows)."""
    if rgba.size != (W, H):
        rgba = rgba.resize((W, H), Image.LANCZOS)
    a = np.asarray(rgba, np.float32)
    return img + a[..., :3] * (a[..., 3:4] / 255.0) * strength


def glow_lines(draw_fn, color, width, blur, ss=2):
    """Draws lines with draw_fn(draw, scale) twice: a blurred halo and a sharp core. Returns (halo, core) RGBA."""
    core = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    draw_fn(ImageDraw.Draw(core), ss, color, width * ss)
    halo = core.resize((W // 2, H // 2), Image.BILINEAR).filter(ImageFilter.GaussianBlur(blur / 2))
    return halo.resize((W, H), Image.BICUBIC), core.resize((W, H), Image.LANCZOS)


def save(img, wid):
    img = np.clip(img, 0, 255).astype(np.uint8)
    im = Image.fromarray(img, "RGB")
    os.makedirs(os.path.join(OUT, "thumbs"), exist_ok=True)
    im.save(os.path.join(OUT, wid + ".webp"), "WEBP", quality=88, method=6)
    im.resize((216, 482), Image.LANCZOS).save(os.path.join(OUT, "thumbs", wid + ".webp"), "WEBP", quality=82, method=6)
    print("wrote", wid)


# ------------------------------------------------------------------------------------------- neon

def neon_grid():
    img = vgrad((0, "#05010f"), (0.55, "#0b0326"), (0.62, "#1a0533"), (1, "#020108"))
    img = glow(img, 0.5, 0.6, 0.9, "#ff2bd6", 0.55, aspect=0.25)
    img = glow(img, 0.5, 0.6, 0.35, "#ff6be6", 0.5, aspect=0.12)
    img = glow(img, 0.15, 0.18, 0.5, "#00f0ff", 0.12)
    horizon = 0.6

    def grid(d, s, color, w):
        hy = horizon * H * s
        vx = W * s / 2
        for i in range(-14, 15):  # rays to the vanishing point
            x_bottom = vx + i * W * s * 0.22
            d.line([(vx + i * 6 * s, hy), (x_bottom, H * s)], fill=color, width=int(w))
        z = 1.0
        while z < 40:  # horizontal lines, closer together towards the horizon
            y = hy + (H * s - hy) * (1.0 / z)
            d.line([(0, y), (W * s, y)], fill=color, width=int(w))
            z *= 1.32
    halo, core = glow_lines(grid, (0, 240, 255, 255), 2, 18)
    fade = np.clip((V - horizon) / 0.25, 0, 1)[..., None]
    h = np.asarray(halo, np.float32)
    c = np.asarray(core, np.float32)
    img = img + (h[..., :3] * (h[..., 3:4] / 255.0) * 1.1 + c[..., :3] * (c[..., 3:4] / 255.0) * 0.75) * fade
    # horizon line
    img = glow(img, 0.5, horizon, 1.4, "#ff2bd6", 0.9, aspect=0.004)
    # stars
    for _ in range(140):
        x, y = rng.uniform(0, W), rng.uniform(0, horizon * H * 0.95)
        r = rng.uniform(0.6, 1.8)
        b = rng.uniform(80, 230)
        img[int(max(0, y - r)):int(y + r) + 1, int(max(0, x - r)):int(x + r) + 1] += b * 0.5
    return vignette(grain(img, 1.5), 0.4)


def neon_rings():
    img = vgrad((0, "#03020a"), (1, "#07031a"))
    img = glow(img, 0.5, 0.42, 0.55, "#2a0a5e", 0.8)

    def rings(d, s, color, w):
        cx, cy = W * s * 0.5, H * s * 0.42
        r = W * s * 0.34
        d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(0, 240, 255, 255), width=int(w * 3))
        r2 = r * 1.18
        d.arc([cx - r2, cy - r2, cx + r2, cy + r2], 200, 330, fill=(255, 43, 214, 255), width=int(w * 2))
        r3 = r * 0.82
        d.arc([cx - r3, cy - r3, cx + r3, cy + r3], 20, 140, fill=(255, 43, 214, 255), width=int(w))
        for k in range(36):
            a = math.radians(k * 10)
            r4, r5 = r * 1.3, r * (1.36 if k % 3 == 0 else 1.33)
            d.line([(cx + r4 * math.cos(a), cy + r4 * math.sin(a)), (cx + r5 * math.cos(a), cy + r5 * math.sin(a))],
                   fill=(0, 240, 255, 160), width=int(w))
    halo, core = glow_lines(rings, None, 2, 40)
    img = add_light(img, halo, 2.6)
    img = add_light(img, core, 1.3)
    img = glow(img, 0.5, 0.42, 0.22, "#00f0ff", 0.22)
    img = glow(img, 0.5, 0.42, 0.5, "#ff2bd6", 0.1)
    return vignette(grain(img, 1.5), 0.45)


# ------------------------------------------------------------------------------------------- island

def island_flow():
    img = vgrad((0, "#0b1f6b"), (0.45, "#3b2bb3"), (0.75, "#b03a8c"), (1, "#f07c4a"))
    # flowing bands: offset sine waves blended as soft light layers
    for k, (col, amp, ph, y0) in enumerate([
        ("#5ec8ff", 0.10, 0.0, 0.30), ("#a66cff", 0.12, 1.4, 0.48), ("#ff7ac6", 0.10, 2.6, 0.64), ("#ffb36b", 0.08, 4.0, 0.80),
    ]):
        center = y0 + amp * np.sin(U * math.pi * 1.6 + ph) + 0.03 * np.sin(U * math.pi * 5 + ph * 2)
        band = np.exp(-((V - center) / 0.07) ** 2)
        edge = np.exp(-((V - center + 0.05) / 0.012) ** 2) * 0.35  # bright rim
        img = img * (1 - band[..., None] * 0.55) + hexc(col) * (band * 0.55)[..., None] + 255 * edge[..., None] * 0.25
    img = glow(img, 0.8, 0.12, 0.6, "#7fd0ff", 0.25)
    return vignette(grain(img, 1.2), 0.3)


def island_dusk():
    img = vgrad((0, "#1b0f3a"), (0.5, "#5a1e5c"), (1, "#ff8a4c"))
    img = blob_layer(img, [
        (0.15, 0.30, 0.55, 0.22, "#ff5f8f"), (0.85, 0.55, 0.55, 0.25, "#7a4dff"),
        (0.4, 0.85, 0.7, 0.25, "#ffb347"), (0.7, 0.15, 0.4, 0.15, "#3c6dff"),
    ], blur=260)
    return vignette(grain(img, 1.2), 0.3)


def island_ocean():
    img = vgrad((0, "#001020"), (0.6, "#00314d"), (1, "#00121f"))
    img = blob_layer(img, [
        (0.2, 0.35, 0.6, 0.2, "#00a3c4"), (0.8, 0.6, 0.6, 0.22, "#0057b8"), (0.5, 0.9, 0.8, 0.2, "#00c49a"),
    ], blur=240)
    for k in range(5):  # glassy curved layers
        c = 0.22 + k * 0.15 + 0.06 * np.sin(U * math.pi * 1.3 + k)
        edge = np.exp(-((V - c) / 0.004) ** 2)
        shade = np.clip((V - c) / 0.18, 0, 1) * np.clip(1 - (V - c) / 0.18, 0, 1)
        img = img + 255 * edge[..., None] * 0.18 - shade[..., None] * 18
    return vignette(grain(img, 1.2), 0.35)


# ------------------------------------------------------------------------------------------- material you

def you_sage():
    img = vgrad((0, "#1e2a24"), (1, "#121915"))
    sh = Image.new("RGBA", (W * 2, H * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(sh)
    d.ellipse([W * 2 * -0.25, H * 2 * 0.08, W * 2 * 0.75, H * 2 * 0.08 + W * 2], fill=(124, 170, 140, 255))
    d.rounded_rectangle([W * 2 * 0.35, H * 2 * 0.52, W * 2 * 1.25, H * 2 * 0.52 + W * 2 * 0.95], radius=W * 2 * 0.3, fill=(196, 220, 170, 255))
    d.ellipse([W * 2 * 0.1, H * 2 * 0.8, W * 2 * 0.5, H * 2 * 0.8 + W * 2 * 0.4], fill=(70, 110, 90, 255))
    img = overlay(img, sh)
    return grain(vignette(img, 0.25), 1.0)


def you_coral():
    img = vgrad((0, "#2b1a17"), (1, "#1a100e"))
    sh = Image.new("RGBA", (W * 2, H * 2), (0, 0, 0, 0))
    d = ImageDraw.Draw(sh)
    s = W * 2
    d.ellipse([s * 0.3, H * 2 * 0.1, s * 1.3, H * 2 * 0.1 + s], fill=(242, 140, 110, 255))
    d.rounded_rectangle([s * -0.3, H * 2 * 0.45, s * 0.6, H * 2 * 0.45 + s * 0.9], radius=s * 0.45, fill=(255, 196, 150, 255))
    d.ellipse([s * 0.55, H * 2 * 0.78, s * 0.95, H * 2 * 0.78 + s * 0.4], fill=(160, 70, 60, 255))
    img = overlay(img, sh)
    return grain(vignette(img, 0.25), 1.0)


# ------------------------------------------------------------------------------------------- dot matrix

def dot_grid():
    img = np.zeros((H, W, 3), np.float32) + 4
    ss = 2
    lay = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    step = 40
    for gy in range(0, H, step):
        for gx in range(0, W, step):
            x, y = gx + step / 2, gy + step / 2
            # dots swell into a soft cluster in the top-right corner, away from the clock and app list
            t = math.exp(-(((x - W * 1.02) / (W * 0.42)) ** 2 + ((y - H * 0.08) / (H * 0.2)) ** 2))
            r = 1.6 + 7.5 * t
            a = int(45 + 210 * t)
            d.ellipse([(x - r) * ss, (y - r) * ss, (x + r) * ss, (y + r) * ss], fill=(255, 255, 255, a))
    img = overlay(img, lay)
    lay = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    cx, cy, r = W * 0.8, H * 0.62, 26
    d.ellipse([(cx - r) * ss, (cy - r) * ss, (cx + r) * ss, (cy + r) * ss], fill=(255, 43, 43, 255))
    img = overlay(img, lay)
    img = glow(img, 0.8, 0.62, 0.06, "#ff2b2b", 0.35)
    return img


def dot_sun():
    img = np.zeros((H, W, 3), np.float32) + 3
    ss = 2
    lay = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    step = 30
    cx, cy, R = W * 0.5, H * 0.46, W * 0.36
    for gy in range(0, H, step):
        for gx in range(0, W, step):
            x, y = gx + step / 2, gy + step / 2
            dist = math.hypot(x - cx, y - cy)
            if dist < R:
                t = 1 - dist / R
                r = 3 + 8 * t ** 0.6
                col = (255, 43 + int(60 * (1 - t)), 43, 255)
            else:
                r = 1.4
                col = (255, 255, 255, 50)
            d.ellipse([(x - r) * ss, (y - r) * ss, (x + r) * ss, (y + r) * ss], fill=col)
    return overlay(img, lay)


# ------------------------------------------------------------------------------------------- metro

def metro_cobalt():
    img = vgrad((0, "#0050ef"), (1, "#002a8a"))
    img = glow(img, 0.9, 0.1, 0.8, "#3d8bff", 0.5)
    ss = 1
    lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    for k in range(9):  # big flat diagonal panes
        x0 = -W + k * W * 0.32
        d.polygon([(x0, H), (x0 + W * 0.9, 0), (x0 + W * 0.9 + 90, 0), (x0 + 90, H)], fill=(255, 255, 255, 10 + (k % 3) * 6))
    return grain(overlay(img, lay), 1.0)


def metro_blocks():
    img = np.zeros((H, W, 3), np.float32) + 8
    lay = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    cols = ["#1ba1e2", "#a4c400", "#f09609", "#e51400", "#8cbf26", "#6a00ff", "#00aba9", "#d80073", "#2d89ef"]
    u = W // 8
    g = 10
    for gy in range(0, H // u + 1):
        for gx in range(8):
            v = rng.random()
            if v < 0.55:
                continue
            col = hexc(cols[int(rng.integers(len(cols)))])
            a = int(30 + 90 * rng.random() * (1 - gy / (H / u)) ** 1.5)
            d.rectangle([gx * u + g / 2, gy * u + g / 2, gx * u + u - g / 2, gy * u + u - g / 2], fill=tuple(int(c) for c in col) + (a,))
    return overlay(img, lay)


# ------------------------------------------------------------------------------------------- tactical

def tactical_radar():
    img = vgrad((0, "#060906"), (1, "#020302"))
    img = glow(img, 0.5, 0.42, 0.7, "#2a3a10", 0.6)

    def radar(d, s, color, w):
        cx, cy = W * s * 0.5, H * s * 0.42
        amber = (255, 176, 0, 200)
        dim = (255, 176, 0, 70)
        for k in range(1, 6):
            r = W * s * 0.085 * k
            d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=amber if k == 5 else dim, width=int(w))
        R = W * s * 0.425
        d.line([(cx - R * 1.1, cy), (cx + R * 1.1, cy)], fill=dim, width=int(w))
        d.line([(cx, cy - R * 1.1), (cx, cy + R * 1.1)], fill=dim, width=int(w))
        for k in range(72):
            a = math.radians(k * 5)
            r1 = R * (0.95 if k % 6 == 0 else 0.975)
            d.line([(cx + r1 * math.cos(a), cy + r1 * math.sin(a)), (cx + R * math.cos(a), cy + R * math.sin(a))], fill=amber, width=int(w))
        # faint grid
        step = W * s / 16
        for i in range(0, int(H * s / step) + 1):
            d.line([(0, i * step), (W * s, i * step)], fill=(124, 255, 79, 14), width=1)
        for i in range(17):
            d.line([(i * step, 0), (i * step, H * s)], fill=(124, 255, 79, 14), width=1)
    halo, core = glow_lines(radar, None, 2, 12)
    img = add_light(img, halo, 0.8)
    img = overlay(img, core)
    # sweep wedge
    ang = np.arctan2(yy - 0.42 * H, xx - 0.5 * W)
    dist = np.hypot(xx - 0.5 * W, yy - 0.42 * H)
    sweep = np.clip(1 - ((ang - (-0.6)) % (2 * math.pi)) / 1.2, 0, 1) * (dist < W * 0.425)
    img += sweep[..., None] * hexc("#ffb000") * 0.22
    # blips
    for (bx, by) in [(0.62, 0.36), (0.38, 0.5), (0.7, 0.47)]:
        img = glow(img, bx, by, 0.012, "#7cff4f", 1.6)
    return vignette(grain(img, 1.5), 0.5)


def tactical_topo():
    img = vgrad((0, "#0a0d08"), (1, "#050604"))
    # smooth noise field from a few low-frequency sines, then contour lines
    f = (np.sin(U * 5.1 + 1.3) * np.cos(V * 3.3 + 0.4) + 0.6 * np.sin(U * 9.7 - V * 4.1 + 2.0)
         + 0.4 * np.cos(U * 2.2 + V * 7.9) + 0.25 * np.sin((U + V) * 13.0))
    lines = np.abs(((f * 6) % 1) - 0.5)
    c = np.clip(1 - lines / 0.035, 0, 1)
    major = np.abs(((f * 1.5) % 1) - 0.5)
    cm = np.clip(1 - major / 0.012, 0, 1)
    img += c[..., None] * hexc("#7a8a4a") * 0.35 + cm[..., None] * hexc("#ffb000") * 0.45
    return vignette(grain(img, 1.5), 0.45)


# ------------------------------------------------------------------------------------------- glass

def glass_aurora():
    img = vgrad((0, "#070a18"), (1, "#0d0a1f"))
    img = blob_layer(img, [
        (0.2, 0.25, 0.55, 0.18, "#2f6bff"), (0.85, 0.4, 0.5, 0.2, "#c04dff"),
        (0.3, 0.7, 0.6, 0.2, "#ff5fa8"), (0.8, 0.85, 0.45, 0.15, "#22c6ff"),
    ], blur=300)
    return vignette(grain(img, 1.4), 0.35)


def glass_pastel():
    img = vgrad((0, "#7f9cff"), (0.5, "#c58bd6"), (1, "#ff9fb8"))
    img = blob_layer(img, [
        (0.1, 0.18, 0.5, 0.16, "#6fd6ff"), (0.95, 0.38, 0.5, 0.18, "#ff8fc8"),
        (0.25, 0.72, 0.55, 0.18, "#ffc58f"), (0.85, 0.9, 0.45, 0.15, "#a88bff"),
    ], blur=220)
    return grain(img, 1.2) * 0.9  # a little darker so white text stays readable


# ------------------------------------------------------------------------------------------- synth

def synth_sun():
    img = vgrad((0, "#120428"), (0.35, "#3a0b5e"), (0.55, "#9c1f7a"), (0.6, "#2a0640"), (1, "#0a0216"))
    cx, cy, r = 0.5, 0.42, 0.32
    d = np.hypot((xx - cx * W) / W, (yy - cy * H) / W)
    inside = (d < r).astype(np.float32)
    t = np.clip((yy - (cy * H - r * W)) / (2 * r * W), 0, 1)
    sun = np.stack([np.interp(t, [0, 1], [255, 255]), np.interp(t, [0, 1], [230, 60]), np.interp(t, [0, 1], [90, 160])], -1)
    # horizontal cuts in the lower half of the sun, getting thicker
    cut = np.ones_like(t)
    for k in range(7):
        y0 = cy * H + (k + 1) * r * W * 0.13
        h = 6 + k * 5
        cut *= 1 - ((yy > y0) & (yy < y0 + h)).astype(np.float32)
    m = (inside * cut)[..., None]
    img = img * (1 - m) + sun * m
    img = glow(img, cx, cy, 0.45, "#ff4fd8", 0.35)
    horizon = 0.6
    img[int(horizon * H):] = img[int(horizon * H):] * 0.3 + hexc("#0a0216") * 0.7

    def grid(dr, s, color, w):
        hy = horizon * H * s
        vx = W * s / 2
        for i in range(-16, 17):
            dr.line([(vx + i * 8 * s, hy), (vx + i * W * s * 0.2, H * s)], fill=(255, 79, 216, 255), width=int(w))
        z = 1.0
        while z < 40:
            y = hy + (H * s - hy) / z
            dr.line([(0, y), (W * s, y)], fill=(255, 79, 216, 255), width=int(w))
            z *= 1.3
    halo, core = glow_lines(grid, None, 2, 16)
    img = add_light(img, halo, 1.0)
    img = add_light(img, core, 0.8)
    img = glow(img, 0.5, horizon, 1.4, "#ffb347", 0.8, aspect=0.004)
    return vignette(grain(img, 1.5), 0.4)


def synth_wave():
    img = vgrad((0, "#1a0638"), (0.5, "#4a0f6b"), (1, "#ff6f91"))
    for k in range(14):
        y0 = 0.35 + k * 0.045
        c = y0 + 0.025 * np.sin(U * math.pi * 2 + k * 0.6)
        line = np.exp(-((V - c) / 0.0022) ** 2)
        col = hexc("#ffb347") if k % 2 else hexc("#ff4fd8")
        img += line[..., None] * col * (0.5 + 0.04 * k)
    img = glow(img, 0.5, 0.22, 0.3, "#ff4fd8", 0.4)
    return vignette(grain(img, 1.4), 0.35)


# ------------------------------------------------------------------------------------------- crimson

def crimson_silk():
    img = vgrad((0, "#050505"), (1, "#0a0303"))
    acc = np.zeros((H, W), np.float32)
    for k in range(7):
        c = 0.25 + k * 0.09 + 0.12 * np.sin(U * math.pi * 1.2 + k * 0.7) + 0.05 * np.sin(U * 7 + k)
        acc += np.exp(-((V - c) / (0.035 + 0.01 * (k % 3))) ** 2) * (0.5 + 0.5 * np.sin(U * 3 + k))
    acc = np.clip(acc, 0, 1.6)
    img += acc[..., None] * hexc("#c4001f") * 0.75 + (acc ** 4)[..., None] * hexc("#ff5a6e") * 0.2
    return vignette(grain(img, 1.5), 0.5)


def crimson_carbon():
    # carbon weave: two diagonal stripe sets alternating in a checker
    a = ((xx + yy) // 14) % 2
    b = ((xx - yy) // 14) % 2
    cell = ((xx // 28) + (yy // 28)) % 2
    weave = np.where(cell == 0, a, b).astype(np.float32)
    img = np.zeros((H, W, 3), np.float32) + (14 + weave * 10)[..., None]
    img += (np.sin((xx + yy) / 14 * math.pi) * 3)[..., None]
    # red light streak
    diag = U * 0.8 - V * 0.35
    streak = np.exp(-((diag - 0.05) / 0.012) ** 2) * 0.9 + np.exp(-((diag - 0.05) / 0.09) ** 2) * 0.45
    streak2 = np.exp(-((diag + 0.22) / 0.006) ** 2) * 0.5 + np.exp(-((diag + 0.22) / 0.05) ** 2) * 0.2
    img += (streak + streak2)[..., None] * hexc("#ff1e3c") * 0.8
    img = glow(img, 0.85, 0.15, 0.3, "#ff1e3c", 0.25)
    return vignette(img, 0.55)


# ------------------------------------------------------------------------------------------- mono

def mono_black():
    img = np.zeros((H, W, 3), np.float32)
    img = glow(img, 0.5, -0.05, 0.9, "#ffffff", 0.07)
    return grain(img, 1.2)


def mono_lines():
    img = np.zeros((H, W, 3), np.float32) + 2
    for k in range(26):
        c = 0.28 + k * 0.022 + 0.08 * np.sin(U * math.pi * 1.1 + k * 0.12) * (1 - k / 40)
        line = np.exp(-((V - c) / 0.0011) ** 2)
        img += line[..., None] * 255 * (0.2 + 0.5 * math.sin(k / 26 * math.pi))
    return grain(img, 1.0)


# ------------------------------------------------------------------------------------------- paper

def paper_sand():
    img = vgrad((0, "#f3efe7"), (1, "#e6ded0"))
    img = blob_layer(img, [(0.85, 0.2, 0.5, 0.18, "#e9cfae"), (0.1, 0.75, 0.6, 0.2, "#d9c3a5")], blur=260)
    return grain(img, 2.2)


def paper_circle():
    img = vgrad((0, "#f4f2ee"), (1, "#ebe8e2"))
    ss = 2
    lay = Image.new("RGBA", (W * ss, H * ss), (0, 0, 0, 0))
    d = ImageDraw.Draw(lay)
    cx, cy, r = W * ss * 0.62, H * ss * 0.2, W * ss * 0.22
    d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(20, 20, 20, 255), width=5 * ss)
    r2 = r * 0.18
    d.ellipse([cx + r * 0.55 - r2, cy - r * 0.8 - r2, cx + r * 0.55 + r2, cy - r * 0.8 + r2], fill=(214, 72, 48, 255))
    img = overlay(img, lay)
    return grain(img, 2.0)


def petal(img, cx, cy, rx, ry, angle, color, fill=0.55, rim=0.45, light=(0.0, -1.0)):
    """Translucent rotated ellipse with a lit gradient and a bright rim (One UI style 'bloom' petals)."""
    a = math.radians(angle)
    x = (U - cx) * W
    y = (V - cy) * H
    xr = (x * math.cos(a) + y * math.sin(a)) / (rx * W)
    yr = (-x * math.sin(a) + y * math.cos(a)) / (ry * W)
    d = np.sqrt(xr ** 2 + yr ** 2)
    inside = np.clip((1 - d) / 0.04, 0, 1)
    # light from one side, darker away from it
    shade = np.clip(0.55 + 0.45 * (xr * light[0] + yr * light[1]), 0.15, 1.0)
    alpha = (inside * fill * (0.55 + 0.45 * shade))[..., None]
    col = hexc(color)
    img = img * (1 - alpha) + (col * (0.6 + 0.6 * shade[..., None])) * alpha
    img += (np.exp(-((d - 1) / 0.012) ** 2) * rim)[..., None] * (col * 0.5 + 128)
    return img


def oneui_bloom():
    img = vgrad((0, "#050a24"), (0.55, "#0c1446"), (1, "#05061a"))
    img = glow(img, 0.5, 0.62, 0.7, "#2b3cff", 0.35)
    for (cx, cy, rx, ry, ang, col) in [
        (0.30, 0.66, 0.62, 0.20, -28, "#3d6bff"), (0.72, 0.60, 0.58, 0.18, 34, "#8a4dff"),
        (0.50, 0.76, 0.66, 0.17, 6, "#ff6fa8"), (0.42, 0.55, 0.40, 0.13, -62, "#4fd2ff"),
        (0.62, 0.84, 0.48, 0.12, -14, "#ffb36b"),
    ]:
        img = petal(img, cx, cy, rx, ry, ang, col)
    img = glow(img, 0.5, 0.68, 0.18, "#ffffff", 0.18)
    return vignette(grain(img, 1.3), 0.35)


def oneui_wave():
    img = vgrad((0, "#06223f"), (0.5, "#0a4a7a"), (1, "#03111f"))
    for k, (col, y0, amp, ph) in enumerate([
        ("#38c6ff", 0.58, 0.07, 0.3), ("#2a7bff", 0.66, 0.08, 1.7), ("#7af0e0", 0.74, 0.06, 3.1), ("#1f4fd8", 0.82, 0.07, 4.4),
    ]):
        edge = y0 + amp * np.sin(U * math.pi * 1.3 + ph) + 0.02 * np.sin(U * math.pi * 4.2 + ph)
        below = np.clip((V - edge) / 0.006, 0, 1)
        depth = np.clip((V - edge) / 0.25, 0, 1)
        sheet = hexc(col) * (1 - 0.65 * depth[..., None])
        a = (below * 0.78)[..., None]
        img = img * (1 - a) + sheet * a
        img += (np.exp(-((V - edge) / 0.004) ** 2) * 0.55)[..., None] * 255
    img = glow(img, 0.75, 0.2, 0.5, "#4fb6ff", 0.25)
    return vignette(grain(img, 1.2), 0.3)


ALL = {
    "oneui_bloom": oneui_bloom, "oneui_wave": oneui_wave,
    "neon_grid": neon_grid, "neon_rings": neon_rings,
    "island_flow": island_flow, "island_dusk": island_dusk, "island_ocean": island_ocean,
    "you_sage": you_sage, "you_coral": you_coral,
    "dot_grid": dot_grid, "dot_sun": dot_sun,
    "metro_cobalt": metro_cobalt, "metro_blocks": metro_blocks,
    "tactical_radar": tactical_radar, "tactical_topo": tactical_topo,
    "glass_aurora": glass_aurora, "glass_pastel": glass_pastel,
    "synth_sun": synth_sun, "synth_wave": synth_wave,
    "crimson_silk": crimson_silk, "crimson_carbon": crimson_carbon,
    "mono_black": mono_black, "mono_lines": mono_lines,
    "paper_sand": paper_sand, "paper_circle": paper_circle,
}

if __name__ == "__main__":
    names = sys.argv[1:] or list(ALL)
    for n in names:
        save(ALL[n](), n)
