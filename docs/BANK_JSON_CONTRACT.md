# 题库数据契约（老王负责）

> 目录：`data/bank/src/main/assets/`。改这里的文件**不需要动 Java 代码**，只要清单对得上就能跑。

## 1. 目录结构

```
assets/
├── bank_manifest.json          总清单（版本 + 各文件列表）
├── questions/
│   ├── read/read.json          阅读题
│   └── listen/L2024_12_C1.json 听力题组（一组一个文件）
├── dict/
│   ├── a.json ... z.json       词典分片（按首字母）
└── audio/
    └── L2024_12_C1/
        ├── full.mp3            整段音频
        ├── s01.mp3 ... s08.mp3 逐句音频
```

## 2. bank_manifest.json

```json
{
  "version": "2026.12.01",
  "read_files": ["questions/read/read.json"],
  "group_files": ["questions/listen/L2024_12_C1.json"],
  "dict_shards": ["a","b","c", "...", "y"],
  "audio_files": ["audio/L2024_12_C1/full.mp3", "audio/L2024_12_C1/s01.mp3"]
}
```

- `dict_shards` 只写字母，代码自动拼 `dict/<字母>.json`
- `audio_files` 用来给 `hasAudio()` 做白名单，**漏写会导致播放静默失败**

## 3. 阅读题 read.json

```json
[
  {
    "q_id": "read_2024_12_003",
    "source": "2024年12月 第一套 Passage One",
    "article_en": "……30~80 词的英文段落……",
    "article_cn": "……对应中文……",
    "question_en": "What does the author suggest?",
    "option_a": "……", "option_b": "……", "option_c": "……", "option_d": "……",
    "correct_ans": "B",
    "analysis": "解析文字",
    "key_sentence": "原文里能定位答案的那一句"
  }
]
```

## 4. 听力题组 L2024_12_C1.json

```json
{
  "group_id": "L2024_12_C1",
  "type": 1,
  "source": "2024年12月 第一套 Conversation One",
  "audio_path": "audio/L2024_12_C1/full.mp3",
  "duration_ms": 74004,
  "script_en": "整段听力原文（句子用 \\n 或空格分隔）",
  "script_cn": "整段中文",
  "questions": [
    {
      "q_id": "L2024_12_C1_Q1",
      "order_no": 1,
      "question_en": "……",
      "option_a": "……", "option_b": "……", "option_c": "……", "option_d": "……",
      "correct_ans": "A",
      "analysis": "……",
      "audio_start_ms": 0,
      "audio_end_ms": 12000,
      "sentence_ref": 2
    }
  ],
  "sentences": [
    {
      "order_no": 1,
      "audio_path": "audio/L2024_12_C1/s01.mp3",
      "duration_ms": 8104,
      "en_text": "……",
      "cn_text": "……",
      "has_question": 0
    }
  ]
}
```

`type`：1=长对话 2=短文听写。
`sentence_ref`：这道题的答案落在第几句音频上（1 起），精听页首行提示就用它。

## 5. 词典 a.json

```json
{
  "abandon": { "phonetic": "/əˈbændən/", "pos": "v.", "meaning": "放弃；抛弃" }
}
```

键是小写词形。`lookupWord` 会自动尝试去 `-s / -es / -ies / -ed / -ing` 变形。

## 6. 音频要求

- **格式**：MP3（MPEG1 Layer3，44.1kHz 或 48kHz 均可）
- **命名**：`audio/<group_id>/full.mp3` + `audio/<group_id>/s01.mp3 …`
- **时长**：`duration_ms` 必须和真实时长一致，否则进度条会跳
- **占位**：现在 `assets/` 里是自造的示例语料（TTS 合成），能被 `MediaPlayer` 播放、时长与 `duration_ms` 一致；换真题时同名替换即可
- `data/bank/build.gradle.kts` 已开 `noCompress += ["mp3","json"]`，否则 assets 会被压缩导致播放失败

## 7. 自检

```java
BankReport r = BankProvider.get(ctx).validate();
// r.ok / r.problems / r.readCount / r.groupCount / r.listenQuestionCount / r.sentenceCount / r.dictWordCount
```

`app/src/androidTest/.../SkeletonSmokeTest.java` 里有一条 `bankReadPathDoesNotCrash`，
题库接好之后它会自动变成「`report.ok == true`」的断言——把那行 `assertFalse` 改成 `assertTrue` 即可。
