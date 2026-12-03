# 数据库结构（老何负责）

库名 `cet4_study.db`，版本 1，文件在 `data/store/.../StoreDatabase.java`。
**升级只改这个文件**：加表/加列时把版本号 +1，在 `onUpgrade` 里写迁移。

## tb_user

| 列 | 类型 | 说明 |
| --- | --- | --- |
| user_id | INTEGER PK AUTOINCREMENT | |
| username | TEXT NOT NULL UNIQUE | 登录名 |
| nickname | TEXT | 显示名，默认同 username |
| password_hash | TEXT NOT NULL | `salt:hash`，SHA-256+盐+2000 轮 |
| total_score | INTEGER NOT NULL DEFAULT 0 | 累计积分 |
| level | INTEGER NOT NULL DEFAULT 0 | 0/1/2 |
| created_at | INTEGER NOT NULL | 毫秒时间戳 |

## tb_answer_record

| 列 | 说明 |
| --- | --- |
| id | PK |
| user_id / q_id / module | 谁、哪题、哪个模块 |
| user_answer / correct_answer | 都存选项标号 A-D |
| is_correct | 0/1 |
| created_at | 毫秒 |

唯一约束：`UNIQUE(user_id, q_id)` → 「这题以前对过没有」用它判断，重复答对加 0 分。

## tb_score_record

积分流水，`delta` 就是这次加的分，`reason` 取值见 `Policy`：

| reason | delta |
| --- | --- |
| `first_correct` | +2/+3/+4（按模块） |
| `fix_correct` | +1 |
| `wrong` | 0 |
| `repeat_correct` | 0 |

## tb_error_record

| 列 | 说明 |
| --- | --- |
| user_id / q_id / module / group_id | 哪个用户、哪题、哪个模块、哪组 |
| question_stem / source | 冗余存题干和来源，错题本不用再查题库 |
| wrong_answer / correct_answer | 标号 |
| wrong_times | 错了几次 |
| status | 0=未订正 1=已订正 |
| last_time | 最近一次答错时间 |

唯一约束：`UNIQUE(user_id, q_id)`。

## tb_progress

| 列 | 说明 |
| --- | --- |
| user_id / group_id | 复合唯一 |
| module | 1/2/3 |
| current_index | 看到第几题/第几句 |
| played_ms | 播放位置 |
| saved_at | 保存时间 |

写法用 `insertWithOnConflict(..., CONFLICT_REPLACE)`——**不能用 UPSERT**，Android 7 的 SQLite 是 3.9，不认 `ON CONFLICT DO UPDATE`。

## 事务边界

- `submitRead` / `submitFine`：单条结算，`beginTransaction` 包住「判分 → 写 answer_record → 写 score_record → 更新 user → 错题增删」。
- `submitListenBatch`：**整组一个事务**，4 道题要么全落库要么全回滚。中途任何一题抛异常，`total_score` 不会只加一半。
- 事务里绝不做耗时 IO（不读 assets、不解析 JSON）。

## 迁移约定

骨架里的 `onUpgrade` 现在是「DROP 全部 + onCreate」，属于课程阶段的粗暴策略：改表就清数据，不会残留脏结构。

**发版前必须换掉**，改成按版本号增量迁移，否则用户积分和错题会没：

```java
public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
    if (oldV < 2) { db.execSQL("ALTER TABLE tb_user ADD COLUMN xxx TEXT"); }
    // 每加一版补一段，不要回头改历史分支
}
```
