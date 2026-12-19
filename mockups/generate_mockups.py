#!/usr/bin/env python3
"""FFLite GUI 设计稿生成器：输出 SVG，再由 rsvg-convert 转 PNG。

运行： python3 generate_mockups.py && ./render.sh
"""
from __future__ import annotations

import html
import os
import subprocess

OUT = os.path.dirname(os.path.abspath(__file__))
FONT = "'Noto Sans CJK SC','Noto Sans CJK JP',sans-serif"
MONO = "'Noto Sans Mono','JetBrains Mono NL',monospace"

LIGHT = dict(
    bg="#F3F7F5", surf="#FFFFFF", surf2="#EAF3EE", surf3="#DFEFE7",
    pri="#0E9F6E", pri_d="#0A7E57", pri_c="#DDF5E8", on_pri_c="#07543B",
    txt="#0F1A16", txt2="#5C6A63", txt3="#8B9992", out="#D9E4DE",
    err="#D64545", err_c="#FDE8E8", warn="#B7791F", warn_c="#FFF3D6",
    term_bg="#0D1512", term_txt="#D8E8E0", term_g="#5BE49B",
    term_b="#7CC4FF", term_a="#F6C177", term_m="#7C8D85", chip_sel="#0E9F6E",
    overlay="#0B1210",
)
DARK = dict(
    bg="#0A110E", surf="#111B17", surf2="#17251F", surf3="#1E342B",
    pri="#3DDC97", pri_d="#2BB87B", pri_c="#123D2E", on_pri_c="#B8F5D8",
    txt="#E9F4EE", txt2="#9FB3A9", txt3="#6F8379", out="#24362E",
    err="#FF7A7A", err_c="#3A1B1D", warn="#F6C177", warn_c="#3A2E15",
    term_bg="#060B09", term_txt="#D8E8E0", term_g="#5BE49B",
    term_b="#7CC4FF", term_a="#F6C177", term_m="#7C8D85", chip_sel="#3DDC97",
    overlay="#000000",
)

_uid = 0


def nid(prefix="u"):
    global _uid
    _uid += 1
    return f"{prefix}{_uid}"


def esc(s):
    return html.escape(str(s), quote=True)


def text(x, y, t, size=12, fill="#000", weight=400, anchor="start", font=FONT,
         opacity=1, spacing=None):
    extra = f' letter-spacing="{spacing}"' if spacing else ""
    return (f'<text x="{x}" y="{y}" font-family="{font}" font-size="{size}" '
            f'font-weight="{weight}" fill="{fill}" text-anchor="{anchor}" '
            f'opacity="{opacity}"{extra}>{esc(t)}</text>')


def rrect(x, y, w, h, r=12, fill="none", stroke="none", sw=1, opacity=1):
    return (f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" '
            f'fill="{fill}" stroke="{stroke}" stroke-width="{sw}" opacity="{opacity}"/>')


def circle(cx, cy, r, fill="none", stroke="none", sw=1, opacity=1):
    return (f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="{fill}" stroke="{stroke}" '
            f'stroke-width="{sw}" opacity="{opacity}"/>')


def line(x1, y1, x2, y2, stroke="#000", sw=1, opacity=1, cap="round", dash=None):
    d = f' stroke-dasharray="{dash}"' if dash else ""
    return (f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{stroke}" '
            f'stroke-width="{sw}" stroke-linecap="{cap}" opacity="{opacity}"{d}/>')


def path(d, fill="none", stroke="none", sw=1, opacity=1, cap="round", join="round"):
    return (f'<path d="{d}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" '
            f'stroke-linecap="{cap}" stroke-linejoin="{join}" opacity="{opacity}"/>')


def poly(points, fill="none", stroke="none", sw=1, opacity=1):
    return (f'<polygon points="{points}" fill="{fill}" stroke="{stroke}" '
            f'stroke-width="{sw}" opacity="{opacity}"/>')


def est_width(s, size):
    w = 0.0
    for ch in str(s):
        if ord(ch) > 0x2E80:
            w += size
        elif ch in "ilI.,:;'|! ":
            w += size * 0.30
        elif ch in "mwMW":
            w += size * 0.85
        else:
            w += size * 0.56
    return w


