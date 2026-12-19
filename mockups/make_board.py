#!/usr/bin/env python3
"""把单屏 PNG 拼成设计总览板。"""
from __future__ import annotations

import os

from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
FONT_BOLD = "/usr/share/fonts/noto-cjk/NotoSansCJK-Bold.ttc"
FONT_REG = "/usr/share/fonts/noto-cjk/NotoSansCJK-Regular.ttc"


def font(path, size):
    return ImageFont.truetype(path, size, index=2)  # index 2 = SC


def load_phone(name: str, width: int) -> Image.Image:
    im = Image.open(os.path.join(HERE, name + ".png")).convert("RGBA")
    # 800x1720 画布中，手机屏幕区域为 (40,40)-(760,1640)
    im = im.crop((40, 40, 760, 1640)).resize(
        (width, int(width * 1600 / 720)), Image.LANCZOS
    )
    mask = Image.new("L", im.size, 0)
    d = ImageDraw.Draw(mask)
    r = int(width * 0.10)
    d.rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius=r, fill=255)
    im.putalpha(mask)
    return im


def board(screens, title, subtitle, out, bg="#0D1713", accent="#3DDC97",
          width=300, gap=30, margin=60):
    title_font = font(FONT_BOLD, 34)
    sub_font = font(FONT_REG, 15)
    label_font = font(FONT_BOLD, 15)
    small_font = font(FONT_REG, 12)

    phones = [(name, label, load_phone(name, width)) for name, label in screens]
    ph = phones[0][2].height
    header = 112
    footer = 70
    W = margin * 2 + len(phones) * width + (len(phones) - 1) * gap
    H = header + ph + footer
    img = Image.new("RGBA", (W, H), bg)
    d = ImageDraw.Draw(img)

    # 顶部装饰线
    d.rounded_rectangle((margin, 34, margin + 46, 38), radius=2, fill=accent)
    d.text((margin, 48), title, font=title_font, fill="#F2FAF6")
    d.text((margin, 94), subtitle, font=sub_font, fill="#9DB4A9")

    for i, (name, label, ph_img) in enumerate(phones):
        x = margin + i * (width + gap)
        y = header
        # 阴影
        shadow = Image.new("RGBA", (ph_img.width + 30, ph_img.height + 30), (0, 0, 0, 0))
        sd = ImageDraw.Draw(shadow)
        sd.rounded_rectangle((15, 19, 15 + ph_img.width, 19 + ph_img.height),
                             radius=int(width * 0.10), fill=(0, 0, 0, 120))
        from PIL import ImageFilter
        shadow = shadow.filter(ImageFilter.GaussianBlur(12))
        img.alpha_composite(shadow, (x - 15, y - 15))
        img.alpha_composite(ph_img, (x, y))
        d.text((x + width / 2, y + ph + 18), label, font=label_font,
               fill="#E8F4EE", anchor="ma")
        d.text((x + width / 2, y + ph + 42), "360 × 800 dp · Material 3",
               font=small_font, fill="#6F887C", anchor="ma")

    img.convert("RGB").save(os.path.join(HERE, out), quality=95)
    print("wrote", out, img.size)


def main():
    board(
        [("01-home", "01 · 任务中心"), ("03-preset-picker", "02 · 预设选择"),
         ("04-editor", "03 · 任务编辑"), ("06-running-dark", "04 · 运行中")],
        "FFLite · 图形化轻量 ffmpeg",
        "Android 原生 · Kotlin + Jetpack Compose · Material 3 · 无 Electron / WebView",
        "overview-main.png", width=300, gap=30,
    )
    board(
        [("07-queue", "05 · 队列与历史"), ("08-presets", "06 · 预设管理"),
         ("09-settings", "07 · 设置"), ("10-command-preview", "08 · 命令预览"),
         ("11-custom-command-dark", "09 · 自定义命令")],
        "FFLite · 任务、预设与命令透明",
        "任务队列 · 预设复用 · SAF 输出目录 · ffmpeg 命令可查看 / 可编辑",
        "overview-more.png", width=240, gap=24, margin=60,
    )
    board(
        [("02-home-dark", "首页 · 深色"), ("05-editor-dark", "编辑器 · 深色"),
         ("06-running-dark", "运行中 · 深色"), ("11-custom-command-dark", "自定义命令 · 深色")],
        "FFLite · 深色主题",
        "与浅色共用同一套语义色与组件；支持 Material You 动态取色",
        "overview-dark.png", width=280, gap=30,
    )


if __name__ == "__main__":
    main()
