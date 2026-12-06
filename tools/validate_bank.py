#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
题库自检（命令行版），口径与 BankApi.validate() 一致。

校验内容
    · bank_manifest.json：字段齐全、清单里的文件真实存在、音频白名单不重不漏
    · 听力题组：group_id 与文件名一致、type 合法、duration_ms 与真实音频时长相符、
                q_id 唯一、order_no 连续、选项与答案合法、答案区间不越界、
                sentence_ref 与句子双向一致、精听解析写明第几句
    · 句子：序号与 sNN.mp3 的 NN 一致、单句时长与真实文件相符、中英文非空
    · 阅读题：q_id 唯一、选项与答案合法、key_sentence 非空、短文 30~80 词
    · 词典：分片名与词首字母一致、释义非空

用法
    python tools/validate_bank.py
    python tools/validate_bank.py --no-audio    # 音频还没就位时跳过时长与存在性检查
    python tools/validate_bank.py --json out.json

退出码
    0 通过（可能仍有 WARN）
    1 有 ERROR
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

RE_DURATION = re.compile(r"Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)")
RE_SENTENCE_AUDIO = re.compile(r"^audio/([^/]+)/s(\d{2,})\.mp3$")
TOL_GROUP_MS = 500
TOL_SENTENCE_MS = 300


class Report:
    def __init__(self):
        self.errors = []
        self.warns = []

    def err(self, where, msg):
        self.errors.append((where, msg))

    def warn(self, where, msg):
        self.warns.append((where, msg))