def icon(name, x, y, size=22, color="#000", sw=1.7):
    """24x24 坐标系里的轻量线条图标。"""
    body = ""
    k = color
    st = f'stroke="{k}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" fill="none"'
    if name == "plus":
        body = f'<path d="M12 5v14M5 12h14" {st}/>'
    elif name == "minus":
        body = f'<path d="M5 12h14" {st}/>'
    elif name == "play":
        body = f'<path d="M8 5.5v13l11-6.5z" fill="{k}"/>'
    elif name == "pause":
        body = f'<rect x="7" y="5" width="3.6" height="14" rx="1" fill="{k}"/><rect x="13.4" y="5" width="3.6" height="14" rx="1" fill="{k}"/>'
    elif name == "video":
        body = (f'<rect x="3" y="6" width="12" height="12" rx="3" {st}/>'
                f'<path d="M15 10.5l6-3.5v10l-6-3.5z" fill="{k}"/>')
    elif name == "compress":
        body = (f'<path d="M4 9V4h5M15 4h5v5M20 15v5h-5M9 20H4v-5" {st}/>'
                f'<path d="M4.5 4.5L9 9M19.5 4.5L15 9M19.5 19.5L15 15M4.5 19.5L9 15" {st}/>')
    elif name == "swap":
        body = (f'<path d="M4 8h14l-4-4M20 16H6l4 4" {st}/>')
    elif name == "scissors":
        body = (f'<circle cx="6" cy="7" r="2.6" {st}/><circle cx="6" cy="17" r="2.6" {st}/>'
                f'<path d="M8.2 8.6l11.3-4.6M8.2 15.4l11.3 4.6M8.2 8.6l6.3 3.4M8.2 15.4l6.3-3.4" {st}/>')
    elif name == "music":
        body = (f'<path d="M9 18V5l10-2v13" {st}/><circle cx="7" cy="18" r="2.6" {st}/><circle cx="17" cy="16" r="2.6" {st}/>')
    elif name == "gif":
        body = (f'<rect x="3" y="6" width="18" height="12" rx="3" {st}/>'
                f'<text x="12" y="14.6" font-family="{FONT}" font-size="6.5" font-weight="700" fill="{k}" text-anchor="middle">GIF</text>')
    elif name == "merge":
        body = (f'<rect x="3" y="4" width="6" height="6" rx="1.5" {st}/>'
                f'<rect x="3" y="14" width="6" height="6" rx="1.5" {st}/>'
                f'<path d="M10 7h3l4 4.5M10 17h3l4-4.5" {st}/>')
    elif name == "resize":
        body = (f'<rect x="4" y="4" width="16" height="16" rx="3" {st}/>'
                f'<path d="M9 15l6-6M15 9h-4M15 9v4" {st}/>')
    elif name == "terminal":
        body = (f'<rect x="3" y="4" width="18" height="16" rx="3" {st}/>'
                f'<path d="M7 9l3 3-3 3M13 15h4" {st}/>')
    elif name == "back":
        body = f'<path d="M15 5l-7 7 7 7" {st}/>'
    elif name == "chevron":
        body = f'<path d="M9 5l7 7-7 7" {st}/>'
    elif name == "chevron_down":
        body = f'<path d="M5 9l7 7 7-7" {st}/>'
    elif name == "gear":
        body = (f'<circle cx="12" cy="12" r="3.2" {st}/><circle cx="12" cy="12" r="7" {st}/>'
                f'<path d="M12 2.5v2.5M12 19v2.5M2.5 12H5M19 12h2.5M5.2 5.2l1.8 1.8M17 17l1.8 1.8M18.8 5.2L17 7M7 17l-1.8 1.8" {st}/>')
    elif name == "folder":
        body = f'<path d="M3 7a2 2 0 012-2h4l2 2h8a2 2 0 012 2v8a2 2 0 01-2 2H5a2 2 0 01-2-2z" {st}/>'
    elif name == "check":
        body = f'<path d="M5 12.5l4.5 4.5L19 7" {st}/>'
    elif name == "check_circle":
        body = f'<circle cx="12" cy="12" r="9" fill="{k}"/><path d="M7.5 12.2l3 3 6-6" stroke="#fff" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" fill="none"/>'
    elif name == "close":
        body = f'<path d="M6 6l12 12M18 6L6 18" {st}/>'
    elif name == "cancel":
        body = (f'<circle cx="12" cy="12" r="8" {st}/><path d="M9 9l6 6M15 9l-6 6" {st}/>')
    elif name == "share":
        body = (f'<circle cx="18" cy="5" r="2.4" {st}/><circle cx="6" cy="12" r="2.4" {st}/>'
                f'<circle cx="18" cy="19" r="2.4" {st}/><path d="M8.2 10.8l7.6-4.4M8.2 13.2l7.6 4.4" {st}/>')
    elif name == "clock":
        body = f'<circle cx="12" cy="12" r="8" {st}/><path d="M12 7v5l3 2" {st}/>'
    elif name == "sparkle":
        body = f'<path d="M12 2.5l1.9 5.6L19.5 10l-5.6 1.9L12 17.5l-1.9-5.6L4.5 10l5.6-1.9z" fill="{k}"/><path d="M18.5 15.5l.7 2 2 .7-2 .7-.7 2-.7-2-2-.7 2-.7z" fill="{k}"/>'
    elif name == "copy":
        body = f'<rect x="8" y="8" width="11" height="12" rx="2.5" {st}/><path d="M5 16V6a2 2 0 012-2h9" {st}/>'
    elif name == "edit":
        body = f'<path d="M4 20h4L19 9l-4-4L4 16v4z" {st}/><path d="M13.5 6.5l4 4" {st}/>'
    elif name == "more":
        body = f'<circle cx="6" cy="12" r="1.6" fill="{k}"/><circle cx="12" cy="12" r="1.6" fill="{k}"/><circle cx="18" cy="12" r="1.6" fill="{k}"/>'
    elif name == "search":
        body = f'<circle cx="10" cy="10" r="6" {st}/><path d="M14.5 14.5L20 20" {st}/>'
    elif name == "list":
        body = (f'<path d="M8 6h12M8 12h12M8 18h12" {st}/>'
                f'<circle cx="4.5" cy="6" r="1.3" fill="{k}"/><circle cx="4.5" cy="12" r="1.3" fill="{k}"/><circle cx="4.5" cy="18" r="1.3" fill="{k}"/>')
    elif name == "sliders":
        body = (f'<path d="M5 7h14M5 12h14M5 17h14" {st}/>'
                f'<circle cx="9" cy="7" r="2" fill="{k}"/><circle cx="15" cy="12" r="2" fill="{k}"/><circle cx="8" cy="17" r="2" fill="{k}"/>')
    elif name == "waveform":
        body = "".join(
            f'<rect x="{x}" y="{12-h/2}" width="2.4" height="{h}" rx="1.2" fill="{k}"/>'
            for x, h in [(3, 6), (7, 12), (11, 18), (15, 10), (19, 5)]
        ) + f'<rect x="22" y="17" width="0" height="0"/>'
    elif name == "info":
        body = f'<circle cx="12" cy="12" r="9" {st}/><path d="M12 11v5" {st}/><circle cx="12" cy="8" r="1.1" fill="{k}"/>'
    elif name == "trash":
        body = f'<path d="M5 7h14M9 7V5h6v2M7 7l1 13h8l1-13M10 11v6M14 11v6" {st}/>'
    elif name == "download":
        body = f'<path d="M12 3v12M8 11l4 4 4-4M4 19h16" {st}/>'
    elif name == "arrow_right":
        body = f'<path d="M4 12h15M14 7l5 5-5 5" {st}/>'
    elif name == "arrow_left":
        body = f'<path d="M20 12H5M10 7l-5 5 5 5" {st}/>'
    elif name == "eye":
        body = f'<path d="M2.5 12s3.5-6 9.5-6 9.5 6 9.5 6-3.5 6-9.5 6-9.5-6-9.5-6z" {st}/><circle cx="12" cy="12" r="2.6" {st}/>'
    elif name == "bookmark":
        body = f'<path d="M6 4h12v17l-6-4-6 4z" {st}/>'
    elif name == "code":
        body = f'<path d="M8 8l-5 4 5 4M16 8l5 4-5 4M13.5 5l-3 14" {st}/>'
    elif name == "bolt":
        body = f'<path d="M13 2L4 14h6l-1 8 9-12h-6z" fill="{k}"/>'
    elif name == "wifi":
        body = (f'<path d="M3.5 9.5Q12 2.5 20.5 9.5" {st}/><path d="M6.5 13Q12 8.3 17.5 13" {st}/>'
                f'<path d="M9.5 16.3Q12 14.2 14.5 16.3" {st}/><circle cx="12" cy="19" r="1.2" fill="{k}"/>')
    elif name == "signal":
        body = "".join(
            f'<rect x="{x}" y="{19-h}" width="2.8" height="{h}" rx="1" fill="{k}"/>'
            for x, h in [(4, 4), (8, 7), (12, 10), (16, 13)]
        )
    elif name == "battery":
        body = (f'<rect x="3" y="7" width="16" height="10" rx="2.5" {st}/>'
                f'<rect x="5" y="9" width="10" height="6" rx="1" fill="{k}"/>'
                f'<rect x="20.5" y="10" width="1.8" height="4" rx="0.9" fill="{k}"/>')
    else:
        body = f'<circle cx="12" cy="12" r="8" {st}/>'
    return f'<g transform="translate({x},{y}) scale({size/24})">{body}</g>'


