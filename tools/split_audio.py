#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
按句子时间轴切分整段音频，输出到 data/bank/src/main/assets/audio/<groupId>/。

为什么要有 sidecar
    docs/BANK_JSON_CONTRACT.md 里的句子只记 duration_ms，不记在整段音频里的起止位置；
    而切分必须知道起止。所以时间轴单独放在 tools/timeline/<groupId>.json，不进 assets。

规则
    1. 一句一个文件，s01.mp3、s02.mp3 …，序号等于句子号；
    2. 句首句尾各留余量（默认 150ms，契约要求 0.1~0.3 秒）；
    3. 起点不小于 0，终点不超过整段时长，越界自动钳制；
    4. 切完复核每段实际时长，偏差超过 300ms 的列出来，建议回听；
    5. 不改 JSON。切完请跑 validate_bank.py，它会用真实时长核对 duration_ms。

用法
    python tools/split_audio.py -g L2024_12_C1
    python tools/split_audio.py -g L2024_12_C1 --dry-run
    python tools/split_audio.py --all
    python tools/split_audio.py -g L2024_12_C1 --audio D:/素材/conv1.wav --overwrite

退出码
    0 成功
    1 有句子被跳过或时长偏差较大
    2 输入问题（缺 timeline、缺音频、缺题组 JSON）
    3 缺少 ffmpeg
