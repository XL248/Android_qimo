# :data:bank —— 题库数据（老王）

**你只改这个目录。** 前端怎么显示、分数怎么算，都与你无关。

## 现在是什么状态

**已经实现并跑通。** `assets/` 里是完整的一套示例语料，`AssetBankRepository` 负责解析与校验。

```
data/bank/
├── src/main/assets/
│   ├── bank_manifest.json    清单（版本 2026.12.06）
│   ├── questions/read/       阅读题（read.json，4 篇）
│   ├── questions/listen/     听力题组（N1 新闻 / C1 长对话 / P1 篇章）
│   ├── dict/                 词典分片（a~z，293 词）
│   └── audio/                整段音频 + 逐句切片（TTS 合成）
├── src/main/java/.../bank/
│   ├── BankProvider.java        唯一出口（单例）
│   └── AssetBankRepository.java 解析、缓存、查词、校验
└── build.gradle.kts             含 noCompress（mp3/json 不能压缩，否则 MediaPlayer 读不到）
```

`validate()` 现在返回 `ok=true`，首页底部会显示「题库 2026.12.06 · 阅读 4 篇 · 听力 3 组 · 精听 18 句 · 词典 293 词」。

## 数据怎么放

严格照 `docs/BANK_JSON_CONTRACT.md`：

1. **阅读**：`questions/read/read.json`，每篇 30~80 词，`correct_ans` 只能是 A~D。
2. **听力**：`questions/listen/<GROUP_ID>.json`，`type` 1=新闻 2=长对话 3=篇章。
   题组里 `questions` 数组同时装两类题：
   - `sentence_ref = 0` → 整体听力题（`listenQuestions()` 返回这些）
   - `sentence_ref = N` → 精听题，对应第 N 句（`fineQuestionOf(groupId, N)` 返回它）
   精听题 `q_id` 约定带 `_f` 后缀，与整体听力题区分。
3. **句子**：`sentences` 数组逐句给 `audio_path`、`duration_ms`、`en`、`cn`。
4. **词典**：`dict/<首字母>.json`，文件名必须与词的首字母一致，否则校验不过。
5. **音频**：放进 `audio/`，路径写进 `bank_manifest.json` 的 `audio_files`。

## 校验会查什么

`AssetBankRepository.validate()` 会跑这些检查，任何一条不过就 `ok=false` 并把原因放进 `problems`：

- 清单里列的文件是否都存在
- 阅读篇数、题组数、句子数是否与清单一致
- 每题 `correct_ans` 是否在 A~D 内、四个选项是否齐全
- 听力题 `sentence_ref` 是否越界（超过该组 `sentenceCount`）
- 音频文件是否真实存在
- 词典分片名与词条首字母是否匹配

改完题库跑一次 App，首页底部就是校验结果——不用进代码。

## 换真题怎么做

1. 按契约把真题 JSON 放进 `questions/`，音频放进 `audio/`。
2. 更新 `bank_manifest.json`（文件名、版本号、数量）。
3. 跑 `./gradlew :app:installDebug`，看首页底部的题库状态行是否 `ok=true`。

## 三条硬约定

1. **不改 `BankApi` 的签名**。它被 `StudyFacade` 和前端共用，改了整包编译不过。
2. **不 import `cet4.store.*` 或 `cet4.feature.*`**。题库只知道自己。
3. **不加第三方 JSON 库**。现在用的是 `org.json`（Android 自带），解析逻辑在 `AssetBankRepository` 里。

## 自己验证

```bash
./gradlew :data:bank:assembleDebug     # 只编这个模块
./gradlew :app:installDebug            # 装机看真实效果
```

`tools/` 下是数据生产脚本（切音频、生成 TTS、校验 JSON），换真题时可以参考，不参与构建。