def chip(x, y, label, p, selected=False, w=None, h=30, size=11, fill=None, text_color=None):
    if w is None:
        w = est_width(label, size) + 22
    if selected:
        bgc = fill or p["pri"]
        tc = text_color or "#FFFFFF"
        st = "none"
    else:
        bgc = fill or p["surf2"]
        tc = text_color or p["txt2"]
        st = p["out"] if fill is None else "none"
    return (rrect(x, y, w, h, h / 2, bgc, st, 1)
            + text(x + w / 2, y + h / 2 + size * 0.36, label, size, tc,
                   600 if selected else 500, anchor="middle"))


def chip_row(x, y, labels, p, selected=0, h=30, gap=8, size=11, widths=None):
    s = ""
    cx = x
    for i, lab in enumerate(labels):
        w = widths[i] if widths else est_width(lab, size) + 22
        s += chip(cx, y, lab, p, i == selected, w=w, h=h, size=size)
        cx += w + gap
    return s


def icon_button(x, y, size, name, p, bg=None, fg=None, r=22, icon_size=20, stroke=None):
    bgc = bg if bg is not None else p["surf2"]
    fgc = fg if fg is not None else p["txt"]
    s = circle(x, y, r, bgc, stroke or "none", 1)
    s += icon(name, x - icon_size / 2, y - icon_size / 2, icon_size, fgc)
    return s


def thumb(x, y, w, h, p, style="teal", play=False, r=12, dark_overlay=False):
    cid = nid("thumb")
    grad = {"teal": "gTeal", "amber": "gAmber", "blue": "gBlue", "purple": "gPurple"}[style]
    s = f'<defs><clipPath id="{cid}"><rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}"/></clipPath></defs>'
    s += f'<g clip-path="url(#{cid})">'
    s += f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="url(#{grad})"/>'
    # 山峦 / 剪影
    s += poly(f"{x},{y+h*0.82} {x+w*0.28},{y+h*0.42} {x+w*0.46},{y+h*0.68} {x+w*0.64},{y+h*0.34} {x+w},{y+h*0.78} {x+w},{y+h} {x},{y+h}", fill="#0B3B2E", opacity=0.55)
    s += poly(f"{x},{y+h} {x+w*0.35},{y+h*0.62} {x+w*0.62},{y+h*0.9} {x+w*0.82},{y+h*0.7} {x+w},{y+h*0.95} {x+w},{y+h} {x},{y+h}", fill="#08261E", opacity=0.5)
    s += circle(x + w * 0.76, y + h * 0.26, min(w, h) * 0.11, "#FFF4D6", opacity=0.85)
    if dark_overlay:
        s += f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="#000" opacity="0.18"/>'
    if play:
        r = min(w, h) * 0.18
        s += circle(x + w / 2, y + h / 2, r, "#0B1210", "#FFFFFF", 1.2, 0.72)
        s += icon("play", x + w / 2 - r * 0.45, y + h / 2 - r * 0.55, r * 1.15, "#FFFFFF")
    s += f'</g>'
    return s


def status_bar(p, dark=False):
    fg = p["txt"]
    s = text(22, 19, "9:41", 11, fg, 600)
    s += icon("signal", 270, 6, 22, fg)
    s += icon("wifi", 294, 6, 22, fg)
    s += icon("battery", 318, 6, 24, fg)
    return s


def bottom_nav(p, active="tasks"):
    items = [("tasks", "任务", "list"), ("presets", "预设", "sparkle"), ("settings", "设置", "gear")]
    s = rrect(0, 740, 360, 60, 0, p["surf"])
    s += line(0, 740, 360, 740, p["out"], 1)
    for i, (key, label, ic) in enumerate(items):
        cx = 60 + i * 120
        col = p["pri"] if key == active else p["txt3"]
        s += icon(ic, cx - 11, 750, 22, col, 1.7)
        s += text(cx, 788, label, 10, col, 700 if key == active else 500, anchor="middle")
    return s


def top_bar(p, title, back=True, right=None, dark=False, subtitle=None):
    s = ""
    if back:
        s += icon_button(32, 54, 18, "back", p, bg=p["surf2"], icon_size=18, r=18)
        tx = 60
    else:
        tx = 18
    s += text(tx, 60, title, 17, p["txt"], 700)
    if subtitle:
        s += text(tx, 76, subtitle, 10, p["txt2"], 400)
    if right:
        s += right
    return s


def section_header(x, y, title, p, action=None):
    s = text(x, y, title, 14, p["txt"], 700)
    if action:
        s += text(x + 328, y, action, 11, p["pri"], 600, anchor="end")
    return s


def phone(content, dark=False, name="screen"):
    bg = DARK["bg"] if dark else LIGHT["bg"]
    return f'''<svg xmlns="http://www.w3.org/2000/svg" width="400" height="860" viewBox="0 0 400 860">
<defs>
  <linearGradient id="heroGrad" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#E9F8F1"/><stop offset="1" stop-color="#D5F1E3"/></linearGradient>
  <linearGradient id="gTeal" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#5BC9B4"/><stop offset="1" stop-color="#E6F5D8"/></linearGradient>
  <linearGradient id="gAmber" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#F3B46B"/><stop offset="1" stop-color="#FFE8C2"/></linearGradient>
  <linearGradient id="gBlue" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#6FB7E9"/><stop offset="1" stop-color="#DDEFFF"/></linearGradient>
  <linearGradient id="gPurple" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#A78BFA"/><stop offset="1" stop-color="#EDE4FF"/></linearGradient>
  <filter id="shadow" x="-20%" y="-20%" width="140%" height="150%"><feDropShadow dx="0" dy="8" stdDeviation="10" flood-color="#0A1B14" flood-opacity="0.16"/></filter>
</defs>
<rect width="400" height="860" fill="{'#171E1B' if dark else '#E9EFEC'}"/>
<g filter="url(#shadow)"><rect x="20" y="20" width="360" height="800" rx="36" fill="{bg}"/></g>
<clipPath id="screenClip"><rect x="20" y="20" width="360" height="800" rx="36"/></clipPath>
<g clip-path="url(#screenClip)"><g transform="translate(20,20)">
<rect x="0" y="0" width="360" height="800" fill="{bg}"/>
{content}
</g></g>
<rect x="20" y="20" width="360" height="800" rx="36" fill="none" stroke="{'#2B3B34' if dark else '#C4D2CA'}" stroke-width="1"/>
</svg>'''


