# 重新生成 README 素材（截图 + 仓库横幅）。
#
# 用法：python make_screenshots.py <原始截图目录>
# 原始截图目录需自备（实机截图，含系统状态栏；涉及个人设备信息，不入库）：
#   home.png  settings.png                              # 1440x3200 机型
#   theme_glacier.jpg theme_sunset.jpg
#   home_dark.jpg services.jpg                          # 1373x3051 机型
#
# 本脚本做三件事：裁掉系统状态栏（只展示应用本体）、对收藏卡上的
# 设备名称/位置打码、合成 1600x840 横幅。打码区域坐标见下方 MASK_* 常量。
import os
import sys

from PIL import Image, ImageDraw, ImageFont

RAW = sys.argv[1] if len(sys.argv) > 1 else os.environ.get("RAW_SHOTS", ".")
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


STATUS_1440 = 170   # 1440x3200 机型状态栏高度
STATUS_1373 = 162   # 1373x3051 机型状态栏高度
# 首页收藏卡上的设备名称/位置文字区域（打码用，按机型分辨率给坐标）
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


def prepare(name, status_h, masks=()):
    img = Image.open(os.path.join(RAW, name)).convert("RGB")
    for box in masks:
        pixelate(img, box)
    return img.crop((0, status_h, img.width, img.height))


# ---------- 1. 截图：裁状态栏 + 打码 ----------
prepare("home.png", STATUS_1440, MASK_1440).save(os.path.join(OUT, "home.png"), optimize=True)
prepare("settings.png", STATUS_1440).save(os.path.join(OUT, "settings.png"), optimize=True)
for name in ("theme_glacier.jpg", "theme_sunset.jpg", "services.jpg"):
    prepare(name, STATUS_1373).save(os.path.join(OUT, name), quality=88, optimize=True)
prepare("home_dark.jpg", STATUS_1373, MASK_1373).save(os.path.join(OUT, "home_dark.jpg"), quality=88, optimize=True)

# ---------- 2. 横幅 1600x840 ----------
W, H = 1600, 840
banner = Image.new("RGB", (W, H))
draw = ImageDraw.Draw(banner)
for y in range(H):  # 竖向浅青瓷渐变
    t = y / H
    draw.line((0, y, W, y), fill=(int(242 - 19 * t), int(248 - 10 * t), int(247 - 15 * t)))

TEAL, INK, MUT = (15, 107, 117), (18, 51, 58), (90, 118, 122)

for r in range(4):  # 左上点阵装饰
    for c in range(7):
        draw.ellipse((64 + c * 26, 44 + r * 26, 70 + c * 26, 50 + r * 26), fill=(122, 178, 172))

draw.rounded_rectangle((88, 150, 470, 196), 23, fill=(214, 233, 229))
draw.text((112, 160), "v1.1.0 · 开源 Android · 非官方项目", font=font(False, 24), fill=TEAL)

draw.rounded_rectangle((88, 232, 208, 352), 30, fill=TEAL)
draw.text((148, 292), "码", font=font(True, 76), fill=(255, 255, 255), anchor="mm")
draw.text((240, 292), "一码校园", font=font(True, 96), fill=INK, anchor="lm")
draw.text((90, 396), "CampusLifeHub · Campus QR Vault & Launcher", font=font(True, 26), fill=TEAL)

draw.text((90, 462), "五六个校园 App 的入口，收进一个收藏盒", font=font(True, 34), fill=INK)
draw.text((90, 514), "扫一次认平台 · 本地收藏 · 一键交由官方客户端打开", font=font(False, 26), fill=MUT)

pills = [
    ("液态玻璃 UI", TEAL, (255, 255, 255)),
    ("零网络权限", (214, 233, 229), TEAL),
    ("15+ 校园平台", (198, 226, 236), (23, 74, 92)),
]
x = 90
f_tag = font(True, 24)
for text, bg, fg in pills:
    w = draw.textlength(text, font=f_tag) + 44
    draw.rounded_rectangle((x, 580, x + w, 628), 24, fill=bg)
    draw.text((x + 22, 604), text, font=f_tag, fill=fg, anchor="lm")
    x += w + 16

draw.line((90, 676, 700, 676), fill=(196, 214, 210), width=2)
draw.text((90, 706), "Kotlin 2.3  ·  Jetpack Compose  ·  Liquid Glass  ·  100% 本地存储", font=font(False, 22), fill=MUT)
draw.text((90, 762), "github.com/anchend/CampusLifeHub", font=font(False, 24), fill=(122, 148, 150))


def phone(shot_name, inner_w, pos, front=False):
    img = Image.open(os.path.join(OUT, shot_name)).convert("RGB")
    inner_h = int(inner_w * img.height / img.width)
    img = img.resize((inner_w, inner_h), Image.LANCZOS)
    bez = 12
    bw, bh = inner_w + bez * 2, inner_h + bez * 2
    frame = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    ImageDraw.Draw(frame).rounded_rectangle((0, 0, bw - 1, bh - 1), 44, fill=(24, 26, 30, 255))
    frame.paste(img, (bez, bez), rounded_mask((inner_w, inner_h), 32))
    shadow = Image.new("RGBA", (bw + 40, bh + 40), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((20, 26, bw + 19, bh + 25), 48, fill=(30, 60, 60, 70 if front else 45))
    banner.paste(shadow, (pos[0] - 20, pos[1] - 20), shadow)
    banner.paste(frame, pos, frame)


phone("theme_sunset.jpg", 268, (768, 168))
phone("home_dark.jpg", 268, (1252, 186))
phone("home.png", 300, (972, 84), front=True)

banner.save(os.path.join(OUT, "banner.png"), optimize=True)
print("ok")
