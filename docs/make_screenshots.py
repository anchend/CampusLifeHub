# 重新生成 README 视觉素材（脱敏截图 + 高精应用图标 + 仓库横幅）。
#
# 用法：
#   python make_screenshots.py <原始截图目录>   # 完整重跑：脱敏裁切 + 图标 + 横幅
#   python make_screenshots.py --banner-only   # 仅基于现有 screenshots/ 重新渲染图标与横幅
import math
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "screenshots")
os.makedirs(OUT, exist_ok=True)

FONT_CANDIDATES = [
    r"C:\Windows\Fonts\msyhbd.ttc",
    r"C:\Windows\Fonts\msyh.ttc",
    "/usr/share/fonts/truetype/noto/NotoSansCJK-Bold.ttc",
    "/System/Library/Fonts/PingFang.ttc",
]


def font(bold=True, size=24):
    paths = FONT_CANDIDATES if bold else FONT_CANDIDATES[1:] + FONT_CANDIDATES[:1]
    for p in paths:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    raise SystemExit("未找到中文字体，请在 FONT_CANDIDATES 中补充本机路径")


STATUS_1440 = 170
STATUS_1373 = 162
MASK_1440 = [(100, 1850, 700, 2040), (810, 1850, 1390, 2040)]
MASK_1373 = [(95, 1770, 690, 1955), (775, 1770, 1330, 1955)]


def pixelate(img, box, factor=16):
    region = img.crop(box)
    small = region.resize((max(1, region.width // factor), max(1, region.height // factor)), Image.BILINEAR)
    img.paste(small.resize(region.size, Image.NEAREST), box)


def rounded_mask(size, radius):
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, fill=255)
    return mask


def prepare(raw_dir, name, status_h, masks=()):
    img = Image.open(os.path.join(raw_dir, name)).convert("RGB")
    for box in masks:
        pixelate(img, box)
    return img.crop((0, status_h, img.width, img.height))


def lerp_rgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a + (b - a) * t)) for a, b in zip(c1, c2))


def draw_radial_orb(canvas, center, radius, rgb, peak_alpha):
    w, h = canvas.size
    orb = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = orb.load()
    cx, cy = center
    x0 = max(0, int(cx - radius))
    x1 = min(w, int(cx + radius) + 1)
    y0 = max(0, int(cy - radius))
    y1 = min(h, int(cy + radius) + 1)
    r2 = radius * radius
    r, g, b = rgb
    for y in range(y0, y1):
        dy = y - cy
        dy2 = dy * dy
        for x in range(x0, x1):
            dx = x - cx
            d2 = dx * dx + dy2
            if d2 < r2:
                falloff = 1.0 - math.sqrt(d2) / radius
                a = int(peak_alpha * (falloff ** 1.85))
                if a > 0:
                    px[x, y] = (r, g, b, a)
    canvas.alpha_composite(orb)


