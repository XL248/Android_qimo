# :data:store —— 判分与存储（老何）

**你只改这个目录。** 题目从哪来、界面长什么样，都与你无关。

## 现在是什么状态

**已经实现并跑通。** 注册、登录、判分、积分、错题、进度、统计全部落在 SQLite 上。

```
data/store/
├── src/main/java/.../store/
│   ├── StoreProvider.java         唯一出口（单例）
│   ├── StoreDatabase.java         建表与升级（五张表）
│   ├── PasswordHasher.java        加盐 SHA-256（2000 轮）
│   └── SqliteStoreRepository.java 全部业务实现
├── src/test/java/.../store/
│   ├── StoreApiTest.java          接口行为测试（Robolectric）
│   └── PasswordHasherTest.java    哈希测试
└── docs/STORE_HANDOVER.md         实现说明（判分口径、事务边界、踩过的坑）
```

## 五张表

| 表 | 用途 |
| --- | --- |
| `tb_user` | 账号、盐、密码哈希、总分、等级、注册时间 |
| `tb_answer_record` | 每次作答一条，`UNIQUE(user_id, q_id)` 用于判断"是否首次答对" |
| `tb_score_record` | 每次加分的流水（`first_correct` / `fix_correct` / `wrong` / `repeat_correct`） |
| `tb_error_record` | 错题本，`status` 0=待订正 1=已订正 |
| `tb_progress` | 断点续听，`UNIQUE(user_id, group_id)` 存题号与播放位置 |

字段与索引见 `docs/DB_SCHEMA.md`。

## 判分与积分口径

- **判分只比选项标号**：`"B".equalsIgnoreCase(ans)`，不做文本模糊匹配。
- **积分**：首次答对 阅读 +2 / 听力 +3 / 精听 +4；错题订正后再次答对 +1；重复答对 0；答错 0。
- **等级线**：0~50 新手、51~200 稳步备考、201+ 冲刺阶段（全部取自 `contract.Policy`）。
- **"订正"有两种理解，这里选的是**：
  - 手动 `fixError()` 只把题移出错题本，**不加分**；
  - 重新提交同一道题并答对，才算 `REASON_FIX_CORRECT`，+1 分。
- **事务**：`submitListenBatch` 整组一个事务，4 题要么全写要么全不写；单题提交也在事务里。

## 已知取舍

- **`onUpgrade` 是 DROP 重建**：课程阶段图快，发版前必须改成 `ALTER TABLE`。
- **进度用 `CONFLICT_REPLACE`**：Android 7 的 SQLite 3.9 不支持 `UPSERT`，minSdk 24 只能这么写。
- **统计在内存里聚合**：数据量小，`stats()` 直接查全表再算，没有预聚合表。

## 三条硬约定

1. **不改 `StoreApi` 的签名**。它被 `StudyFacade` 和前端共用。
2. **不 import `cet4.bank.*` 或 `cet4.feature.*`**。存储层不认识题目模型之外的东西
   （题目对象由 `StudyFacade` 传进来，它只读字段）。
3. **不加第三方库**（Room / GreenDAO 都不加）。SQLite 直接用 `SQLiteOpenHelper`。

## 自己验证

```bash
./gradlew :data:store:assembleDebug    # 只编这个模块
./gradlew :app:installDebug            # 装机看真实效果
```

单元测试（Robolectric，需要联网拉依赖）：

```bash
./gradlew :data:store:testDebugUnitTest
```
