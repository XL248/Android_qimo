#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
按 docs/BANK_JSON_CONTRACT.md 生成 data/bank/src/main/assets 全部数据。

做四件事
    1. questions/listen/<groupId>.json   从 tools/legacy 的旧格式题组转换（平铺单文件、snake_case）
    2. questions/read/read.json          阅读题（内容写在脚本里，方便重复生成）
    3. dict/a.json … z.json              词典分片，对象映射 {词: {phonetic, pos, meaning}}
    4. bank_manifest.json                总清单，audio_files 是播放白名单，必须全列

另外把每句在整段音频中的起止毫秒写到 tools/timeline/<groupId>.json，
供 split_audio.py 切分使用——契约里的句子没有起止时间，这是工具侧的 sidecar，不进 assets。

用法
    python tools/build_assets.py
    python tools/build_assets.py --ffmpeg tools/bin/ffmpeg.exe
"""

from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

RE_DURATION = re.compile(r"Duration:\s*(\d+):(\d+):(\d+(?:\.\d+)?)")

# 旧题组 → 契约题组。type 按 ListenGroup.typeName()：1 新闻、2 长对话、3 篇章。
GROUP_SPECS = [
    {
        "legacy": "DEMO-N1-01.json",
        "group_id": "L2024_12_N1",
        "type": 1,
        "source": "2024年12月 第一套 News Report One（示例语料，TTS 合成）",
    },
    {
        "legacy": "DEMO-C1-01.json",
        "group_id": "L2024_12_C1",
        "type": 2,
        "source": "2024年12月 第一套 Conversation One（示例语料，TTS 合成）",
    },
    {
        "legacy": "DEMO-P1-01.json",
        "group_id": "L2024_12_P1",
        "type": 3,
        "source": "2024年12月 第一套 Passage One（示例语料，TTS 合成）",
    },
]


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


def build_group(spec, legacy_dir: Path, assets: Path, timeline_dir: Path, ffmpeg: str):
    gid = spec["group_id"]
    src = json.loads((legacy_dir / spec["legacy"]).read_text(encoding="utf-8"))

    audio_dir = assets / "audio" / gid
    full = audio_dir / "full.mp3"
    if not full.exists():
        raise SystemExit(f"[ERROR] 缺整段音频：{full}")
    duration_ms = probe_ms(ffmpeg, full)
    if duration_ms <= 0:
        raise SystemExit(f"[ERROR] 读不出时长：{full}")

    # 句子：旧格式带 startMs/endMs；契约只要 duration_ms，所以这里按实际文件读
    sentences = []
    timeline = {}
    for s in src["sentences"]:
        no = s["no"]
        f = audio_dir / f"s{no:02d}.mp3"
        if not f.exists():
            raise SystemExit(f"[ERROR] 缺单句音频：{f}")
        d = probe_ms(ffmpeg, f)
        if d <= 0:
            raise SystemExit(f"[ERROR] 读不出单句时长：{f}")
        timeline[no] = {"start_ms": s["startMs"], "end_ms": s["endMs"], "duration_ms": d}
        sentences.append({
            "order_no": no,
            "audio_path": f"audio/{gid}/s{no:02d}.mp3",
            "duration_ms": d,
            "en_text": s["text"],
            "cn_text": s["zh"],
            "has_question": 0,
        })

    # 题目：整体题 <gid>_Q<n>，精听题 <gid>_f<n>（必须独立 qId，否则与整体题共用答题记录）
    questions = []
    qn = 0
    fn = 0
    intensive_of = {}
    for q in src["questions"]:
        opts = {o["key"].upper(): o["text"] for o in q["options"]}
        if q["mode"] == "intensive":
            fn += 1
            sno = q["sentenceNo"]
            qid = f"{gid}_f{fn}"
            t = timeline.get(sno) or {}
            start, end = t.get("start_ms", 0), t.get("end_ms", 0)
            intensive_of[sno] = qid
        else:
            qn += 1
            qid = f"{gid}_Q{qn}"
            clip = q.get("clip") or {}
            start, end = clip.get("startMs", 0), clip.get("endMs", 0)

        questions.append({
            "q_id": qid,
            "order_no": qn + fn,
            "question_en": q["stem"],
            "option_a": opts.get("A", ""),
            "option_b": opts.get("B", ""),
            "option_c": opts.get("C", ""),
            "option_d": opts.get("D", ""),
            "correct_ans": q["answer"].upper(),
            "analysis": q["analysis"],
            "audio_start_ms": start,
            "audio_end_ms": end,
            "sentence_ref": q["sentenceNo"] if q["mode"] == "intensive" else 0,
        })

    for s in sentences:
        if s["order_no"] in intensive_of:
            s["has_question"] = 1

    payload = {
        "group_id": gid,
        "type": spec["type"],
        "source": spec["source"],
        "audio_path": f"audio/{gid}/full.mp3",
        "duration_ms": duration_ms,
        "script_en": src["transcript"]["en"],
        "script_cn": src["transcript"]["zh"],
        "questions": questions,
        "sentences": sentences,
    }

    out = assets / "questions" / "listen" / f"{gid}.json"
    out.write_text(json.dumps(payload, ensure_ascii=False, indent=2), encoding="utf-8")

    tl = {
        "group_id": gid,
        "duration_ms": duration_ms,
        "sentences": [
            {"no": k, "start_ms": v["start_ms"], "end_ms": v["end_ms"]} for k, v in sorted(timeline.items())
        ],
    }
    (timeline_dir / f"{gid}.json").write_text(json.dumps(tl, ensure_ascii=False, indent=2), encoding="utf-8")

    print(f"  {gid}: type={spec['type']} 句 {len(sentences)} 题 {len(questions)} 时长 {duration_ms}ms → {out.name}")
    return gid, duration_ms


def dict_shards(assets: Path):
    """词典：{"词": {"phonetic","pos","meaning"}}，26 片，空片写 {}。"""
    csv_path = Path(__file__).resolve().parents[1] / "tools" / "dict_src" / "wordlist.csv"
    rows = []
    if csv_path.exists():
        import csv as _csv
        with csv_path.open("r", encoding="utf-8-sig", newline="") as f:
            rows = list(_csv.DictReader(f))

    buckets = {chr(c): {} for c in range(ord("a"), ord("z") + 1)}
    for r in rows:
        w = (r.get("word") or "").strip().lower()
        if not w or not w[0].isalpha():
            continue
        ph = (r.get("phonetic") or "").strip()
        if ph and not (ph.startswith("/") and ph.endswith("/")):
            ph = "/" + ph.strip("/") + "/"
        buckets[w[0]][w] = {
            "phonetic": ph,
            "pos": (r.get("pos") or "").strip(),
            "meaning": (r.get("translation") or "").strip(),
        }

    total = 0
    for letter, entries in buckets.items():
        (assets / "dict" / f"{letter}.json").write_text(
            json.dumps(entries, ensure_ascii=False, indent=1), encoding="utf-8")
        total += len(entries)
    print(f"  词典：26 个分片，共 {total} 词")
    return list(buckets.keys()), total


# ---------------- 阅读题（示例语料，替换真题时只改这里） ----------------
READ_QUESTIONS = [
    {
        "q_id": "read_2024_12_001",
        "source": "2024年12月 第一套 Passage One（示例语料）",
        "article_en": "The university has placed two hundred shared bikes around the campus this term. Students unlock a bike with the campus card and pay only one yuan per hour. The service is meant to shorten the walk between the dormitory area and the teaching buildings, which takes about twenty minutes on foot.",
        "article_cn": "学校本学期在校园内投放了两百辆共享单车。学生用校园卡解锁，每小时只需一元。这项服务是为了缩短宿舍区与教学楼之间的步行距离，那段路步行大约需要二十分钟。",
        "question_en": "What is the main purpose of the shared bikes on campus?",
        "option_a": "To replace the campus bus service.",
        "option_b": "To cut the walking time between dorms and classrooms.",
        "option_c": "To earn money for the university.",
        "option_d": "To encourage students to do exercise.",
        "correct_ans": "B",
        "analysis": "第二句之后的 The service is meant to shorten the walk between the dormitory area and the teaching buildings 直接说明目的，选 B。A 未提公交；C 一元每小时只是维持成本；D 属于常见联想，原文没有。",
        "key_sentence": "The service is meant to shorten the walk between the dormitory area and the teaching buildings",
    },
    {
        "q_id": "read_2024_12_002",
        "source": "2024年12月 第一套 Passage Two（示例语料）",
        "article_en": "A survey of eight hundred freshmen found that those who slept less than six hours before an exam scored about ten percent lower than those who slept seven to eight hours. The researchers suggest that students stop reviewing new material after midnight and go over what they already know in the morning.",
        "article_cn": "一项针对八百名大一学生的调查发现，考前睡眠不足六小时的学生，成绩比睡七到八小时的学生低约百分之十。研究者建议学生不要在午夜之后复习新内容，而是在早上回顾已经掌握的部分。",
        "question_en": "What do the researchers advise students to do before an exam?",
        "option_a": "Review new material late at night.",
        "option_b": "Sleep less and study more.",
        "option_c": "Go over known material in the morning.",
        "option_d": "Take the exam without any review.",
        "correct_ans": "C",
        "analysis": "末句 suggest that students stop reviewing new material after midnight and go over what they already know in the morning，选 C。A 与建议正好相反；B 与调查结论相反；D 过度推断。",
        "key_sentence": "go over what they already know in the morning",
    },
    {
        "q_id": "read_2024_12_003",
        "source": "2024年12月 第二套 Passage One（示例语料）",
        "article_en": "More companies now let employees work from home two days a week. A study of thirty firms shows that output did not fall, but new staff reported feeling isolated because they missed informal conversations in the office. Some managers now hold a short online meeting every morning to keep the team connected.",
        "article_cn": "越来越多公司允许员工每周有两天在家办公。一项针对三十家公司的研究显示，产出并未下降，但新员工反映感到孤立，因为他们错过了办公室里非正式的交流。一些管理者现在每天早上开一次简短的线上会议来保持团队联系。",
        "question_en": "What problem did new staff report about working from home?",
        "option_a": "Their output dropped sharply.",
        "option_b": "They felt isolated from colleagues.",
        "option_c": "They had too many online meetings.",
        "option_d": "They could not finish their tasks.",
        "correct_ans": "B",
        "analysis": "new staff reported feeling isolated because they missed informal conversations，选 B。A 与 output did not fall 相反；C 的线上会议是管理者的应对措施，不是员工反映的问题；D 原文未提。",
        "key_sentence": "new staff reported feeling isolated",
    },
    {
        "q_id": "read_2024_12_004",
        "source": "2024年12月 第二套 Passage Two（示例语料）",
        "article_en": "About one third of the food in the school dining hall is thrown away each day. Since last month, students who finish their plate can scan a code and get a small discount on the next meal. The dining hall says the amount of waste has dropped by nearly half in four weeks.",
        "article_cn": "学校食堂每天约有三分之一的食物被倒掉。从上个月起，吃完盘中食物的学生可以扫码，在下一次用餐时获得小额折扣。食堂表示，四周内浪费量下降了近一半。",
        "question_en": "How does the dining hall reduce food waste?",
        "option_a": "By serving smaller portions only.",
        "option_b": "By raising the price of meals.",
        "option_c": "By giving a discount to students who clean their plates.",
        "option_d": "By closing earlier in the evening.",
        "correct_ans": "C",
        "analysis": "students who finish their plate can scan a code and get a small discount，选 C。A、B、D 都是常见的减少浪费手段，但本段没有出现。",
        "key_sentence": "students who finish their plate can scan a code and get a small discount",
    },
]


def main(argv=None):
    ap = argparse.ArgumentParser(description="生成 data/bank assets")
    ap.add_argument("--root", default=None)
    ap.add_argument("--ffmpeg", default=None)
    args = ap.parse_args(argv)

    try:
        sys.stdout.reconfigure(encoding="utf-8")  # type: ignore[attr-defined]
    except Exception:
        pass

    root = Path(args.root).resolve() if args.root else Path(__file__).resolve().parents[1]
    assets = root / "data" / "bank" / "src" / "main" / "assets"
    legacy = root / "tools" / "legacy"
    timeline_dir = root / "tools" / "timeline"
    ffmpeg = args.ffmpeg or str(root / "tools" / "bin" / "ffmpeg.exe")
    if not Path(ffmpeg).exists():
        raise SystemExit(f"[ERROR] 找不到 ffmpeg：{ffmpeg}")

    for d in (assets / "questions" / "listen", assets / "questions" / "read",
              assets / "dict", timeline_dir):
        d.mkdir(parents=True, exist_ok=True)

    print("听力题组：")
    groups = []
    for spec in GROUP_SPECS:
        gid, dur = build_group(spec, legacy, assets, timeline_dir, ffmpeg)
        groups.append((gid, dur))

    (assets / "questions" / "read" / "read.json").write_text(
        json.dumps(READ_QUESTIONS, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"  阅读：{len(READ_QUESTIONS)} 题 → questions/read/read.json")

    shards, dict_total = dict_shards(assets)

    audio_files = sorted(
        p.relative_to(assets).as_posix()
        for p in (assets / "audio").rglob("*.mp3")
    )
    manifest = {
        "version": "2026.12.06",
        "read_files": ["questions/read/read.json"],
        "group_files": [f"questions/listen/{g}.json" for g, _ in groups],
        "dict_shards": shards,
        "audio_files": audio_files,
    }
    (assets / "bank_manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"  清单：{len(manifest['group_files'])} 组 / {len(audio_files)} 个音频 / {len(shards)} 个词典分片")
    print(f"\n完成 → {assets}")
    return 0


if __name__ == "__main__":
    sys.exit(main())