# ---------------------------------------------------------------------------
# 1. 首页 / 任务中心
# ---------------------------------------------------------------------------
def screen_home(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    fac = p["txt"]
    s += text(18, 58, "FFLite", 24, fac, 800)
    s += text(18, 76, "轻量 ffmpeg 工具箱", 10.5, p["txt2"])
    s += icon_button(328, 52, 18, "search", p, bg=p["surf2"], icon_size=18, r=18)

    # Hero CTA
    s += rrect(16, 92, 328, 104, 20, "url(#heroGrad)" if not dark else p["pri_c"],
               p["out"] if dark else "none", 1)
    # hero decoration
    s += circle(292, 128, 46, p["pri"], opacity=0.10)
    s += circle(316, 168, 30, p["pri"], opacity=0.08)
    s += circle(42, 144, 21, p["pri"])
    s += icon("plus", 31, 133, 22, "#FFFFFF")
    s += text(74, 130, "选择媒体，开始处理", 15.5, p["on_pri_c"] if dark else p["txt"], 700)
    s += text(74, 148, "视频 · 音频 · 批量 · 系统分享接入", 10, p["txt2"])
    s += rrect(74, 158, 84, 22, 11, p["pri"] if not dark else p["pri"])
    s += text(116, 173, "立即选择", 10, "#FFFFFF", 600, anchor="middle")
    s += icon("chevron", 314, 132, 18, p["pri"] if not dark else p["on_pri_c"])

    # 快捷任务
    s += section_header(18, 228, "快捷任务", p, "全部工具")
    quick = [
        ("压缩视频", "compress"),
        ("转换格式", "swap"),
        ("裁剪片段", "scissors"),
        ("提取音频", "music"),
        ("视频转 GIF", "gif"),
        ("拼接视频", "merge"),
        ("调整分辨率", "resize"),
        ("自定义命令", "terminal"),
    ]
    for i, (label, ic) in enumerate(quick):
        col = i % 4
        row = i // 4
        cx = 18 + col * 84 + 33
        cy = 262 + row * 82
        s += circle(cx, cy, 23, p["surf"], p["out"], 1)
        s += icon(ic, cx - 11, cy - 11, 22, p["pri"])
        s += text(cx, cy + 38, label, 10.5, p["txt2"], 500, anchor="middle")

    # 进行中
    s += section_header(18, 452, "进行中", p, "1 个任务")
    cy = 466
    s += rrect(16, cy, 328, 112, 18, p["surf"], p["out"], 1)
    s += thumb(28, cy + 16, 68, 68, p, style="teal", play=False, r=12)
    s += text(108, cy + 32, "旅行 vlog.mp4", 13, p["txt"], 700)
    s += text(108, cy + 49, "压缩 · 1080p · 均衡", 10, p["txt2"])
    s += rrect(108, cy + 62, 160, 6, 3, p["surf2"])
    s += rrect(108, cy + 62, 99, 6, 3, p["pri"])
    s += text(108, cy + 88, "62%  ·  剩余约 00:50", 9.5, p["txt2"])
    s += icon_button(300, cy + 34, 13, "pause", p, bg=p["surf2"], icon_size=11, r=13)
    s += icon_button(330, cy + 34, 13, "close", p, bg=p["surf2"], icon_size=10, r=13)

    # 最近完成
    s += section_header(18, 614, "最近完成", p, "查看全部")
    rows = [
        ("amber", "生日祝福.mp4", "24.8 MB · 刚刚", "check"),
        ("blue", "播客 0326.m4a", "8.2 MB · 昨天", "check"),
    ]
    y = 628
    for style, name, meta, _ in rows:
        s += rrect(16, y, 328, 44, 12, p["surf"], p["out"], 1)
        s += thumb(24, y + 6, 32, 32, p, style=style, play=False, r=8)
        s += text(65, y + 19, name, 11.5, p["txt"], 600)
        s += text(65, y + 34, meta, 9.5, p["txt2"])
        s += icon("check_circle", 316, y + 14, 16, p["pri"])
        y += 52

    s += bottom_nav(p, "tasks")
    return phone(s, dark, "home")


# ---------------------------------------------------------------------------
# 2. 预设选择
# ---------------------------------------------------------------------------
def screen_preset_picker(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    s += top_bar(p, "选择预设", dark=dark)
    # selected media
    s += rrect(16, 84, 328, 70, 16, p["surf"], p["out"], 1)
    s += thumb(26, 94, 50, 50, p, style="teal", play=False, r=10)
    s += text(88, 108, "旅行 vlog.mp4", 12.5, p["txt"], 700)
    s += text(88, 126, "4K · 00:03:42 · 1.2 GB", 10, p["txt2"])
    s += text(330, 116, "更换", 10.5, p["pri"], 600, anchor="end")

    s += chip_row(16, 170, ["推荐", "压缩", "转码", "裁剪", "音频", "GIF"], p, 0, h=30, gap=5, size=11)
    s += chip(307, 170, "高级", p, False, w=46, h=30, size=11)

    cards = [
        ("推荐", "压缩 · 均衡", "H.264 · 1080p · CRF 26", "约 96 MB", True, "teal"),
        ("小体积", "压缩 · 小体积", "H.265 · 720p · CRF 30", "约 42 MB", False, "amber"),
        ("高画质", "压缩 · 高画质", "H.264 · 原始分辨率 · CRF 20", "约 310 MB", False, "blue"),
        ("秒完成", "仅转换封装", "不重新编码，保持原画质", "约 1.2 GB", False, "purple"),
    ]
    y = 214
    for badge, title, desc, est, selected, style in cards:
        h = 86
        stroke = p["pri"] if selected else p["out"]
        s += rrect(16, y, 328, h, 16, p["surf"], stroke, 1.6 if selected else 1)
        s += rrect(28, y + 16, 52, 52, 14, p["surf2"])
        s += icon("compress" if "压缩" in title else "swap", 44, y + 32, 20, p["pri"])
        s += text(94, y + 28, title, 13, p["txt"], 700)
        s += text(94, y + 46, desc, 10, p["txt2"])
        s += text(94, y + 66, est, 10, p["pri"], 600)
        # badge
        bw = est_width(badge, 9) + 14
        s += rrect(332 - bw - 18, y + 16, bw, 20, 10, p["pri_c"])
        s += text(332 - bw / 2 - 18, y + 30, badge, 9, p["on_pri_c"] if dark else p["on_pri_c"], 600, anchor="middle")
        if selected:
            s += icon("check_circle", 314, y + 56, 20, p["pri"])
        y += h + 10

    # custom preset
    s += rrect(16, y, 328, 58, 16, p["surf2"], p["out"], 1)
    s += icon("plus", 34, y + 18, 20, p["pri"])
    s += text(64, y + 25, "自定义预设", 12, p["txt"], 600)
    s += text(64, y + 42, "把常用参数保存为预设，下次一键复用", 9.5, p["txt2"])
    s += icon("chevron", 318, y + 19, 18, p["txt3"])

    # bottom bar
    s += rrect(0, 726, 360, 74, 0, p["surf"])
    s += line(0, 726, 360, 726, p["out"], 1)
    s += text(18, 750, "预计输出", 9.5, p["txt2"])
    s += text(18, 768, "约 96 MB · 约 2 分 10 秒", 12, p["txt"], 700)
    s += rrect(204, 740, 140, 46, 23, p["pri"])
    s += text(274, 768, "下一步", 13, "#FFFFFF", 700, anchor="middle")
    return phone(s, dark, "preset_picker")


# ---------------------------------------------------------------------------
# 3. 任务编辑器（压缩）
# ---------------------------------------------------------------------------
def screen_editor(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    s += top_bar(p, "压缩视频", dark=dark,
                 right=text(344, 58, "保存", 12, p["pri"], 600, anchor="end"))
    # media card
    s += rrect(16, 80, 328, 146, 18, p["surf"], p["out"], 1)
    s += thumb(24, 88, 312, 108, p, style="teal", play=True, r=12, dark_overlay=True)
    s += text(36, 212, "旅行 vlog.mp4", 12, "#FFFFFF", 700)
    s += text(328, 212, "00:03:42 · 1.2 GB", 9.5, "#E6F2EC", 500, anchor="end")

    # options card
    s += rrect(16, 238, 328, 360, 18, p["surf"], p["out"], 1)
    y = 262
    s += text(30, y, "输出格式", 11, p["txt2"], 500)
    s += chip(102, y - 20, "MP4", p, True, w=56, h=30, size=11)
    s += chip(166, y - 20, "MKV", p, False, w=56, h=30, size=11)
    s += chip(230, y - 20, "WebM", p, False, w=64, h=30, size=11)
    y += 54

    s += text(30, y, "画质", 11, p["txt2"], 500)
    s += text(330, y, "均衡 · CRF 26", 10.5, p["pri"], 600, anchor="end")
    y += 12
    # slider
    s += rrect(30, y, 300, 6, 3, p["surf2"])
    s += rrect(30, y, 176, 6, 3, p["pri"])
    s += circle(206, y + 3, 9, p["pri"], "#FFFFFF", 2)
    s += text(30, y + 24, "小体积", 9, p["txt3"])
    s += text(330, y + 24, "高画质", 9, p["txt3"], anchor="end")
    y += 68

    s += text(30, y, "分辨率", 11, p["txt2"], 500)
    s += chip(100, y - 20, "原始 4K", p, False, w=64, h=30, size=10.5)
    s += chip(170, y - 20, "1080p", p, True, w=58, h=30, size=10.5)
    s += chip(234, y - 20, "720p", p, False, w=54, h=30, size=10.5)
    s += chip(294, y - 20, "480p", p, False, w=50, h=30, size=10.5)
    y += 54

    s += text(30, y, "帧率", 11, p["txt2"], 500)
    s += chip(100, y - 20, "保持", p, True, w=56, h=30, size=10.5)
    s += chip(162, y - 20, "60", p, False, w=48, h=30, size=10.5)
    s += chip(216, y - 20, "30", p, False, w=48, h=30, size=10.5)
    s += chip(270, y - 20, "24", p, False, w=48, h=30, size=10.5)
    y += 54

    s += text(30, y, "音频", 11, p["txt2"], 500)
    s += chip(100, y - 20, "AAC 128k", p, True, w=78, h=30, size=10.5)
    s += chip(184, y - 20, "AAC 192k", p, False, w=78, h=30, size=10.5)
    s += chip(268, y - 20, "移除", p, False, w=48, h=30, size=10.5)
    y += 58
    s += line(30, y - 12, 330, y - 12, p["out"], 1)
    s += icon("sliders", 30, y, 18, p["txt2"])
    s += text(56, y + 14, "高级参数", 11.5, p["txt"], 600)
    s += text(130, y + 14, "编码器 · 码率 · 滤镜 · 额外参数", 9.5, p["txt3"])
    s += icon("chevron", 314, y + 2, 16, p["txt3"])

    # estimate
    s += rrect(16, 610, 328, 56, 14, p["pri_c"], "none")
    s += icon("sparkle", 30, 626, 20, p["pri"])
    s += text(58, 634, "预计输出 约 96 MB · 处理约 2 分 10 秒", 11, p["on_pri_c"], 600)
    s += text(58, 650, "基于当前参数估算，实际以任务完成为准", 9, p["txt2"])

    # output location
    s += rrect(16, 672, 328, 46, 14, p["surf"], p["out"], 1)
    s += icon("folder", 28, 685, 18, p["txt2"])
    s += text(54, 699, "输出到  Movies/FFLite/旅行 vlog_compressed.mp4", 10, p["txt"], 500)
    s += icon("chevron", 324, 686, 14, p["txt3"])

    # bottom bar
    s += rrect(0, 726, 360, 74, 0, p["surf"])
    s += line(0, 726, 360, 726, p["out"], 1)
    s += icon_button(38, 763, 22, "terminal", p, bg=p["surf2"], icon_size=20)
    s += rrect(74, 740, 92, 46, 23, p["surf2"], p["out"], 1)
    s += text(120, 768, "加入队列", 12, p["txt"], 600, anchor="middle")
    s += rrect(176, 740, 168, 46, 23, p["pri"])
    s += icon("play", 203, 754, 16, "#FFFFFF")
    s += text(268, 768, "开始处理", 13, "#FFFFFF", 700, anchor="middle")
    return phone(s, dark, "editor")


# ---------------------------------------------------------------------------
# 4. 运行中（深色，可拖拽控制栏）
# ---------------------------------------------------------------------------
def screen_running():
    p = DARK
    s = status_bar(p, True)
    s += top_bar(p, "正在处理", dark=True,
                 right=icon_button(328, 54, 16, "arrow_right", p, bg=p["surf2"], icon_size=14, r=16))
    # title card
    s += rrect(16, 84, 328, 86, 18, p["surf"], p["out"], 1)
    s += thumb(28, 96, 62, 62, p, style="teal", play=False, r=12)
    s += text(104, 116, "旅行 vlog.mp4", 13, p["txt"], 700)
    s += text(104, 134, "压缩 · 1080p · 均衡", 10, p["txt2"])
    s += chip(104, 142, "H.264 · CRF 26", p, False, w=98, h=22, size=9, fill=p["surf2"], text_color=p["txt2"])

    # circular progress
    cx, cy, r = 180, 292, 62
    s += circle(cx, cy, r, "none", p["out"], 10)
    # arc: 62% of circle; r=62 circumference ~389.6, 62% = 241.5
    dash = 2 * 3.1415926 * r
    s += (f'<circle cx="{cx}" cy="{cy}" r="{r}" fill="none" stroke="{p["pri"]}" stroke-width="10" '
          f'stroke-linecap="round" stroke-dasharray="{dash*0.62:.1f} {dash:.1f}" transform="rotate(-90 {cx} {cy})"/>')
    s += text(cx, cy + 4, "62%", 30, p["txt"], 800, anchor="middle")
    s += text(cx, cy + 24, "处理中", 10, p["txt2"], 500, anchor="middle")

    s += text(180, 386, "已用 01:18  ·  剩余约 00:50", 11, p["txt"], 600, anchor="middle")
    s += text(180, 404, "速度 1.8x  ·  32 fps", 9.5, p["txt2"], 500, anchor="middle")

    # stats cards
    stats = [("输出大小", "61 MB"), ("当前帧", "12,840"), ("编码器", "H.264")]
    for i, (k, v) in enumerate(stats):
        x = 16 + i * 112
        s += rrect(x, 424, 104, 58, 14, p["surf"], p["out"], 1)
        s += text(x + 12, 444, k, 9, p["txt2"])
        s += text(x + 12, 466, v, 14, p["txt"], 700)

    # log preview
    s += rrect(16, 496, 328, 96, 16, p["term_bg"], p["out"], 1)
    s += text(28, 516, "实时日志", 10, p["term_txt"], 600)
    s += text(332, 516, "展开", 9.5, p["term_b"], 600, anchor="end")
    s += text(28, 536, "frame= 12840 fps= 32 q=28.0", 8.8, p["term_g"], 400, font=MONO)
    s += text(28, 551, "size= 61234kB time=00:01:18.20", 8.8, p["term_txt"], 400, font=MONO, opacity=0.85)
    s += text(28, 566, "bitrate= 6401.2kbits/s speed=1.8x", 8.8, p["term_a"], 400, font=MONO, opacity=0.9)

    # draggable control sheet
    s += path("M16 610H344a16 16 0 0116 16v190H0V626a16 16 0 0116-16z", fill=p["surf"], stroke=p["out"], sw=1)
    s += rrect(162, 622, 36, 4, 2, p["txt3"])
    s += text(46, 648, "控制栏", 10, p["txt2"], 600)
    s += text(314, 648, "可拖拽 · 可重排", 9, p["txt3"], 500, anchor="end")
    ctrls = [("pause", "暂停"), ("cancel", "取消"), ("terminal", "日志"), ("arrow_right", "后台")]
    for i, (ic, label) in enumerate(ctrls):
        cx2 = 54 + i * 84
        s += circle(cx2, 696, 25, p["surf2"], p["out"], 1)
        s += icon(ic, cx2 - 11, 685, 22, p["pri"] if i < 2 else p["txt"])
        s += text(cx2, 738, label, 10, p["txt2"], 500, anchor="middle")
    s += text(180, 774, "离开本页不会中断任务，进度通知会保留在通知栏", 8.5, p["txt3"], 400, anchor="middle")
    return phone(s, True, "running")


# ---------------------------------------------------------------------------
# 5. 任务队列 / 历史
# ---------------------------------------------------------------------------
def screen_queue(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    s += text(18, 58, "任务", 24, p["txt"], 800)
    s += icon_button(328, 50, 18, "search", p, bg=p["surf2"], icon_size=18, r=18)
    s += chip_row(16, 78, ["全部", "进行中", "已完成", "失败"], p, 0, h=30, gap=8, size=11)

    # batch card
    s += rrect(16, 122, 328, 176, 18, p["surf"], p["out"], 1)
    s += rrect(28, 134, 46, 46, 14, p["pri_c"])
    s += icon("merge", 40, 146, 22, p["pri"])
    s += text(86, 152, "批量压缩 · 3 个文件", 12.5, p["txt"], 700)
    s += text(86, 169, "按顺序处理 · 约剩余 4 分钟", 9.5, p["txt2"])
    s += text(332, 152, "1/3", 12, p["pri"], 700, anchor="end")
    y = 182
    for name, pct, state in [("旅行 vlog.mp4", 100, "done"), ("生日祝福.mp4", 62, "run"), ("播客 0326.m4a", 0, "wait")]:
        s += text(28, y + 12, name, 10, p["txt"], 500)
        s += text(332, y + 12, f"{pct}%", 9.5, p["pri"] if state == "run" else p["txt3"], 600, anchor="end")
        s += rrect(28, y + 19, 304, 4, 2, p["surf2"])
        if pct:
            s += rrect(28, y + 19, 304 * pct / 100, 4, 2, p["pri"])
        y += 29
    s += line(28, 272, 332, 272, p["out"], 1)
    s += text(28, 290, "查看全部 3 项", 9.5, p["pri"], 600)
    s += icon("chevron_down", 88, 279, 14, p["pri"])

    # running single
    s += rrect(16, 308, 328, 94, 16, p["surf"], p["out"], 1)
    s += thumb(28, 320, 56, 56, p, style="amber", play=False, r=10)
    s += text(96, 334, "生日祝福.mp4", 12, p["txt"], 700)
    s += text(96, 351, "压缩 · 720p · 小体积", 9.5, p["txt2"])
    s += rrect(96, 362, 170, 5, 2.5, p["surf2"])
    s += rrect(96, 362, 105, 5, 2.5, p["pri"])
    s += text(332, 367, "62%", 9.5, p["pri"], 700, anchor="end")
    s += icon_button(302, 384, 12, "pause", p, bg=p["surf2"], icon_size=10, r=12)
    s += icon_button(330, 384, 12, "close", p, bg=p["surf2"], icon_size=9, r=12)

    # completed
    s += section_header(18, 432, "已完成", p, "清理记录")
    done = [
        ("teal", "旅行 vlog_compressed.mp4", "96 MB · 2 分钟前"),
        ("blue", "播客 0326.mp3", "8.2 MB · 昨天"),
    ]
    y = 444
    for style, name, meta in done:
        s += rrect(16, y, 328, 52, 12, p["surf"], p["out"], 1)
        s += thumb(24, y + 8, 36, 36, p, style=style, play=False, r=8)
        s += text(70, y + 22, name, 10.5, p["txt"], 600)
        s += text(70, y + 38, meta, 9, p["txt2"])
        s += icon("check_circle", 310, y + 17, 16, p["pri"])
        s += icon("more", 332, y + 16, 16, p["txt3"])
        y += 60

    # failed
    s += section_header(18, 580, "失败", p)
    s += rrect(16, 592, 328, 64, 12, p["err_c"], "none")
    s += icon("cancel", 28, 608, 18, p["err"])
    s += text(54, 614, "演唱会 clip.mov", 11, p["txt"], 600)
    s += text(54, 630, "失败 · 编码器不可用（libx265）", 9.5, p["err"])
    s += text(330, 622, "重试", 10.5, p["pri"], 700, anchor="end")

    s += text(18, 678, "长按任务可多选，支持批量重试 / 删除", 9, p["txt3"], 400)
    s += circle(308, 696, 22, p["pri"])
    s += icon("plus", 297, 685, 22, "#FFFFFF")
    s += bottom_nav(p, "tasks")
    return phone(s, dark, "queue")


# ---------------------------------------------------------------------------
# 6. 预设管理
# ---------------------------------------------------------------------------
def screen_presets(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    s += text(18, 58, "预设", 24, p["txt"], 800)
    s += icon_button(328, 50, 18, "search", p, bg=p["surf2"], icon_size=18, r=18)
    s += chip_row(16, 78, ["全部", "压缩", "转码", "音频", "GIF", "裁剪"], p, 0, h=30, gap=8, size=11)

    s += section_header(18, 140, "内置预设", p, "共 6 个")
    items = [
        ("社交分享 · 1080p", "H.264 · CRF 23 · AAC 128k", "推荐", "teal", "compress"),
        ("小体积 · H.265", "H.265 · 720p · CRF 30", "省空间", "amber", "compress"),
        ("播客 · MP3 192k", "仅提取音频 · 192 kbps", "音频", "purple", "music"),
        ("无损音频 · FLAC", "提取音频 · 原始采样率", "音频", "blue", "music"),
        ("高清 GIF · 720p", "15 fps · 720px · 循环", "GIF", "amber", "gif"),
        ("裁剪 · 前 30 秒", "快速截取 · 重新编码", "裁剪", "teal", "scissors"),
    ]
    y = 152
    for title, desc, tag, style, ic in items:
        s += rrect(16, y, 328, 62, 14, p["surf"], p["out"], 1)
        s += rrect(26, y + 12, 38, 38, 11, p["surf2"])
        s += icon(ic, 35, y + 21, 20, p["pri"])
        s += text(76, y + 24, title, 11.5, p["txt"], 600)
        s += text(76, y + 40, desc, 9.5, p["txt2"])
        twice = est_width(tag, 8.5) + 14
        s += rrect(326 - twice, y + 12, twice, 18, 9, p["pri_c"])
        s += text(326 - twice / 2, y + 25, tag, 8.5, p["on_pri_c"], 600, anchor="middle")
        s += icon("more", 328, y + 34, 16, p["txt3"])
        y += 70

    s += section_header(18, y + 20, "我的预设", p, "管理")
    y += 32
    s += rrect(16, y, 328, 62, 14, p["surf"], p["out"], 1)
    s += rrect(26, y + 12, 38, 38, 11, p["surf2"])
    s += icon("bookmark", 35, y + 21, 20, p["pri"])
    s += text(76, y + 24, "B站投稿 · 1080p60", 11.5, p["txt"], 600)
    s += text(76, y + 40, "H.264 · 1080p · 60fps · CRF 20", 9.5, p["txt2"])
    s += text(326, y + 24, "自定义", 8.5, p["txt3"], 500, anchor="end")
    s += icon("more", 328, y + 34, 16, p["txt3"])
    y += 70
    s += rrect(16, y, 328, 58, 14, p["surf2"], p["out"], 1, 1)
    s += icon("plus", 34, y + 18, 20, p["pri"])
    s += text(64, y + 25, "新建预设", 12, p["txt"], 600)
    s += text(64, y + 42, "可视化参数 + 命令预览，保存后一键复用", 9.5, p["txt2"])

    s += bottom_nav(p, "presets")
    return phone(s, dark, "presets")


# ---------------------------------------------------------------------------
# 7. 设置
# ---------------------------------------------------------------------------
def screen_settings(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    s += text(18, 58, "设置", 24, p["txt"], 800)

    def row(y, title, value="", ic=None, toggle=None, desc=None):
        out = rrect(16, y, 328, 54, 14, p["surf"], p["out"], 1)
        x = 28
        if ic:
            out += icon(ic, 28, y + 16, 20, p["pri"])
            x = 58
        out += text(x, y + 23, title, 11.5, p["txt"], 600)
        if desc:
            out += text(x, y + 40, desc, 9, p["txt2"])
        if toggle is not None:
            tx = 310
            out += rrect(tx - 20, y + 16, 38, 22, 11, p["pri"] if toggle else p["out"])
            out += circle(tx + (9 if toggle else -9), y + 27, 8, "#FFFFFF")
        elif value:
            out += text(330, y + 27, value, 10, p["txt2"], 500, anchor="end")
            out += icon("chevron", 334, y + 21, 14, p["txt3"])
        return out

    y = 88
    s += text(20, y, "输出", 10, p["pri"], 700)
    y += 10
    s += row(y, "默认输出目录", "Movies/FFLite", ic="folder")
    s += row(y + 56, "文件名模板", "{name}_{preset}", ic="edit")
    y += 124

    s += text(20, y, "性能", 10, p["pri"], 700)
    y += 10
    s += row(y, "硬件加速", "自动（优先 MediaCodec）", ic="bolt")
    s += row(y + 56, "后台运行", "", ic="clock", toggle=True, desc="离开页面后继续处理")
    s += row(y + 112, "并行任务数", "1 个", ic="sliders")
    s += row(y + 168, "忽略电池优化", "已允许", ic="battery")
    y += 236

    s += text(20, y, "外观", 10, p["pri"], 700)
    y += 10
    s += row(y, "主题", "跟随系统", ic="eye")
    s += row(y + 56, "显示高级参数", "", ic="code", toggle=False, desc="默认收起编码器、滤镜等选项")
    y += 124

    s += section_header(18, y, "ffmpeg", p, "组件信息")
    s += rrect(16, y + 10, 328, 64, 14, p["surf"], p["out"], 1)
    s += icon("terminal", 28, y + 28, 20, p["pri"])
    s += text(58, y + 36, "ffmpeg 7.x · LGPL", 11.5, p["txt"], 600)
    s += text(58, y + 54, "内置 arm64-v8a · 支持 H.264 / H.265 / AAC / GIF", 9, p["txt2"])
    s += icon("chevron", 326, y + 34, 14, p["txt3"])

    s += text(180, 726, "FFLite 0.1.0 · 开源许可", 9, p["txt3"], 400, anchor="middle")
    s += bottom_nav(p, "settings")
    return phone(s, dark, "settings")


# ---------------------------------------------------------------------------
# 8. 命令预览 Bottom Sheet
# ---------------------------------------------------------------------------
def screen_command_preview(dark=False):
    p = DARK if dark else LIGHT
    s = status_bar(p, dark)
    s += top_bar(p, "压缩视频", dark=dark,
                 right=text(344, 58, "保存", 12, p["pri"], 600, anchor="end"))
    s += rrect(16, 80, 328, 146, 18, p["surf"], p["out"], 1)
    s += thumb(24, 88, 312, 108, p, style="teal", play=True, r=12, dark_overlay=True)
    s += text(36, 212, "旅行 vlog.mp4", 12, "#FFFFFF", 700)
    s += text(328, 212, "00:03:42 · 1.2 GB", 9.5, "#E6F2EC", 500, anchor="end")
    s += rrect(16, 238, 328, 360, 18, p["surf"], p["out"], 1)
    s += text(30, 262, "输出格式", 11, p["txt2"], 500)
    s += chip(102, 242, "MP4", p, True, w=56, h=30, size=11)
    s += text(30, 312, "画质", 11, p["txt2"], 500)
    s += text(330, 312, "均衡 · CRF 26", 10.5, p["pri"], 600, anchor="end")
    s += rrect(30, 330, 300, 6, 3, p["surf2"])
    s += rrect(30, 330, 176, 6, 3, p["pri"])
    s += circle(206, 333, 9, p["pri"], "#FFFFFF", 2)
    s += text(30, 392, "分辨率", 11, p["txt2"], 500)
    s += chip(100, 372, "原始 4K", p, False, w=64, h=30, size=10.5)
    s += chip(170, 372, "1080p", p, True, w=58, h=30, size=10.5)
    s += chip(234, 372, "720p", p, False, w=54, h=30, size=10.5)
    s += chip(294, 372, "480p", p, False, w=50, h=30, size=10.5)

    # dim overlay
    s += rrect(0, 0, 360, 800, 0, p["overlay"], opacity=0.55)
    # bottom sheet
    s += path("M0 376a24 24 0 0124-24h312a24 24 0 0124 24v424H0z", fill=p["surf"])
    s += rrect(162, 364, 36, 4, 2, p["txt3"])
    s += text(24, 400, "ffmpeg 命令", 16, p["txt"], 700)
    s += text(336, 398, "由参数自动生成", 9.5, p["txt2"], 500, anchor="end")
    # command block
    s += rrect(16, 416, 328, 190, 16, p["term_bg"], p["out"], 1)
    lines = [
        [("ffmpeg", p["term_g"]), (" -y -i ", p["term_txt"]), ('"旅行 vlog.mp4"', p["term_b"])],
        [("-vf ", p["term_txt"]), ("scale=-2:1080 ", p["term_a"]), ("-c:v ", p["term_txt"]), ("libx264", p["term_g"]), (" -preset medium", p["term_txt"])],
        [("-crf ", p["term_txt"]), ("26 ", p["term_a"]), ("-c:a aac -b:a 128k", p["term_txt"])],
        [('"/Movies/FFLite/旅行 vlog_compressed.mp4"', p["term_b"])],
    ]
    ly = 444
    for parts in lines:
        cx = 28
        for token, col in parts:
            s += text(cx, ly, token, 8.8, col, 400, font=MONO)
            cx += est_width(token, 8.8) * 0.92
        ly += 24
    s += text(28, 580, "复制到终端也可运行；路径使用应用私有输出目录示例", 8.5, p["term_m"], 400)

    # info + actions
    s += rrect(16, 622, 328, 54, 14, p["pri_c"])
    s += icon("info", 30, 638, 20, p["pri"])
    s += text(58, 646, "输出位置：内部存储 / Movies/FFLite", 10.5, p["on_pri_c"], 600)
    s += text(58, 661, "可在设置中修改默认目录与文件名模板", 9, p["txt2"])

    s += rrect(16, 696, 150, 46, 23, p["surf2"], p["out"], 1)
    s += icon("copy", 40, 710, 18, p["txt"])
    s += text(104, 724, "复制命令", 12, p["txt"], 600, anchor="middle")
    s += rrect(180, 696, 164, 46, 23, p["pri"])
    s += text(262, 724, "编辑命令", 12.5, "#FFFFFF", 700, anchor="middle")
    return phone(s, dark, "command_preview")


# ---------------------------------------------------------------------------
# 9. 自定义命令（深色）
# ---------------------------------------------------------------------------
def screen_custom_command():
    p = DARK
    s = status_bar(p, True)
    s += top_bar(p, "自定义命令", dark=True,
                 right=text(344, 58, "复制", 12, p["pri"], 600, anchor="end"))
    s += rrect(16, 84, 328, 58, 14, p["warn_c"], "none")
    s += icon("info", 28, 102, 18, p["warn"])
    s += text(54, 108, "使用 {input}、{output} 占位符", 10.5, p["warn"], 700)
    s += text(54, 124, "命令只在本机执行，请确认参数来自可信来源", 9, p["warn"])

    s += text(18, 172, "占位符", 10, p["txt2"], 600)
    s += chip_row(18, 184, ["{input}", "{output}", "{name}", "{ext}", "-y"], p, -1, h=26, gap=6, size=9.5)
    # editor
    s += rrect(16, 224, 328, 222, 16, p["term_bg"], p["out"], 1)
    # line numbers
    for i in range(8):
        s += text(28, 250 + i * 22, str(i + 1), 8.5, p["term_m"], 400, font=MONO)
    lines = [
        [("ffmpeg", p["term_g"]), (" -y -i ", p["term_txt"]), ("{input}", p["term_b"])],
        [("  -c:v ", p["term_txt"]), ("libx264", p["term_g"]), (" -preset medium", p["term_txt"])],
        [("  -crf ", p["term_txt"]), ("24 ", p["term_a"]), ("-c:a aac -b:a 128k", p["term_txt"])],
        [("  -movflags +faststart", p["term_txt"])],
        [("  {output}", p["term_b"])],
    ]
    ly = 250
    for parts in lines:
        cx = 46
        for token, col in parts:
            s += text(cx, ly, token, 8.8, col, 400, font=MONO)
            cx += est_width(token, 8.8) * 0.92
        ly += 22

    s += section_header(18, 486, "常用片段", p)
    frags = [("-vf scale=1280:-2", 128), ("-r 30", 62), ("-an", 52), ("-ss 00:00:10", 100), ("-t 30", 62)]
    cx = 18
    cy = 500
    for lab, w in frags:
        if cx + w > 342:
            cx = 18
            cy += 38
        s += chip(cx, cy, lab, p, -1, w=w, h=30, size=10, fill=p["surf2"], text_color=p["term_a"])
        cx += w + 8

    # validation
    s += rrect(16, 584, 328, 54, 14, p["surf"], p["out"], 1)
    s += icon("check_circle", 28, 602, 20, p["pri"])
    s += text(58, 610, "命令校验通过", 11, p["txt"], 700)
    s += text(58, 626, "识别 2 个占位符 · 输出格式 MP4", 9.5, p["txt2"])

    # bottom
    s += rrect(0, 726, 360, 74, 0, p["surf"])
    s += line(0, 726, 360, 726, p["out"], 1)
    s += rrect(16, 740, 136, 46, 23, p["surf2"], p["out"], 1)
    s += text(84, 768, "保存为预设", 12, p["txt"], 600, anchor="middle")
    s += rrect(164, 740, 180, 46, 23, p["pri"])
    s += icon("play", 194, 754, 16, "#0B1210")
    s += text(270, 768, "运行命令", 13, "#0B1210", 700, anchor="middle")
    return phone(s, True, "custom_command")


def main():
    screens = {
        "01-home": screen_home(False),
        "02-home-dark": screen_home(True),
        "03-preset-picker": screen_preset_picker(False),
        "04-editor": screen_editor(False),
        "05-editor-dark": screen_editor(True),
        "06-running-dark": screen_running(),
        "07-queue": screen_queue(False),
        "08-presets": screen_presets(False),
        "09-settings": screen_settings(False),
        "10-command-preview": screen_command_preview(False),
        "11-custom-command-dark": screen_custom_command(),
    }
    for name, svg in screens.items():
        fn = os.path.join(OUT, name + ".svg")
        with open(fn, "w", encoding="utf-8") as f:
            f.write(svg)
        print("wrote", fn)
    # 逐张转 PNG
    for name in screens:
        subprocess.run(["rsvg-convert", "-w", "800", "-h", "1720",
                        os.path.join(OUT, name + ".svg"),
                        "-o", os.path.join(OUT, name + ".png")], check=True)


if __name__ == "__main__":
    main()
