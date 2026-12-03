# 数据库结构（老何负责）

库名 `cet4_study.db`，版本 1，文件在 `data/store/.../StoreDatabase.java`。
**升级只改这个文件**：加表/加列时把版本号 +1，在 `onUpgrade` 里写迁移。

## tb_user

| 列 | 类型 | 说明 |
| --- | --- | --- |
| user_id | INTEGER PK AUTOINCREMENT | |
| username | TEXT NOT NULL UNIQUE | 登录名，`trim` 后须匹配 `^[A-Za-z0-9]{4,20}$` |
| nickname | TEXT NOT NULL | 显示名，默认同 username |
| password_hash | TEXT NOT NULL | 哈希 hex（64 字符），SHA-256 + 盐 + 2000 轮 |
| salt | TEXT NOT NULL | **单独一列**存 16 字节随机盐的 hex（32 字符） |
| total_score | INTEGER NOT NULL DEFAULT 0 | 累计积分 |
| level | INTEGER NOT NULL DEFAULT 0 | 0/1/2，由 `Policy.levelCode()` 推导后冗余存 |
| created_at | INTEGER NOT NULL | 毫秒时间戳 |

> `password_hash` 与 `salt` 是**两列分开存**，不是 `"salt:hash"` 拼一个字段。登录时按 `username` 查到盐和哈希各算各的，不用 split 字符串。
> （本文档早期写的是 `salt:hash`，属于设想阶段口径，以实现为准。）

## tb_answer_record

| 列 | 说明 |
| --- | --- |
| id | PK |
| user_id / q_id / module | 谁、哪题、哪个模块 |
| group_id | 听力/精听所属题组；阅读题为 NULL |
| user_answer | 用户答案，已归一化（trim + 大写）；未作答存空串 |
| is_correct | 0/1 |
| answered_at | 毫秒（**列名是 `answered_at`，与 tb_score_record 的 `created_at` 不同名**） |

索引：`idx_answer_user(user_id, module)`、`idx_answer_user_q(user_id, q_id)`。

> **这张表没有唯一约束。** 同题做 5 次就是 5 行，「这题以前对过没有」靠在 `settle()` 里
> `SELECT COUNT(*) FROM tb_answer_record WHERE user_id=? AND q_id=? AND is_correct=1` 判断，
> 而不是靠 `UNIQUE(user_id, q_id)` 挡住写入。**不要给它加唯一约束**，加了第二次做同一题会直接抛约束异常。

## tb_score_record

积分流水，`delta` 就是这次加的分，`reason` 取值见 `Policy`：

| reason | delta | 何时写 |
| --- | --- | --- |
| `first_correct` | +2/+3/+4（按模块） | 该题历史第一次答对 |
| `fix_correct` | +1 | 该题在错题本里且从未拿过订正分 |
| `wrong` | 0 | 答错 |
| `repeat_correct` | 0 | 答对但不是第一次；当前实现里也用作「不加分」的占位 reason（含答错、过渡句） |

列：`id` / `user_id` / `module` / `q_id` / `delta` / `reason` / `balance_after`（本次变动后的总分快照）/ `created_at`。
索引：`idx_score_user(user_id)`。

**对账公式**：任一时刻 `tb_user.total_score == SUM(tb_score_record.delta)`。`balance_after` 就是为了对账时能逐个核。

## tb_error_record

| 列 | 说明 |
| --- | --- |
| user_id / q_id / module / group_id | 哪个用户、哪题、哪个模块、哪组 |
| question_stem / source | 冗余存题干和来源，错题本不用再查题库 |
| wrong_answer / correct_answer | 标号，wrong_answer 记最近一次错答 |
| wrong_times | 错了几次（REPLACE 不会自动累加，实现里先 SELECT 旧值再 +1） |
| status | 0=未订正 1=已订正 |
| last_time | 最近一次答错时间 |

唯一约束：`UNIQUE(user_id, q_id)`——**这张表确实有**，靠 `insertWithOnConflict(CONFLICT_REPLACE)` 实现一题一条。
索引：`idx_error_user(user_id, module)`。

`errors()` 只返回 `status = 0` 的条目，所以答对之后自动从错题本消失。`clearErrors()` 是**物理删除**，不是标记。

## tb_progress

| 列 | 说明 |
| --- | --- |
| user_id / group_id | 复合唯一 `UNIQUE(user_id, group_id)` |
| module | 1/2/3 |
| current_index | 看到第几题/第几句 |
| played_ms | 播放位置 |
| saved_at | 保存时间 |

写法用 `insertWithOnConflict(..., CONFLICT_REPLACE)`——**不能用 UPSERT**，Android 7 的 SQLite 是 3.9，不认 `ON CONFLICT DO UPDATE`。

## 事务边界

- `submitRead` / `submitFine`：单条结算，`beginTransaction` 包住「判分 → 写 answer_record → 写 score_record → 更新 user → 错题增删」。
  `submitFine` 里写 progress 也在同一个事务内。
- `submitListenBatch`：**整组一个事务**，N 道题要么全落库要么全回滚。中途任何一题抛异常，`total_score` 不会只加一半。
  （题数按传入的 `questions` 列表长度走，不写死 4 道。）
- `resetLearningData`：也包在事务里，删四张表的本用户数据 + 总分归零。
- 事务里绝不做耗时 IO（不读 assets、不解析 JSON）。

## 迁移约定

`onUpgrade` 现在是「DROP 全部 + onCreate」，属于课程阶段的粗暴策略：改表就清数据，不会残留脏结构。
代价是**升版本号等于清空所有用户数据**，答辩被问到要能讲清楚这是权衡不是疏漏。

**发版前必须换掉**，改成按版本号增量迁移，否则用户积分和错题会没：

```java
public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
    if (oldV < 2) { db.execSQL("ALTER TABLE tb_user ADD COLUMN xxx TEXT"); }
    // 每加一版补一段，不要回头改历史分支
}
```

## 参考实现

字段含义与写法细节见 `data/store/docs/STORE_HANDOVER.md`（老何的交接文档），
表结构以 `data/store/.../StoreDatabase.java` 的 DDL 为准。
