#!/usr/bin/env python3
"""Build Android launcher icons + an in-app logo from img/logo.png (pure stdlib).

The brand mark is white on black (RGB, no alpha). We generate:
  * legacy mipmap PNGs (48/72/96/144/192) for ic_launcher + ic_launcher_round
  * adaptive foreground PNG (432x432, transparent background, art in safe zone)
  * adaptive monochrome PNG (white art on transparent)
  * app/src/main/assets/logo.png at 512x512 (compact in-app copy)
"""
import math
import os
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "img/logo.png")
RES = os.path.join(ROOT, "app/src/main/res")
ASSETS = os.path.join(ROOT, "app/src/main/assets")

# ---------------------------------------------------------------- PNG decode
def decode_png(path):
    d = open(path, "rb").read()
    assert d[:8] == b"\x89PNG\r\n\x1a\n"
    pos, idat = 8, b""
    w = h = bd = ct = 0
    while pos < len(d):
        ln = struct.unpack(">I", d[pos:pos + 4])[0]
        typ = d[pos + 4:pos + 8]
        data = d[pos + 8:pos + 8 + ln]
        if typ == b"IHDR":
            w, h, bd, ct, _, _, interlace = struct.unpack(">IIBBBBB", data)
            assert bd == 8 and interlace == 0 and ct in (2, 6), (bd, ct, interlace)
        elif typ == b"IDAT":
            idat += data
        pos += 12 + ln
    raw = zlib.decompress(idat)
    bpp = 3 if ct == 2 else 4
    stride = w * bpp
    rows = []
    prev = bytearray(stride)

    def paeth(a, b, c):
        p = a + b - c
        pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
        return a if pa <= pb and pa <= pc else (b if pb <= pc else c)

    p = 0
    for _ in range(h):
        ft = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if ft == 1:
            for i in range(bpp, stride):
                line[i] = (line[i] + line[i - bpp]) & 255
        elif ft == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 255
        elif ft == 3:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 255
        elif ft == 4:
            for i in range(stride):
                a = line[i - bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i - bpp] if i >= bpp else 0
                line[i] = (line[i] + paeth(a, b, c)) & 255
        rows.append(line)
        prev = line
    if bpp == 3:
        # expand to RGBA
        rows = [bytearray(b for i in range(0, stride, 3) for b in (r[i], r[i + 1], r[i + 2], 255)) for r in rows]
    return w, h, rows


