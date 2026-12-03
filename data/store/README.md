# :data:store —— 判分与存储（老何）

**你只改这个目录。** 题目从哪来、界面长什么样，都与你无关。

## 起点：现在里面有什么

```
data/store/
├── src/main/java/.../store/
│   ├── StoreProvider.java        唯一出口（现在挂着 StubStoreRepository）
│   ├── StoreDatabase.java        五张表已经建好，可以直接用
│   ├── PasswordHasher.java       加盐哈希工具（可用可改）
│   └── StubStoreRepository.java  空实现，每个方法带 TODO
```

现在注册/登录会抛 `ContractException(INTERNAL, "存储模块待实现：…")`，前端会弹提示，不崩。

## 你的作业范围

1. **实现 `StoreApi`**：新建 `SqliteStoreRepository implements StoreApi`，把 stub 里的 TODO 全部做掉。
2. **判分**：只比选项标号（`"B".equalsIgnoreCase(ans)`），不模糊匹配。
3. **积分**：全部引用 `contract.Policy` 的常量，规则是首次答对 阅读 +2 / 听力 +3 / 精听 +4、错题订正 +1、重复答对 0、答错 0。
4. **事务**：`submitListenBatch` 整组一个事务，4 题要么全加要么全不加。
5. **换实现**：`StoreProvider.get()` 改 new 你的类，删掉 stub。

## 表已经有了

`StoreDatabase` 里五张表：`tb_user` / `tb_answer_record` / `tb_score_record` / `tb_error_record` / `tb_progress`，字段含义看 `docs/DB_SCHEMA.md`。要加列就改这里并升 `DB_VERSION`。

## 坑（提前说，省得你 debug）

1. **不要用 UPSERT**：Android 7 的 SQLite 是 3.9，`ON CONFLICT DO UPDATE` 直接语法错误。进度表用 `insertWithOnConflict(..., CONFLICT_REPLACE)`。
2. **事务里不要读 assets、不要解析 JSON、不要 sleep**。
3. **「今日」用本地零点**（`Calendar`），不要用 UTC，否则早八点的数据会算到昨天。
4. **统计用内存聚合**，别再加一张汇总表——和流水对不上时你会想哭。
5. 积分变动后，`DefaultStudyFacade` 的 `cached` 会被清掉，所以 `profile()` 必须返回**最新**总分。

## 交付标准

1. `./gradlew :data:store:assembleDebug` 通过。
2. 注册 → 答对 +2 → 同题再答对 +0 → 答错进错题 → 订正 +1，这条链路分数对得上。
3. 整组听力中途异常时，用户总分不变（事务回滚）。
4. 不 import `cet4.bank.*` 和 `cet4.feature.*`。

## 别做这些

- 别改 `StoreApi` 签名。
- 别在 `StoreApi` 里塞 UI 提示文案（要抛就抛 `ContractException` 带 code）。
- 别把题库内容复制进数据库——题库是只读的。