def render_app_icon(size=512):
    """以 2x 超采样高精度渲染「液态青瓷 · 聚码棱镜」应用图标（与原生 VectorDrawable 1:1 对应）。"""
    S = size * 2
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))

    # 1. 背景极光渐变（深海冰川 -> 青瓷 -> 曜石蓝）
    bg = Image.new("RGBA", (S, S))
    bpx = bg.load()
    c0, c1, c2 = (11, 57, 79), (12, 94, 111), (6, 30, 43)
    inv = 1.0 / (2 * (S - 1))
    for y in range(S):
        for x in range(S):
            t = (x + y) * inv
            rgb = lerp_rgb(c0, c1, t / 0.52) if t < 0.52 else lerp_rgb(c1, c2, (t - 0.52) / 0.48)
            bpx[x, y] = (*rgb, 255)

    draw_radial_orb(bg, (S * 0.22, S * 0.20), S * 0.62, (56, 189, 248), 165)
    draw_radial_orb(bg, (S * 0.80, S * 0.80), S * 0.58, (45, 212, 191), 150)
    draw_radial_orb(bg, (S * 0.82, S * 0.18), S * 0.42, (99, 102, 241), 62)

    # 应用图标圆角裁切（iOS/现代 Android 连续圆角比例 ~22.5%）
    outer_r = int(S * 0.225)
    img.paste(bg, (0, 0), rounded_mask((S, S), outer_r))

    # 2. 悬浮液态玻璃卡片投影
    pad = int(S * 0.155)
    tile_box = (pad, pad, S - pad, S - pad)
    tile_r = int(S * 0.19)
    shadow = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sh_off = int(S * 0.025)
    ImageDraw.Draw(shadow).rounded_rectangle(
        (tile_box[0], tile_box[1] + sh_off, tile_box[2], tile_box[3] + sh_off),
        tile_r,
        fill=(3, 18, 28, 128),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(radius=int(S * 0.028)))
    img.alpha_composite(shadow)

    # 3. 液态玻璃圆角方形填充 + 顶部光学内弧高光
    glass = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    gpx = glass.load()
    tx0, ty0, tx1, ty1 = tile_box
    th = max(1, ty1 - ty0)
    for y in range(ty0, ty1):
        t = (y - ty0) / th
        if t < 0.46:
            k = t / 0.46
            col = (*lerp_rgb((255, 255, 255), (224, 242, 254), k), int(86 - 44 * k))
        else:
            k = (t - 0.46) / 0.54
            col = (*lerp_rgb((224, 242, 254), (13, 148, 136), k), int(42 + 24 * k))
        for x in range(tx0, tx1):
            gpx[x, y] = col

    # 顶部高光弧
    sheen = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    sd = ImageDraw.Draw(sheen)
    for y in range(ty0, ty0 + int(th * 0.42)):
        frac = (y - ty0) / (th * 0.42)
        a = int(95 * ((1.0 - frac) ** 1.6))
        if a > 0:
            sd.line((tx0, y, tx1, y), fill=(255, 255, 255, a))
    glass.alpha_composite(sheen)

    glass_mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(glass_mask).rounded_rectangle(tile_box, tile_r, fill=255)
    clipped_glass = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    clipped_glass.paste(glass, (0, 0), glass_mask)
    img.alpha_composite(clipped_glass)

    # 4. 定向镜面高光描边（左上纯白 -> 右下青瓷反光）
    rim_grad = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    rpx = rim_grad.load()
    for y in range(ty0 - 8, ty1 + 8):
        for x in range(tx0 - 8, tx1 + 8):
            t = max(0.0, min(1.0, ((x - tx0) + (y - ty0)) / (2.0 * th)))
            if t < 0.48:
                k = t / 0.48
                rpx[x, y] = (255, 255, 255, int(242 - 180 * k))
            else:
                k = (t - 0.48) / 0.52
                rpx[x, y] = (*lerp_rgb((255, 255, 255), (94, 234, 212), k), int(62 + 110 * k))
    rim_mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(rim_mask).rounded_rectangle(tile_box, tile_r, outline=255, width=max(4, int(S * 0.015)))
    rim_layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    rim_layer.paste(rim_grad, (0, 0), rim_mask)
    img.alpha_composite(rim_layer)

    # 5. 三角精密 QR 定位阵 + 右下青光棱镜枢纽
    fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fg)
    q_pad = int(S * 0.258)
    gap = int(S * 0.052)
    q_size = (S - 2 * q_pad - gap) // 2
    q_r = int(q_size * 0.28)
    q_stroke = max(6, int(S * 0.033))
    inner_m = int(q_size * 0.30)
    inner_r = max(4, int(q_size * 0.11))

    finders = [
        (q_pad, q_pad, (255, 255, 255, 252), (255, 255, 255, 255)),
        (q_pad + q_size + gap, q_pad, (255, 255, 255, 244), (224, 242, 254, 255)),
        (q_pad, q_pad + q_size + gap, (255, 255, 255, 244), (204, 251, 241, 255)),
    ]
    for fx, fy, stroke_col, core_col in finders:
        fd.rounded_rectangle((fx, fy, fx + q_size, fy + q_size), q_r, outline=stroke_col, width=q_stroke)
        fd.rounded_rectangle(
            (fx + inner_m, fy + inner_m, fx + q_size - inner_m, fy + q_size - inner_m),
            inner_r,
            fill=core_col,
        )

    # 右下青光棱镜徽章
    gx0 = q_pad + q_size + gap - int(S * 0.008)
    gy0 = q_pad + q_size + gap - int(S * 0.008)
    g_sz = q_size + int(S * 0.016)
    gem = Image.new("RGBA", (g_sz, g_sz), (0, 0, 0, 0))
    gem_px = gem.load()
    for y in range(g_sz):
        for x in range(g_sz):
            t = (x + y) / max(1.0, 2.0 * (g_sz - 1))
            rgb = lerp_rgb((103, 232, 249), (45, 212, 191), t / 0.55) if t < 0.55 else lerp_rgb((45, 212, 191), (2, 132, 199), (t - 0.55) / 0.45)
            gem_px[x, y] = (*rgb, 255)
    fg.paste(gem, (gx0, gy0), rounded_mask((g_sz, g_sz), int(g_sz * 0.31)))

    # 四芒星光（贝塞尔平滑点列）
    cx, cy = gx0 + g_sz * 0.5, gy0 + g_sz * 0.5
    arm = g_sz * 0.30
    waist = g_sz * 0.075
    star_pts = []
    anchors = [
        (cx, cy - arm),
        (cx + waist, cy - waist),
        (cx + arm, cy),
        (cx + waist, cy + waist),
        (cx, cy + arm),
        (cx - waist, cy + waist),
        (cx - arm, cy),
        (cx - waist, cy - waist),
    ]
    # 使用二次贝塞尔在四个尖端间生成丝滑星芒轮廓
    tips = [(cx, cy - arm), (cx + arm, cy), (cx, cy + arm), (cx - arm, cy)]
    ctrl = [(cx + waist * 0.55, cy - waist * 0.55), (cx + waist * 0.55, cy + waist * 0.55),
            (cx - waist * 0.55, cy + waist * 0.55), (cx - waist * 0.55, cy - waist * 0.55)]
    for i in range(4):
        p0 = tips[i]
        pc = ctrl[i]
        p2 = tips[(i + 1) % 4]
        for step in range(16):
            t = step / 16.0
            mt = 1.0 - t
            px_v = mt * mt * p0[0] + 2 * mt * t * pc[0] + t * t * p2[0]
            py_v = mt * mt * p0[1] + 2 * mt * t * pc[1] + t * t * p2[1]
            star_pts.append((px_v, py_v))
    fd.polygon(star_pts, fill=(255, 255, 255, 255))

    img.alpha_composite(fg)
    return img.resize((size, size), Image.LANCZOS)


