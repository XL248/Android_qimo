# :data:bank —— 题库数据（老王）

**你只改这个目录。** 前端怎么显示、分数怎么算，都与你无关。

## 起点：现在里面有什么

```
data/bank/
├── src/main/assets/
│   ├── bank_manifest.json    空清单（版本 0.0-stub，四个数组都是空的）
│   ├── questions/read/       阅读题
│   ├── questions/listen/     听力题组
│   ├── dict/                 词典分片
│   └── audio/                音频
└── src/main/java/.../bank/
    ├── BankProvider.java        唯一出口（现在挂着 StubBankRepository）
    └── StubBankRepository.java  空实现，每个方法带 TODO
```

现在 `validate()` 返回 `ok=false`，占位页会显示「题库尚未接入」。这是对的。

## 你的作业范围

1. **定数据格式**：照 `docs/BANK_JSON_CONTRACT.md` 往 `assets/` 里填真题、音频、词典。字段名和目录结构照文档，改了契约就崩。
2. **写解析**：新建 `AssetBankRepository implements BankApi`，实现 `StubBankRepository` 里所有 TODO。
3. **换实现**：`BankProvider.get()` 里 `new StubBankRepository(...)` 改成你的类，删掉 stub。
4. **做校验**：`validate()` 要能真的查出问题——选项缺失、`correct_ans` 不是 A~D、序号断档、`sentence_ref` 越界、音频文件不存在、词典分片名和首字母不符。

## 三条硬约定

- **精听题必须用独立 qId**（例如 `L2024_12_C1_f1`，`sentence_ref` 指向句子序号）。若与整体听力共用 qId，两边共用一条答题记录，用户先做听力再练精听就永远加不到分。
- **`audio_files` 是全量白名单**，前端靠它判断音频存不存在。漏登记 = 播放静默失败。
- **`noCompress += ["mp3", "json"]`** 已经在 `build.gradle.kts` 里，别删，删了 `MediaPlayer` 打不开 assets。

## 交付标准

1. `./gradlew :data:bank:assembleDebug` 通过。
2. `BankProvider.get(ctx).validate().ok == true`，且各计数不为 0。
3. 词典能还原 `-s / -es / -ies / -ed / -ing`（`abandoned` → `abandon`）。
4. 不 import `cet4.store.*` 和 `cet4.feature.*`。

## 别做这些

- 别在 `readQuestions()` 里做主线程大 JSON 解析（几百 KB 会卡首帧）。
- 别改 `BankApi` 签名。
- 别把用户数据写进题库模块——那是老何的库。
