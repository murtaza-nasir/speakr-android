#!/usr/bin/env python3
"""Verify Speakr Android visual tokens in SpeakrTokens.kt against Speakr web CSS.

Checks hex-for-hex parity with Speakr's canonical stylesheets so Android colors
cannot silently drift from Speakr web:
  - 6 color schemes (--bg-button, --bg-button-hover, --text-accent in light & dark)
  - Classic theme neutrals & status tones (static/css/themes/classic.css)
  - 16 speaker colors (.speaker-color-1..16 light & dark in static/css/styles.css)

Usage:
  python3 tools/check_tokens.py --ssh user@host:/path/to/speakr
  python3 tools/check_tokens.py --web-root /path/to/speakr
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path

TOKENS_KT = (
    Path(__file__).resolve().parent.parent
    / "app/src/main/java/io/github/murtazanasir/speakr/ui/look/SpeakrTokens.kt"
)

SCHEMES = [
    ("BLUE", ":root", ".dark"),
    ("TEAL", ".theme-light-teal", ".dark.theme-dark-teal"),
    ("GREEN", ".theme-light-emerald", ".dark.theme-dark-emerald"),
    ("PURPLE", ".theme-light-purple", ".dark.theme-dark-purple"),
    ("ROSE", ".theme-light-rose", ".dark.theme-dark-rose"),
    ("AMBER", ".theme-light-amber", ".dark.theme-dark-amber"),
]

CLASSIC_TOKEN_MAP = [
    ("--bg", "bg"),
    ("--surface", "surface"),
    ("--surface-dim", "surfaceDim"),
    ("--surface-container", "surfaceContainer"),
    ("--surface-high", "surfaceHigh"),
    ("--text", "text"),
    ("--text-2", "text2"),
    ("--text-3", "text3"),
    ("--border", "border"),
    ("--divider", "divider"),
    ("--chip-bg", "chipBg"),
    ("--chip-fg", "chipFg"),
    ("--input-bg", "inputBg"),
    ("--input-bg-focus", "inputBgFocus"),
    ("--star", "star"),
    ("--danger", "danger"),
    ("--danger-container", "dangerContainer"),
    ("--on-danger-container", "onDangerContainer"),
    ("--warning", "warning"),
    ("--warning-container", "warningContainer"),
    ("--success", "success"),
    ("--success-container", "successContainer"),
    ("--on-success-container", "onSuccessContainer"),
    ("--info-container", "infoContainer"),
    ("--on-info-container", "onInfoContainer"),
]


def read_web_file(web_root: Path | None, ssh_spec: str | None, rel_path: str) -> str:
    if web_root is not None:
        return (web_root / rel_path).read_text(encoding="utf-8")
    host, remote_dir = ssh_spec.split(":", 1)
    out = subprocess.check_output(["ssh", host, f"cat {remote_dir}/{rel_path}"], text=True)
    return out


def extract_css_block(css: str, selector: str) -> dict[str, str]:
    pattern = re.compile(rf"(?:^|\n)\s*{re.escape(selector)}\s*\{{([^}}]+)\}}", re.MULTILINE)
    m = pattern.search(css)
    if not m:
        raise ValueError(f"Could not find CSS block for selector {selector!r}")
    props: dict[str, str] = {}
    for line in m.group(1).splitlines():
        vm = re.search(r"(--[a-z0-9-]+)\s*:\s*(#[0-9a-fA-F]{6})\b", line)
        if vm:
            props[vm.group(1)] = vm.group(2).upper()
    return props


def extract_kt_schemes(kt: str) -> dict[str, dict[str, str]]:
    out: dict[str, dict[str, str]] = {}
    for name, _, _ in SCHEMES:
        m = re.search(rf"^\s+{name}\s*\((.*?^\s+\))[,;]", kt, re.DOTALL | re.MULTILINE)
        if not m:
            raise ValueError(f"Missing enum entry {name} in SpeakrTokens.kt")
        block = m.group(1)
        vals = {}
        for field in ("primary", "primaryHover", "textAccentLight", "textAccentDark"):
            fm = re.search(rf"{field}\s*=\s*Color\(0xFF([0-9A-Fa-f]{{6}})\)", block)
            if fm:
                vals[field] = "#" + fm.group(1).upper()
        out[name] = vals
    return out


def extract_kt_speaker_colors(kt: str, const_name: str) -> list[tuple[str, str]]:
    m = re.search(rf"private val {const_name}\s*=\s*listOf\((.*?)\)", kt, re.DOTALL)
    if not m:
        raise ValueError(f"Missing {const_name} in SpeakrTokens.kt")
    return [
        ("#" + bg.upper(), "#" + fg.upper())
        for bg, fg in re.findall(r"0x([0-9A-Fa-f]{6})\s+to\s+0x([0-9A-Fa-f]{6})", m.group(1))
    ]


def extract_css_speaker_colors(css: str, dark: bool) -> list[tuple[str, str]]:
    prefix = r"\.dark\s+" if dark else r"(?:^|\n)"
    out = []
    for i in range(1, 17):
        pat = re.compile(
            rf"{prefix}\.speaker-color-{i}\s*\{{[^}}]*background-color:\s*(#[0-9A-Fa-f]{{6}})[^}}]*color:\s*(#[0-9A-Fa-f]{{6}})",
            re.MULTILINE,
        )
        m = pat.search(css)
        if not m:
            raise ValueError(f"Missing CSS speaker-color-{i} (dark={dark})")
        out.append((m.group(1).upper(), m.group(2).upper()))
    return out


def extract_kt_palette(kt: str, dark: bool) -> dict[str, str]:
    marker = "dark = true," if dark else "dark = false,"
    idx = kt.find(marker)
    if idx == -1:
        raise ValueError(f"Missing palette block dark={dark}")
    end = kt.find("            )", idx)
    block = kt[idx:end]
    vals: dict[str, str] = {}
    for field, hexv in re.findall(r"(\w+)\s*=\s*Color\(0xFF([0-9A-Fa-f]{6})\)", block):
        vals[field] = "#" + hexv.upper()
    vals.setdefault("surface", "#282828" if dark else "#FFFFFF")
    return vals


def main() -> int:
    ap = argparse.ArgumentParser()
    group = ap.add_mutually_exclusive_group(required=True)
    group.add_argument("--web-root", type=Path, help="Path to local Speakr web repo")
    group.add_argument("--ssh", help="SSH host:path to Speakr web repo (e.g. user@host:/path/to/speakr)")
    args = ap.parse_args()

    styles_css = read_web_file(args.web_root, args.ssh, "static/css/styles.css")
    classic_css = read_web_file(args.web_root, args.ssh, "static/css/themes/classic.css")
    kt = TOKENS_KT.read_text(encoding="utf-8")

    drifts: list[str] = []

    # 1. Check 6 color schemes
    kt_schemes = extract_kt_schemes(kt)
    for name, light_sel, dark_sel in SCHEMES:
        light_css = extract_css_block(styles_css, light_sel)
        dark_css = extract_css_block(styles_css, dark_sel)
        k = kt_schemes[name]
        checks = [
            ("primary", light_css.get("--bg-button")),
            ("primaryHover", light_css.get("--bg-button-hover")),
            ("textAccentLight", light_css.get("--text-accent")),
            ("textAccentDark", dark_css.get("--text-accent")),
        ]
        for field, expected in checks:
            if expected and k.get(field) != expected:
                drifts.append(f"Scheme {name}.{field}: kt={k.get(field)} vs css={expected}")

    # 2. Check Classic neutrals & status tones (light & dark)
    for dark, sel in [
        (False, 'html[data-ui-theme="classic"]'),
        (True, 'html[data-ui-theme="classic"].dark'),
    ]:
        css_vars = extract_css_block(classic_css, sel)
        kt_pal = extract_kt_palette(kt, dark=dark)
        label = "dark" if dark else "light"
        for css_var, kt_field in CLASSIC_TOKEN_MAP:
            expected = css_vars.get(css_var)
            actual = kt_pal.get(kt_field)
            if expected and actual != expected:
                drifts.append(f"Classic {label} {kt_field} ({css_var}): kt={actual} vs css={expected}")

    # 3. Check 16 speaker colors (light & dark)
    for dark, kt_name in [(False, "LIGHT"), (True, "DARK")]:
        css_spk = extract_css_speaker_colors(styles_css, dark=dark)
        kt_spk = extract_kt_speaker_colors(kt, kt_name)
        for idx, (c_pair, k_pair) in enumerate(zip(css_spk, kt_spk), 1):
            if c_pair != k_pair:
                drifts.append(f"Speaker {kt_name} #{idx}: kt={k_pair} vs css={c_pair}")

    if drifts:
        print(f"TOKEN DRIFT DETECTED ({len(drifts)} mismatch(es)):")
        for d in drifts:
            print(f"  - {d}")
        return 1

    print("OK: SpeakrTokens.kt matches Speakr web CSS (6 color schemes, Classic light/dark, 16 speaker colors).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