def render_banner(app_icon):
    """合成 1600x840 液态青瓷极光横幅（嵌入新版高精应用图标与三机位实拍）。"""
    W, H = 1600, 840
    banner = Image.new("RGBA", (W, H), (242, 248, 250, 255))
    bpx = banner.load()
    for y in range(H):
        t = y / (H - 1)
        rgb = lerp_rgb((246, 251, 253), (226, 240, 243), t)
        for x in range(W):
            bpx[x, y] = (*rgb, 255)

    # 极光氛围柔光（呼应应用内 AmbientGlassBackground）
    draw_radial_orb(banner, (180, 120), 520, (56, 189, 248), 46)
    draw_radial_orb(banner, (1420, 180), 480, (99, 102, 241), 34)
    draw_radial_orb(banner, (880, 790), 560, (45, 212, 191), 42)

    draw = ImageDraw.Draw(banner)
    TEAL = (13, 106, 118)
    INK = (15, 34, 44)
    MUT = (76, 102, 112)

    # 极简左上点阵纹理
    for r in range(3):
        for c in range(6):
            draw.ellipse((74 + c * 22, 52 + r * 22, 79 + c * 22, 57 + r * 22), fill=(120, 176, 180, 120))

    # 版本徽章胶囊
    badge_text = "v1.1.0  ·  Android 8.0+  ·  零网络权限  ·  MIT"
    f_badge = font(False, 21)
    bw_pill = draw.textlength(badge_text, font=f_badge) + 42
    draw.rounded_rectangle((88, 134, 88 + bw_pill, 178), 22, fill=(215, 236, 238, 220), outline=(14, 116, 144, 55), width=1)
    draw.text((109, 156), badge_text, font=f_badge, fill=TEAL, anchor="lm")

    # 新版液态玻璃应用图标 + 标题锁定
    icon_sz = 128
    icon_resized = app_icon.resize((icon_sz, icon_sz), Image.LANCZOS)
    icon_sh = Image.new("RGBA", (icon_sz + 36, icon_sz + 36), (0, 0, 0, 0))
    ImageDraw.Draw(icon_sh).rounded_rectangle((18, 24, icon_sz + 18, icon_sz + 24), 30, fill=(10, 56, 72, 62))
    icon_sh = icon_sh.filter(ImageFilter.GaussianBlur(radius=12))
    banner.alpha_composite(icon_sh, (70, 206))
    banner.alpha_composite(icon_resized, (88, 220))

    draw.text((242, 266), "一码校园", font=font(True, 86), fill=INK, anchor="lm")
    draw.text((245, 334), "CampusLifeHub · Offline Campus QR Vault", font=font(True, 20), fill=TEAL, anchor="lm")

    draw.text((90, 422), "把宿舍楼里零散的校园设备码，收进一个盒子里", font=font(True, 30), fill=INK)
    draw.text((90, 474), "统一离线识码 · 本地高清重生成 · 系统公开 Intent 确认直达", font=font(False, 23), fill=MUT)

    pills = [
        ("液态玻璃 UI", (14, 116, 144, 245), (255, 255, 255, 255)),
        ("物理零联网", (214, 236, 234, 235), (13, 106, 118, 255)),
        ("15+ 校园平台", (214, 231, 244, 235), (18, 72, 102, 255)),
    ]
    x = 90
    f_tag = font(True, 22)
    for text, bg_c, fg_c in pills:
        pw = draw.textlength(text, font=f_tag) + 42
        draw.rounded_rectangle((x, 548, x + pw, 594), 23, fill=bg_c)
        draw.text((x + 21, 571), text, font=f_tag, fill=fg_c, anchor="lm")
        x += pw + 14

    draw.line((90, 654, 690, 654), fill=(182, 208, 212, 190), width=2)
    draw.text((90, 686), "Kotlin 2.3  ·  Jetpack Compose  ·  Camera2 + ZXing  ·  100% 本地存储", font=font(False, 20), fill=MUT)
    draw.text((90, 742), "github.com/anchend/CampusLifeHub", font=font(False, 22), fill=(104, 134, 142))

    def place_phone(shot_name, inner_w, pos, front=False):
        shot_path = os.path.join(OUT, shot_name)
        if not os.path.exists(shot_path):
            return
        shot = Image.open(shot_path).convert("RGB")
        inner_h = int(inner_w * shot.height / shot.width)
        shot = shot.resize((inner_w, inner_h), Image.LANCZOS)
        bez = 11
        bw, bh = inner_w + bez * 2, inner_h + bez * 2
        frame = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
        ImageDraw.Draw(frame).rounded_rectangle(
            (0, 0, bw - 1, bh - 1),
            42,
            fill=(20, 25, 32, 255),
            outline=(255, 255, 255, 70),
            width=2,
        )
        frame.paste(shot, (bez, bez), rounded_mask((inner_w, inner_h), 32))
        shadow = Image.new("RGBA", (bw + 56, bh + 56), (0, 0, 0, 0))
        ImageDraw.Draw(shadow).rounded_rectangle(
            (28, 34, bw + 27, bh + 33),
            46,
            fill=(10, 42, 54, 88 if front else 54),
        )
        shadow = shadow.filter(ImageFilter.GaussianBlur(radius=18 if front else 13))
        banner.alpha_composite(shadow, (pos[0] - 28, pos[1] - 28))
        banner.alpha_composite(frame, pos)

    place_phone("theme_sunset.jpg", 264, (770, 174))
    place_phone("home_dark.jpg", 264, (1256, 192))
    place_phone("home.png", 302, (974, 82), front=True)

    return banner.convert("RGB")


if __name__ == "__main__":
    banner_only = "--banner-only" in sys.argv
    if not banner_only:
        raw_dir = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("RAW_SHOTS", ".")
        prepare(raw_dir, "home.png", STATUS_1440, MASK_1440).save(os.path.join(OUT, "home.png"), optimize=True)
        prepare(raw_dir, "settings.png", STATUS_1440).save(os.path.join(OUT, "settings.png"), optimize=True)
        for shot_name in ("theme_glacier.jpg", "theme_sunset.jpg", "services.jpg"):
            prepare(raw_dir, shot_name, STATUS_1373).save(os.path.join(OUT, shot_name), quality=88, optimize=True)
        prepare(raw_dir, "home_dark.jpg", STATUS_1373, MASK_1373).save(
            os.path.join(OUT, "home_dark.jpg"), quality=88, optimize=True
        )

    icon = render_app_icon(512)
    icon.save(os.path.join(OUT, "app_icon.png"), optimize=True)
    render_banner(icon).save(os.path.join(OUT, "banner.png"), optimize=True)
    print("ok")