def probe_ms(ffmpeg: str, path: Path) -> int:
    r = subprocess.run(
        [ffmpeg, "-hide_banner", "-i", str(path)],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    m = RE_DURATION.search(r.stderr or "")
    if not m:
        return 0
    h, mi, se = m.groups()
    return int(round((int(h) * 3600 + int(mi) * 60 + float(se)) * 1000))


def check_group(rep: Report, path: Path, assets: Path, audio_set: set, ffmpeg, check_audio: bool):
    name = path.stem
    try:
        g = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        rep.err(name, f"JSON 解析失败：第 {e.lineno} 行第 {e.colno} 列 {e.msg}")
        return 0, 0

    gid = g.get("group_id")
    if gid != name:
        rep.err(name, f"group_id({gid!r}) 与文件名不一致")

    gtype = g.get("type")
    if gtype not in (1, 2, 3):
        rep.err(name, f"type 必须是 1/2/3（1 新闻、2 长对话、3 篇章），实际 {gtype!r}")
    if not (g.get("source") or "").strip():
        rep.err(name, "source 为空，页面顶部出处条会空着")

    duration = g.get("duration_ms")
    if not isinstance(duration, int) or duration <= 0:
        rep.err(name, f"duration_ms 非法：{duration!r}")
        duration = 0

    audio_path = g.get("audio_path") or ""
    expect_full = f"audio/{gid}/full.mp3"
    if audio_path != expect_full:
        rep.err(name, f"audio_path 应为 {expect_full}，实际 {audio_path!r}")
    if check_audio:
        if audio_path not in audio_set:
            rep.err(name, f"整段音频不在 bank_manifest.audio_files：{audio_path}")
        elif duration:
            real = probe_ms(ffmpeg, assets / audio_path)
            if real and abs(real - duration) > TOL_GROUP_MS:
                rep.err(name, f"duration_ms={duration} 与真实音频 {real}ms 差 {abs(real-duration)}ms，进度条会跳")

    if not (g.get("script_en") or "").strip():
        rep.err(name, "script_en 为空，提交后无法展开原文")

    questions = g.get("questions") or []
    sentences = g.get("sentences") or []
    if not questions:
        rep.err(name, "questions 为空")
    if not sentences:
        rep.err(name, "sentences 为空，精听不可用")

    # 句子
    s_no = []
    for i, s in enumerate(sentences):
        tag = f"{name} 第{i+1}句"
        no = s.get("order_no")
        if not isinstance(no, int) or no <= 0:
            rep.err(tag, f"order_no 非法：{no!r}")
            continue
        s_no.append(no)
        m = RE_SENTENCE_AUDIO.match(s.get("audio_path") or "")
        if not m:
            rep.err(tag, f"audio_path 不符合 audio/<groupId>/sNN.mp3：{s.get('audio_path')!r}")
        else:
            if m.group(1) != gid:
                rep.err(tag, f"audio_path 的题组是 {m.group(1)}，应为 {gid}")
            if int(m.group(2)) != no:
                rep.err(tag, f"音频序号 {m.group(2)} 与 order_no {no} 不一致")
            if check_audio and s.get("audio_path") not in audio_set:
                rep.err(tag, f"单句音频不在白名单：{s.get('audio_path')}")
        d = s.get("duration_ms")
        if not isinstance(d, int) or d <= 0:
            rep.err(tag, f"duration_ms 非法：{d!r}")
        elif check_audio and s.get("audio_path") in audio_set:
            real = probe_ms(ffmpeg, assets / s["audio_path"])
            if real and abs(real - d) > TOL_SENTENCE_MS:
                rep.err(tag, f"duration_ms={d} 与真实音频 {real}ms 不一致")
        if not (s.get("en_text") or "").strip():
            rep.err(tag, "en_text 为空")
        if not (s.get("cn_text") or "").strip():
            rep.err(tag, "cn_text 为空，“译”按钮没内容")

    if s_no and s_no != list(range(1, len(s_no) + 1)):
        rep.err(name, f"句子序号应为 1..{len(s_no)} 连续，实际 {s_no}")

    # 题目
    q_ids = set()
    order = []
    max_sentence = len(sentences)
    for i, q in enumerate(questions):
        qid = q.get("q_id") or ""
        tag = f"{name} {qid or '第' + str(i+1) + '题'}"
        if not qid:
            rep.err(tag, "q_id 为空")
        elif qid in q_ids:
            rep.err(tag, f"q_id 重复：{qid}")
        else:
            q_ids.add(qid)
            if not qid.startswith(gid + "_"):
                rep.err(tag, f"q_id 建议以 {gid}_ 开头，避免跨题组撞号")
        no = q.get("order_no")
        if isinstance(no, int):
            order.append(no)
        else:
            rep.err(tag, f"order_no 非法：{no!r}")

        if not (q.get("question_en") or "").strip():
            rep.err(tag, "题干为空")
        for k in ("option_a", "option_b", "option_c", "option_d"):
            if not (q.get(k) or "").strip():
                rep.err(tag, f"{k} 为空")
        if (q.get("correct_ans") or "") not in ("A", "B", "C", "D"):
            rep.err(tag, f"correct_ans 必须是 A/B/C/D，实际 {q.get('correct_ans')!r}")
        if not (q.get("analysis") or "").strip():
            rep.err(tag, "解析为空")
        if not (q.get("question_en") or "").strip():
            rep.err(tag, "题干为空")

        st = q.get("audio_start_ms")
        en = q.get("audio_end_ms")
        if not isinstance(st, int) or not isinstance(en, int):
            rep.err(tag, "audio_start_ms / audio_end_ms 必须是整数")
        else:
            if en <= st:
                rep.err(tag, f"答案区间非法：{st}—{en}")
            if duration and (en > duration or st < 0):
                rep.err(tag, f"答案区间 {st}—{en} 超出总时长 {duration}")

        sref = q.get("sentence_ref")
        if not isinstance(sref, int) or sref < 0:
            rep.err(tag, f"sentence_ref 非法：{sref!r}")
        elif sref > 0:
            if sref > max_sentence:
                rep.err(tag, f"sentence_ref={sref} 越界，只有 {max_sentence} 句")
            else:
                sent = sentences[sref - 1]
                if sent.get("has_question") != 1:
                    rep.err(tag, f"sentence_ref={sref}，但第 {sref} 句 has_question 不是 1")
                if not re.search(r"_f\d+$", qid):
                    rep.warn(tag, "精听题 q_id 建议用 <groupId>_fN 形式，避免与整体题共用答题记录")
                if q.get("analysis") and f"第 {sref} 句" not in q["analysis"]:
                    rep.err(tag, f"精听解析未写明“答案对应第 {sref} 句音频”")

    if order and sorted(order) != list(range(1, len(order) + 1)):
        rep.err(name, f"题目 order_no 应为 1..{len(order)} 连续，实际 {sorted(order)}")

    # 双向：has_question=1 必须能找回题目
    for s in sentences:
        if s.get("has_question") == 1:
            no = s.get("order_no")
            if not any(q.get("sentence_ref") == no for q in questions):
                rep.err(f"{name} 第{no}句", "has_question=1 但没有题目指向它")

    return len(questions), len(sentences)


def check_read(rep: Report, path: Path):
    try:
        arr = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as e:
        rep.err(path.name, f"JSON 解析失败：第 {e.lineno} 行 {e.msg}")
        return 0
    if not isinstance(arr, list):
        rep.err(path.name, "顶层必须是数组")
        return 0
    ids = set()
    for i, q in enumerate(arr):
        qid = q.get("q_id") or ""
        tag = f"阅读 {qid or i+1}"
        if not qid:
            rep.err(tag, "q_id 为空")
        elif qid in ids:
            rep.err(tag, "q_id 重复")
        else:
            ids.add(qid)
        if (q.get("correct_ans") or "") not in ("A", "B", "C", "D"):
            rep.err(tag, f"correct_ans 非法：{q.get('correct_ans')!r}")
        for k in ("option_a", "option_b", "option_c", "option_d"):
            if not (q.get(k) or "").strip():
                rep.err(tag, f"{k} 为空")
        if not (q.get("question_en") or "").strip():
            rep.err(tag, "题干为空")
        if not (q.get("key_sentence") or "").strip():
            rep.err(tag, "key_sentence 为空，原文无法高亮")
        words = len(re.findall(r"[A-Za-z']+", q.get("article_en") or ""))
        if words < 30 or words > 80:
            rep.warn(tag, f"短文 {words} 词，契约建议 30~80 词")
        if not (q.get("article_cn") or "").strip():
            rep.warn(tag, "缺少中文译文")
        if not (q.get("source") or "").strip():
            rep.warn(tag, "缺少出处")
    return len(arr)


def check_dict(rep: Report, assets: Path):
    total = 0
    for c in range(ord("a"), ord("z") + 1):
        letter = chr(c)
        p = assets / "dict" / f"{letter}.json"
        if not p.exists():
            rep.err("词典", f"缺少分片 {letter}.json")
            continue
        try:
            data = json.loads(p.read_text(encoding="utf-8"))
        except json.JSONDecodeError as e:
            rep.err("词典", f"{letter}.json 解析失败：{e.msg}")
            continue
        if not isinstance(data, dict):
            rep.err("词典", f"{letter}.json 必须是 对象映射")
            continue
        for w, e in data.items():
            total += 1
            if not w or w[0] != letter:
                rep.err("词典", f"{letter}.json 里有不属于该字母的词：{w}")
            if not isinstance(e, dict):
                rep.err("词典", f"{w} 的值必须是对象")
                continue
            if not (e.get("meaning") or "").strip():
                rep.err("词典", f"{w} 缺 meaning")
            if not (e.get("phonetic") or "").strip():
                rep.warn("词典", f"{w} 缺音标")
            if not (e.get("pos") or "").strip():
                rep.warn("词典", f"{w} 缺词性")
    return total


def main(argv=None):
    ap = argparse.ArgumentParser(description="题库自检（契约口径）")
    ap.add_argument("--root", default=None)
    ap.add_argument("--no-audio", action="store_true", help="跳过音频存在性与时长一致性检查")
    ap.add_argument("--ffmpeg", default=None)
    ap.add_argument("--json", default=None, help="把报告写成 JSON")
    args = ap.parse_args(argv)

    try:
        sys.stdout.reconfigure(encoding="utf-8")  # type: ignore[attr-defined]
    except Exception:
        pass

    root = Path(args.root).resolve() if args.root else Path(__file__).resolve().parents[1]
    assets = root / "data" / "bank" / "src" / "main" / "assets"
    manifest_path = assets / "bank_manifest.json"
    if not manifest_path.exists():
        print(f"[ERROR] 找不到 {manifest_path}")
        return 1

    ffmpeg = args.ffmpeg or str(root / "tools" / "bin" / "ffmpeg.exe")
    check_audio = not args.no_audio
    if check_audio and not Path(ffmpeg).exists():
        print("[WARN] 没找到 ffmpeg，自动跳过音频时长校验")
        check_audio = False

    rep = Report()
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))

    print(f"题库版本：{manifest.get('version')}")
    print(f"资源目录：{assets}\n")

    for k in ("version", "read_files", "group_files", "dict_shards", "audio_files"):
        if k not in manifest:
            rep.err("bank_manifest", f"缺少字段 {k}")

    audio_files = manifest.get("audio_files") or []
    audio_set = set(audio_files)
    if len(audio_set) != len(audio_files):
        rep.err("bank_manifest", "audio_files 有重复项")
    if check_audio:
        actual = {p.relative_to(assets).as_posix() for p in (assets / "audio").rglob("*.mp3")}
        for miss in sorted(audio_set - actual):
            rep.err("bank_manifest", f"清单里有、目录里没有：{miss}")
        for extra in sorted(actual - audio_set):
            rep.err("bank_manifest", f"目录里有、清单没写（会静默播不出来）：{extra}")

    groups = manifest.get("group_files") or []
    total_q = total_s = 0
    for gf in groups:
        p = assets / gf
        if not p.exists():
            rep.err("bank_manifest", f"题组文件不存在：{gf}")
            continue
        q, s = check_group(rep, p, assets, audio_set, ffmpeg, check_audio)
        total_q += q
        total_s += s
        print(f"  {p.stem}: 题 {q} 道，句 {s} 句")

    total_r = 0
    for rf in manifest.get("read_files") or []:
        p = assets / rf
        if not p.exists():
            rep.err("bank_manifest", f"阅读文件不存在：{rf}")
            continue
        total_r += check_read(rep, p)
    print(f"  阅读题：{total_r} 道")

    total_d = check_dict(rep, assets)
    print(f"  词典：{total_d} 词\n")

    for where, msg in rep.errors:
        print(f"[ERROR] {where}：{msg}")
    for where, msg in rep.warns:
        print(f"[ WARN] {where}：{msg}")

    print("\n" + "=" * 60)
    print(f"汇总：ERROR {len(rep.errors)} 条，WARN {len(rep.warns)} 条")
    print(f"      阅读 {total_r} 题 / 听力 {len(groups)} 组 / 听力小题 {total_q} / 精听句 {total_s} / 词典 {total_d} 词")

    if args.json:
        Path(args.json).write_text(json.dumps({
            "ok": not rep.errors,
            "version": manifest.get("version"),
            "readCount": total_r,
            "groupCount": len(groups),
            "listenQuestionCount": total_q,
            "sentenceCount": total_s,
            "dictWordCount": total_d,
            "errors": [f"{w}：{m}" for w, m in rep.errors],
            "warns": [f"{w}：{m}" for w, m in rep.warns],
        }, ensure_ascii=False, indent=2), encoding="utf-8")

    if rep.errors:
        print("结论：不通过，先修 ERROR")
        return 1
    print("结论：通过（BankReport.ok 应为 true）")
    return 0


if __name__ == "__main__":
    sys.exit(main())