def write_png(path, w, h, rows):
    """rows: list of bytes/bytearray RGBA (4 bytes per pixel)."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = b"".join(b"\x00" + bytes(r) for r in rows)

    def chunk(tag, data):
        return (struct.pack(">I", len(data)) + tag + data +
                struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF))

    png = (b"\x89PNG\r\n\x1a\n" +
           chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)) +
           chunk(b"IDAT", zlib.compress(raw, 9)) +
           chunk(b"IEND", b""))
    with open(path, "wb") as f:
        f.write(png)
    print(f"wrote {os.path.relpath(path, ROOT)} ({w}x{h}, {len(png):,} bytes)")


def box_resize(rows, sw, sh, dw, dh):
    """Area-average downscale from (sw,sh) RGB/RGBA float rows -> RGBA int rows."""
    out = []
    scale_x = sw / dw
    scale_y = sh / dh
    for dy in range(dh):
        y0 = int(dy * scale_y)
        y1 = max(y0 + 1, min(sh, int((dy + 1) * scale_y)))
        row = bytearray(dw * 4)
        for dx in range(dw):
            x0 = int(dx * scale_x)
            x1 = max(x0 + 1, min(sw, int((dx + 1) * scale_x)))
            sr = sg = sb = sa = cnt = 0
            for y in range(y0, y1):
                r = rows[y]
                for x in range(x0, x1):
                    i = x * 4
                    sr += r[i]; sg += r[i + 1]; sb += r[i + 2]; sa += r[i + 3]
                    cnt += 1
            j = dx * 4
            row[j] = sr // cnt; row[j + 1] = sg // cnt
            row[j + 2] = sb // cnt; row[j + 3] = sa // cnt
        out.append(row)
    return out


def resample(rows, sw, sh, dw, dh):
    """Bilinear-ish sample for arbitrary sizes (fast, good enough for icons)."""
    out = []
    fx = sw / dw
    fy = sh / dh
    for dy in range(dh):
        sy = min(sh - 1, int((dy + 0.5) * fy))
        src = rows[sy]
        row = bytearray(dw * 4)
        for dx in range(dw):
            sx = min(sw - 1, int((dx + 0.5) * fx))
            i = sx * 4
            j = dx * 4
            row[j:j + 4] = src[i:i + 4]
        out.append(row)
    return out


def resize_area(rows, sw, sh, dw, dh):
    # two-step for quality: to 2x target then final box (keeps speed reasonable)
    if sw > dw * 3:
        mid_w, mid_h = dw * 2, dh * 2
        mid = box_resize(rows, sw, sh, mid_w, mid_h)
        return box_resize(mid, mid_w, mid_h, dw, dh)
    return box_resize(rows, sw, sh, dw, dh)


def art_bbox(rows, w, h, thresh=40):
    minx, miny, maxx, maxy = w, h, -1, -1
    for y in range(0, h, 4):
        r = rows[y]
        for x in range(0, w, 4):
            i = x * 4
            if r[i] > thresh or r[i + 1] > thresh or r[i + 2] > thresh:
                if x < minx: minx = x
                if x > maxx: maxx = x
                if y < miny: miny = y
                if y > maxy: maxy = y
    return minx, miny, maxx, maxy


def crop_alpha_art(rows, w, h, x0, y0, x1, y1):
    """Return RGBA rows cropped to bbox; luminance becomes alpha, colour white."""
    cw, ch = x1 - x0 + 1, y1 - y0 + 1
    out = []
    for y in range(y0, y1 + 1):
        src = rows[y]
        row = bytearray(cw * 4)
        for x in range(x0, x1 + 1):
            i = x * 4
            lum = (src[i] * 30 + src[i + 1] * 59 + src[i + 2] * 11) // 100
            j = (x - x0) * 4
            row[j] = 255; row[j + 1] = 255; row[j + 2] = 255
            row[j + 3] = min(255, lum * 255 // 235)
        out.append(row)
    return out, cw, ch


def place_art(art, aw, ah, canvas_w, canvas_h, target_frac, color=(255, 255, 255)):
    """Place art scaled into canvas centered, max dimension = target_frac*canvas."""
    target = int(min(canvas_w, canvas_h) * target_frac)
    scale = target / max(aw, ah)
    nw, nh = max(1, int(aw * scale)), max(1, int(ah * scale))
    scaled = resample(art, aw, ah, nw, nh)
    # composite on transparent canvas
    out = [bytearray(canvas_w * 4) for _ in range(canvas_h)]
    ox, oy = (canvas_w - nw) // 2, (canvas_h - nh) // 2
    for y in range(nh):
        sy = y + oy
        if sy < 0 or sy >= canvas_h: continue
        sr = scaled[y]
        dst = out[sy]
        for x in range(nw):
            sx = x + ox
            if sx < 0 or sx >= canvas_w: continue
            a = sr[x * 4 + 3]
            if a:
                j = sx * 4
                dst[j] = color[0]; dst[j + 1] = color[1]; dst[j + 2] = color[2]
                dst[j + 3] = max(dst[j + 3], a)
    return out


def compose_bg(art, w, h, bg=(3, 2, 2), round_mask=False):
    out = []
    cx = cy = (w - 1) / 2.0
    radius = w / 2.0
    for y in range(h):
        row = bytearray(w * 4)
        for x in range(w):
            j = x * 4
            if round_mask:
                # antialiased circle edge
                dist = math.hypot(x - cx, y - cy)
                cov = max(0.0, min(1.0, radius - dist + 0.5))
                if cov <= 0:
                    continue
            else:
                cov = 1.0
            row[j] = bg[0]; row[j + 1] = bg[1]; row[j + 2] = bg[2]; row[j + 3] = 255
            if not round_mask:
                pass
            # overwrite alpha for round edge below
        out.append(row)
    # composite art over bg with mask
    for y in range(h):
        dst = out[y]
        arow = art[y]
        for x in range(w):
            j = x * 4
            a = arow[j + 3] / 255.0
            if a <= 0:
                if round_mask:
                    dist = math.hypot(x - cx, y - cy)
                    cov = max(0.0, min(1.0, radius - dist + 0.5))
                    dst[j + 3] = int(255 * cov)
                continue
            if round_mask:
                dist = math.hypot(x - cx, y - cy)
                cov = max(0.0, min(1.0, radius - dist + 0.5))
            else:
                cov = 1.0
            # premultiply art over bg
            dst[j] = int(arow[j] * a * cov + bg[0] * (1 - a * cov))
            dst[j + 1] = int(arow[j + 1] * a * cov + bg[1] * (1 - a * cov))
            dst[j + 2] = int(arow[j + 2] * a * cov + bg[2] * (1 - a * cov))
            dst[j + 3] = int(255 * (cov if round_mask else 1.0)) if round_mask else 255
    return out


def main():
    w, h, rows = decode_png(SRC)
    print(f"source: {w}x{h}")
    x0, y0, x1, y1 = art_bbox(rows, w, h)
    print(f"art bbox: ({x0},{y0})-({x1},{y1}) size {x1-x0+1}x{y1-y0+1}")
    # pad bbox slightly
    pad = 24
    x0 = max(0, x0 - pad); y0 = max(0, y0 - pad)
    x1 = min(w - 1, x1 + pad); y1 = min(h - 1, y1 + pad)
    art, aw, ah = crop_alpha_art(rows, w, h, x0, y0, x1, y1)

    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for d, size in densities.items():
        # square legacy: art fills ~72% of the icon (matches normal Android icon padding)
        square = place_art(art, aw, ah, size, size, 0.72)
        icon = compose_bg(square, size, size, round_mask=False)
        write_png(os.path.join(RES, f"mipmap-{d}/ic_launcher.png"), size, size, icon)
        # round legacy: art fills ~62% of circle (safe zone)
        rart = place_art(art, aw, ah, size, size, 0.62)
        round_icon = compose_bg(rart, size, size, round_mask=True)
        write_png(os.path.join(RES, f"mipmap-{d}/ic_launcher_round.png"), size, size, round_icon)

    # Adaptive foreground: 432x432 (108dp @ xxxhdpi), transparent bg, art in safe zone ~60%
    fg_size = 432
    fg = place_art(art, aw, ah, fg_size, fg_size, 0.56)
    write_png(os.path.join(RES, "drawable-xxxhdpi/ic_launcher_foreground.png"), fg_size, fg_size, fg)
    # Monochrome foreground: same silhouette in white on transparent
    mono = place_art(art, aw, ah, fg_size, fg_size, 0.56)
    write_png(os.path.join(RES, "drawable-xxxhdpi/ic_launcher_monochrome.png"), fg_size, fg_size, mono)

    # Compact in-app logo asset: 512x512 full brand mark on black
    compact = place_art(art, aw, ah, 512, 512, 0.78)
    logo512 = compose_bg(compact, 512, 512, round_mask=False)
    write_png(os.path.join(ASSETS, "logo.png"), 512, 512, logo512)


if __name__ == "__main__":
    main()