"""

from __future__ import annotations

import argparse
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

DEFAULT_PAD_MS = 150
DEFAULT_BITRATE = "96k"
TOLERANCE_MS = 300
RE_DURATION = re.compile(r"Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)")


def resolve_tool(name: str, root: Path):
    exe = name + (".exe" if sys.platform.startswith("win") else "")
    for cand in (root / "tools" / "bin" / exe, root / "tools" / "bin" / name):
        if cand.exists():
            return str(cand)
    return shutil.which(name)


def probe_duration(ffmpeg: str, path: Path) -> float:
    r = subprocess.run(
        [ffmpeg, "-hide_banner", "-i", str(path)],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    m = RE_DURATION.search(r.stderr or "")
    if not m:
        return 0.0
    h, mi, se = m.groups()
    return int(h) * 3600 + int(mi) * 60 + float(se)


def process_group(root: Path, gid: str, args, ffmpeg: str) -> int:
    assets = root / "data" / "bank" / "src" / "main" / "assets"
    tl_file = root / "tools" / "timeline" / f"{gid}.json"
    if not tl_file.exists():
        print(f"[ERROR] 找不到时间轴 {tl_file}")
        print("        没有时间轴就无法切句；先用 tools/build_assets.py 从源数据生成")
        return 2

    adir = assets / "audio" / gid
    adir.mkdir(parents=True, exist_ok=True)
    src = Path(args.audio).resolve() if args.audio else adir / "full.mp3"
    if not src.exists():
        print(f"[ERROR] 找不到整段音频：{src}")
        return 2

    tl = json.loads(tl_file.read_text(encoding="utf-8"))
    sentences = tl.get("sentences") or []
    if not sentences:
        print(f"[ERROR] {gid} 的时间轴里没有句子")
        return 2

    duration = probe_duration(ffmpeg, src)
    if duration <= 0:
        print(f"[ERROR] 读取时长失败：{src}")
        return 2
    duration_ms = int(round(duration * 1000))

    declared = tl.get("duration_ms") or 0
    if declared and abs(declared - duration_ms) > 1500:
        print(f"[WARN] 时间轴按 {declared}ms 铺的，实际音频 {duration_ms}ms，差 {abs(declared-duration_ms)}ms")
        print("       很可能是另一版音频，切出来会错位，先核对再切")

    print(f"题组 {gid}：{len(sentences)} 句，源音频 {src.name}，时长 {duration_ms}ms，余量 {args.pad}ms")

    ok = skip = 0
    worst = []
    for s in sentences:
        no = s.get("no")
        st = s.get("start_ms")
        en = s.get("end_ms")
        if not isinstance(st, int) or not isinstance(en, int) or st >= en:
            print(f"  [SKIP] 第{no}句时间轴非法：{st} -> {en}")
            skip += 1
            continue

        cut_start = max(0, st - args.pad)
        cut_end = min(duration_ms, en + args.pad)
        if cut_end <= cut_start:
            print(f"  [SKIP] 第{no}句切分区间为空")
            skip += 1
            continue

        name = f"s{no:02d}.mp3"
        out = adir / name
        if out.exists() and not args.overwrite and not args.dry_run:
            print(f"  [SKIP] 第{no}句已存在 {name}（--overwrite 可覆盖）")
            skip += 1
            continue

        cmd = [
            ffmpeg, "-hide_banner", "-loglevel", "error", "-y",
            "-ss", f"{cut_start / 1000:.3f}",
            "-t", f"{(cut_end - cut_start) / 1000:.3f}",
            "-i", str(src),
            "-vn", "-map", "0:a:0",
            "-c:a", "libmp3lame", "-b:a", args.bitrate,
            "-ar", "44100",
            str(out),
        ]
        if args.dry_run:
            print(f"  [DRY] 第{no}句 {name}  {cut_start}-{cut_end}ms（{cut_end - cut_start}ms）")
            ok += 1
            continue

        r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if r.returncode != 0:
            print(f"  [FAIL] 第{no}句：{(r.stderr or '').strip()[:200]}")
            skip += 1
            continue

        real = int(round(probe_duration(ffmpeg, out) * 1000))
        expect = cut_end - cut_start
        if real == 0 or abs(real - expect) > TOLERANCE_MS:
            worst.append((no, name, expect, real))
            print(f"  [WARN] 第{no}句 {name} 期望 {expect}ms，实际 {real}ms")
        else:
            print(f"  [OK]   第{no}句 {name}  {real}ms")
        ok += 1

    print(f"\n完成：成功 {ok} 个，跳过/失败 {skip} 个")
    if worst:
        print("以下片段时长偏差较大，回听确认句首句尾是否完整：")
        for no, name, expect, real in worst:
            print(f"  第{no}句 {name}：期望 {expect}ms，实际 {real}ms")

    if not args.dry_run and skip == 0:
        print("下一步：python tools/validate_bank.py，确认 duration_ms 与真实音频一致")
    return 0 if skip == 0 and not worst else 1


def main(argv=None):
    ap = argparse.ArgumentParser(description="按时间轴切分听力音频")
    ap.add_argument("-g", "--group", action="append", default=[], help="题组编号，可重复")
    ap.add_argument("--all", action="store_true", help="处理 tools/timeline 下全部题组")
    ap.add_argument("--root", default=None)
    ap.add_argument("--audio", default=None, help="整段音频路径，默认 assets/audio/<groupId>/full.mp3")
    ap.add_argument("--pad", type=int, default=DEFAULT_PAD_MS, help="句首句尾余量（毫秒）")
    ap.add_argument("--bitrate", default=DEFAULT_BITRATE, help="输出码率")
    ap.add_argument("--overwrite", action="store_true", help="覆盖已存在的单句文件")
    ap.add_argument("--dry-run", action="store_true", help="只打印计划")
    args = ap.parse_args(argv)

    try:
        sys.stdout.reconfigure(encoding="utf-8")  # type: ignore[attr-defined]
    except Exception:
        pass

    root = Path(args.root).resolve() if args.root else Path(__file__).resolve().parents[1]
    timeline_dir = root / "tools" / "timeline"
    if args.all:
        groups = [p.stem for p in sorted(timeline_dir.glob("*.json"))]
    elif args.group:
        groups = list(args.group)
    else:
        print("请用 -g <groupId> 指定题组，或 --all 处理全部")
        return 2
    if not groups:
        print(f"[ERROR] {timeline_dir} 下没有时间轴文件")
        return 2

    ffmpeg = resolve_tool("ffmpeg", root)
    if not ffmpeg:
        print("[ERROR] 缺少 ffmpeg。安装方式：")
        print("          winget install --id Gyan.FFmpeg -e")
        print("          或把 ffmpeg.exe 放到 tools/bin/ 下")
        return 3

    rc = 0
    for gid in groups:
        rc = max(rc, process_group(root, gid, args, ffmpeg))
        print()
    return rc


if __name__ == "__main__":
    sys.exit(main())