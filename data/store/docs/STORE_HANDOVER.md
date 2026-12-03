# :data:store 交接文档（老何 → 老白 / 老王 / 组长）

> 谁需要看这份：**老白**要用 Room 或 SQLite 复刻/对照数据结构时、**老王**要确认判分口径与题目字段时、**组长**合代码和答辩时要讲清楚这一块时。

- 模块：`:data:store`
- 包名：`cn.edu.sicnu.cs.stu.baixinyuan.cet4.store`
- 数据库：`cet4_study.db`，`DB_VERSION = 1`
- 实现基类：`android.database.sqlite.SQLiteOpenHelper`（**不是 Room**，理由见第 8 节）
- 对外唯一出口：`StoreProvider.get(context)` → `StoreApi`（接口在 `:core:contract`，签名一个都没改）
- 单测：`./gradlew :data:store:testDebugUnitTest` → 43 个用例 0 失败

---

## 1. 文件清单与职责

| 文件 | 行数量级 | 职责 |
| --- | --- | --- |
| `StoreProvider.java` | 20 | 单例出口。`volatile` + 双检锁，`instance = new SqliteStoreRepository(context.getApplicationContext())` |
| `StoreDatabase.java` | 92 | `SQLiteOpenHelper`。`onCreate` 建 5 张表 + 3 个索引；`onUpgrade` 目前是 DROP 重建 |
| `PasswordHasher.java` | 55 | 加盐哈希。`newSalt()` / `hash(pwd, salt)` / `matches(pwd, salt, hash)` |
| `SqliteStoreRepository.java` | 631 | `StoreApi` 全部 14 个方法的实现，含判分核心 `settle()` |
| `src/test/.../StoreApiTest.java` | 36 个 `@Test` | 契约测试（Robolectric 真 SQLite） |
| `src/test/.../PasswordHasherTest.java` | 7 个 `@Test` | 哈希与盐的测试 |

**没有 `StubStoreRepository`** —— 已按 README 第 5 条要求删除，`StoreProvider` 直接 new 真实实现。

---

## 2. 五张表的用途

题库**不入库**。题库由 `:data:bank` 从 assets 只读解析，这里只存「用户产生的数据」。

### 2.1 `tb_user` —— 账号与总分

| 列 | 类型 | 说明 |
| --- | --- | --- |
| `user_id` | INTEGER PK AUTOINCREMENT | 主键，同时就是「登录态」里传的 userId |
| `username` | TEXT NOT NULL UNIQUE | 登录名，注册时 `trim` 后按 `^[A-Za-z0-9]{4,20}$` 校验 |
| `password_hash` | TEXT NOT NULL | **只存哈希，hex 小写**，64 字符 |
| `salt` | TEXT NOT NULL | **单独一列**存 16 字节随机盐的 hex，32 字符 |
| `nickname` | TEXT NOT NULL | 显示名，注册时默认 = username |
| `total_score` | INTEGER NOT NULL DEFAULT 0 | 累计积分，**每次结算后立刻更新**，`profile()` 读到的永远是当前值 |
| `level` | INTEGER NOT NULL DEFAULT 0 | 由 `Policy.levelCode(total_score)` 推导并冗余存下 |
| `created_at` | INTEGER NOT NULL | 毫秒时间戳 |

### 2.2 `tb_answer_record` —— 答题记录（只追加，不更新）

| 列 | 说明 |
| --- | --- |
| `id` | PK |
| `user_id` / `q_id` / `module` | 谁、哪题、哪个板块（1 阅读 / 2 整体听力 / 3 精听） |
| `group_id` | 听力/精听所属题组；阅读题为 `NULL` |
| `user_answer` | 用户答案，**已归一化**（`trim()` + 大写）；未作答存空串 `""` |
| `is_correct` | 0 / 1 |
| `answered_at` | 毫秒时间戳（**注意列名是 `answered_at`，不是 `created_at`**） |

索引：`idx_answer_user(user_id, module)`、`idx_answer_user_q(user_id, q_id)`。

> **这里没有唯一约束。** 同一题做 5 次就有 5 行，这是设计如此：
> 「这题以前对过没有」是靠在 `settle()` 里 `SELECT COUNT(*) ... AND is_correct = 1` 判断的，
> 不靠唯一约束挡住重复写入。**老白复刻表结构时请不要自作主张加 `UNIQUE(user_id, q_id)`** ——
> 加了之后第二次做同一题会直接抛约束异常。

### 2.3 `tb_score_record` —— 积分流水（只追加）

| 列 | 说明 |
| --- | --- |
| `user_id` / `module` / `q_id` | 归属 |
| `delta` | 本次变动值，可正可 0，**不会为负**（答错不扣分） |
| `reason` | 见下表，取值全部来自 `contract.Policy` |
| `balance_after` | 本次变动**之后**的总分快照，用于对账 |
| `created_at` | 毫秒时间戳（这张表叫 `created_at`，和 `tb_answer_record` 的 `answered_at` 不同名，别搞混） |

| `reason` | `delta` | 什么时候写 |
| --- | --- | --- |
| `first_correct` | +2 / +3 / +4（按板块） | 该题**历史第一次**答对 |
| `fix_correct` | +1 | 该题在错题本里（`status=0`）且历史上**从未拿过**订正分 |
| `repeat_correct` | 0 | 答对但不是第一次，或答错（占位 reason），或过渡句 |
| `wrong` | 0 | 答错（见第 4 节说明：当前实现答错写的是 `repeat_correct` 占位） |

**对账公式**：任一时刻 `tb_user.total_score == SUM(tb_score_record.delta)`；单测里 `stats_distinctAndAccuracyAreCorrect` 就在验这条。

### 2.4 `tb_error_record` —— 错题本

| 列 | 说明 |
| --- | --- |
| `user_id` / `q_id` / `module` / `group_id` | 归属 |
| `question_stem` / `source` | 题干与出处的**快照**，题库换版后错题本仍能显示，不用回查题库 |
| `wrong_answer` | 最近一次的错答（标号） |
| `correct_answer` | 正确答案（标号） |
| `wrong_times` | 错了多少次，累计 |
| `status` | `0` 未订正 / `1` 已订正（`Policy.ERROR_OPEN` / `Policy.ERROR_FIXED`） |
| `last_time` | 最近一次答错时间 |

**唯一约束：`UNIQUE(user_id, q_id)`** —— 这张表是真有约束的，靠 `insertWithOnConflict(..., CONFLICT_REPLACE)` 实现「一题一条、重复错就更新」。
`wrong_times` 是**先 SELECT 旧值再 +1** 写回去的（因为 `REPLACE` 是整行删除再插入，不会自动累加）。

### 2.5 `tb_progress` —— 学习进度

| 列 | 说明 |
| --- | --- |
| `user_id` / `group_id` | 复合唯一 `UNIQUE(user_id, group_id)` |
| `module` | 1 / 2 / 3 |
| `current_index` | 看到第几题 / 听到第几句 |
| `played_ms` | 播放位置（毫秒） |
| `saved_at` | 保存时间 |

写入固定走 `insertWithOnConflict(..., CONFLICT_REPLACE)`：**同一组只有一行，反复保存是覆盖不是追加**。

---

## 3. 五个规则落点（老何的四条职责 → 代码位置）

### 3.1 业务规则编码

全部常量来自 `contract.Policy`，模块内**没有硬编码分值**：

```java
Policy.SCORE_READ = 2;   Policy.SCORE_LISTEN = 3;
Policy.SCORE_FINE = 4;   Policy.SCORE_FIX = 1;
```

- **首次答对加分**：`SqliteStoreRepository.java:416-427`，先查「该题历史是否有 `is_correct=1` 的记录」，没有才加 `Policy.scoreOf(module)`。
- **答错不扣分**：`settle()` 的 `else` 分支 `delta` 保持 0，`total_score` 不减少。
- **重复作答不重复计分**：`SqliteStoreRepository.java:428-430`，非首次答对写一条 `delta=0` 的 `repeat_correct` 流水，`balance` 不变。
- **订正加分每题只一次**：`SqliteStoreRepository.java:433`，条件是 `isOpenError(...) && !hasFixScore(...)`；`hasFixScore` 查的是**流水表里有没有 `fix_correct`**，不是只看 status 位——所以「错→对→错→对」循环刷不出分。

### 3.2 数据持久化规则：只在点击提交时写入

`StoreApi` 里**没有任何「只选择选项就落库」的方法**。前端在选项被点选时只改内存状态，只有调用下面三个方法才会动数据库：

| 方法 | 事务范围 |
| --- | --- |
| `submitRead(userId, ReadQuestion, String)` | 单题：判分 → 写答题记录 → 写流水 → 更新总分 → 错题增改 |
| `submitListenBatch(userId, ListenGroup, List<ListenQuestion>, Map)` | **整组一个事务**，N 道题全落或全回滚 |
| `submitFine(userId, FineSentence, ListenQuestion, String)` | 单句：判分 + 写进度（同一个事务里） |

### 3.3 判题逻辑

`normalize()` = `trim()` + `toUpperCase()`，然后 `sameAnswer()` 直接 `equals` 比对：

```java
private static String normalize(String letter) {
    return letter == null ? "" : letter.trim().toUpperCase();
}
private static boolean sameAnswer(String correct, String user) {
    return !correct.isEmpty() && correct.equals(user);
}
```

- 用户答案 `" b "` 与正确答案 `"B"` → 判对。
- 空串、`null`、空白串 → 一律判错（`!answer.isEmpty()` 这一条挡掉了）。
- `"A,C"` 这种多选 → 判错，不做模糊匹配。
- `JudgeResult` 回传：`correct`、`correctAnswer`（归一后的）、`analysis`、`keySentence`、`audioStartMs/audioEndMs`、`sentenceRef`、`scoreDelta`、`scoreReason`、`balanceAfter`。
- `JudgeResult.sentenceRefLine()` 给前端拼「本题出自第 N 句」的提示。

### 3.4 错题处理

- **答错自动入错题表**：`settle()` 的 `else` 分支调 `upsertError()`，`status` 置 `ERROR_OPEN`，`wrong_times` 自增。
- **重做答对后移出**：`settle()` 里 `markErrorFixed()` 无条件执行（只要答对），把 `status` 从 0 改成 1。
- **列表只返回未订正的**：`errors(userId, module)` 的 SQL 写死 `status = ERROR_OPEN`，所以订正后自然消失。`module=0` 表示全部板块。
- **手动标记已订正**：`fixError(userId, qId)` 返回 `true` 表示这次真的改到了行，`false` 表示本来就不在本里。
- **⚠️ `clearErrors()` 是物理删除**，不是标记。清空后无法恢复，前端如果要做「确认清空」弹窗，务必提示这一点。

### 3.5 精听过渡句

精听句子分两种：有题目的、纯过渡的（`hasQuestion = 0`）。

- 过渡句：`submitFine` 里 `question == null`，**不写答题记录、不写流水、不加分**，只写进度，返回固定文案
  `"本句为过渡句，只需听懂与查看翻译，不计分。"`，`scoreDelta = 0`。
- 有题句：正常走 `settle()`，`sentenceRef` 取 `question.sentenceRef`，为 0 时回退成 `sentence.orderNo`。

---

## 4. 事务边界

```
submitRead          beginTransaction ─ 判分 ─ 写 answer ─ 写 score ─ 更新 user ─ 错题增/改 ─ setSuccessful
submitListenBatch   beginTransaction ─ for(每道题){判分 ─ 写 answer ─ 写 score ─ 更新 user ─ 错题增/改} ─ setSuccessful
submitFine          beginTransaction ─ settle() ─ 写 progress ─ setSuccessful
resetLearningData   beginTransaction ─ 删 4 张表的本用户数据 ─ 总分归零 ─ setSuccessful
```

- `submitListenBatch`：**中途任何一题抛异常，整组回滚**。`total_score` 不会只加一半，答题记录也不会留半条。
  单测 `listenBatch_failureInMiddle_rollsBackWholeGroup` 就是让第二题带 `qId=null` 触发 `NOT NULL` 约束失败，然后断言总分仍为 0、记录 0 条。
- 事务里**没有任何耗时 IO**：不读 assets、不解析 JSON、不 sleep。
- 所有方法**同步阻塞**，工作线程由调用方（`DefaultStudyFacade` / 前端 `Tasks`）负责。**不要在 UI 线程直接调。**

---

## 5. 未登录 / 异常码行为

`StoreApi` 自身的校验（注意和装配层不同）：

| 方法 | 未登录（`userId <= 0`） | 用户不存在（`userId > 0` 但库里没有） |
| --- | --- | --- |
| `register` / `login` | — | `USER_NOT_FOUND` |
| `profile` / `stats` | 直接抛 `USER_NOT_FOUND`（不走 requireUser） | `USER_NOT_FOUND` |
| `submitRead` / `submitListenBatch` / `submitFine` | `NOT_LOGGED_IN` | `USER_NOT_FOUND` |
| `saveProgress` | `NOT_LOGGED_IN` | `USER_NOT_FOUND` |
| `progress` / `clearProgress` | **静默返回**（`null` / 空操作），不抛 | 静默返回 |
| `errors` / `fixError` / `clearErrors` | 静默返回空列表 / `false` / 空操作 | 同上 |

> `progress` / `saveProgress` 的差别是**故意的**：页面可能在没登录时被打开去读上次进度，读不到就返回 `null` 让页面走初始态；但「写进度」属于需要身份的操作，装配层 `DefaultStudyFacade` 会把未登录的 `saveProgress` 静默吞掉，所以前端实际不会看到这个异常。

异常码全集见 `docs/FACADE.md` 第 5 节。本模块会抛的只有：
`BAD_INPUT(1001)`、`USER_EXISTS(1002)`、`USER_NOT_FOUND(1003)`、`WRONG_PASSWORD(1004)`、`NOT_LOGGED_IN(1005)`、`DATA_MISSING(1006)`。
`INTERNAL(1099)` 只在空实现阶段用过，现在**不会抛**。

---

## 6. 统计口径（答辩容易被问）

| 字段 | 口径 | SQL |
| --- | --- | --- |
| `totalAnswered` | 答题记录**条数**（重复做会累加） | `COUNT(*) WHERE user_id=?` |
| `distinctAnswered` | **去重题数** | `COUNT(DISTINCT q_id)` |
| `correctCount` | **做对过的不同题数** | `COUNT(DISTINCT q_id) WHERE is_correct=1` |
| `accuracy` | `correctCount / distinctAnswered`，无数据时为 0 | 内存计算 |
| `perModule` | 三个板块各一条 `ModuleStat(module, name, distinct, correct)`，没做过的补 0 不省略 | 循环查 |
| `last7Days` | 长度 7，**索引 6 是今天**，索引 0 是六天前 | 见下 |
| `totalScore` / `levelName` | 直接读 `tb_user` | — |

**「今日」按本地零点分桶**，不用 UTC：

```java
Calendar calendar = Calendar.getInstance();
calendar.set(Calendar.HOUR_OF_DAY, 0);  // ... 分秒毫秒全置 0
long todayStart = calendar.getTimeInMillis();
long weekStart  = todayStart - 6L * 24 * 60 * 60 * 1000;
```

用 UTC 的话，早八点做的题会被算到「昨天」，做日活曲线会明显偏。这是 README 坑列表第 3 条，已落实。

`accuracyText()` 格式化保留一位小数（`66.7%`），格式化用 `Locale.US`，避免某些地区把小数点渲染成逗号。

---

## 7. 密码哈希

| 项 | 值 |
| --- | --- |
| 算法 | SHA-256 |
| 盐 | 16 字节随机（`SecureRandom`），hex 后 32 字符，**单独存 `salt` 列** |
| 迭代 | `ITERATIONS = 2000` 轮 |
| 输出 | hex 小写字符串，64 字符 |
| 比对 | `equalsIgnoreCase`，容忍大小写差异 |

同一个密码注册两个账号 → 盐不同 → 哈希不同。单测 `passwords_areSaltedPerUser` 覆盖。

**为什么不用 `salt:hash` 拼一个字段**：两列分开存，登录时直接 `WHERE username=?` 拿到盐和哈希各算各的，不用 split 字符串，也不怕盐里出现分隔符。`docs/DB_SCHEMA.md` 原文写的 `salt:hash` 是早期设想，**以实现为准**。

> 课程阶段用 2000 轮是性能与安全的折中（模拟器上注册/登录仍在毫秒级）。真要上生产应换 PBKDF2 / bcrypt / Argon2 并抬高迭代。

---

## 8. 已知风险与待办（面试/答辩问「有什么不足」时的标准答案）

1. **`onUpgrade` 是 DROP 重建**（`StoreDatabase.java:84-91`）。
   课程阶段的好处是改表不会残留脏结构；代价是**升版本号就等于清空所有用户数据**。
   发版前必须换成按版本号增量迁移（`if (oldV < 2) { ALTER TABLE ... }`），代码和 `DB_SCHEMA.md` 里都留了说明。

2. **`docs/DB_SCHEMA.md` 曾与代码有 3 处不一致**（`UNIQUE(user_id,q_id)` 实为不存在、`created_at` 实为 `answered_at`、`salt:hash` 实为两列）。本次已修正文档，若你在别处还看到旧说法，以本文档和 `StoreDatabase.java` 的 DDL 为准。

3. **`stats()` 用了 7 条 `COUNT` 查询**（3 条总账 + 3 个板块 × 2 条）。
   数据量小（一门课最多几千条记录）时无感，真要优化可以合并成一条 `GROUP BY module` 加一次扫描。
   之所以没这么做：7 条各自语义清晰，和 `ModuleStat` 结构一一对应，可读性 > 微秒级性能。

4. **只写进度时不额外开事务**（`saveProgress` 单条 `REPLACE`）。
   单条语句 SQLite 自身就是原子的，没必要再包一层。只有「写进度 + 做别的」组合（`submitFine`）才需要事务。

5. **没有做多线程写入测试**。Android 端 `SQLiteDatabase` 本身是线程安全的（内部加锁），但大量并发写仍是串行，
   课程项目单人使用场景下够用；若以后做多账号快速切换，建议在 repo 层加一个 `ExecutorService` 串行化所有写操作。

6. **`resetLearningData` 不清账号**。它删答题记录、积分流水、错题、进度四张表的本用户数据并把 `total_score` 归零，
   但保留 `tb_user` 里的账号行。单测 `resetLearningData_clearsLearningDataKeepsAccount` 覆盖。

---

## 9. 怎么自己验证一遍

```bash
# 单测（43 个用例，不需要设备/模拟器）
./gradlew :data:store:testDebugUnitTest
# 报告
# data/store/build/reports/tests/testDebugUnitTest/index.html

# 单独编译本模块
./gradlew :data:store:assembleDebug
# 产物
# data/store/build/outputs/aar/store-debug.aar

# 合起来编
./gradlew :app:assembleDebug
```

**注意：单测要求用 JDK 17 启动 Gradle。** Robolectric 内嵌的 ASM 不认 Java 24+ 的 class 文件版本（`Unsupported class file major version 69`），
如果默认 JDK 太新，用：

```bash
./gradlew :data:store:testDebugUnitTest -Dorg.gradle.java.home="C:/Program Files/Java/jdk-17"
```

---

## 10. 给老白的接口提醒

1. **`StoreApi` 签名已冻结，一个都没改。** 你在 `:feature` 里照 `:core:contract` 的接口写就行。
2. **`profile()` 必须返回最新总分** —— `DefaultStudyFacade` 的 `cached` 在 submit / fixError / resetLearningData 之后会被清空，
   所以缓存失效后重新读库拿到的就是新值，不用你自己 refresh。
3. **`errors(userId, 0)` 传 0 表示全部板块**，不是「模块 0」这个不存在的板块。
4. **`clearErrors()` 是物理删除**，前端要有二次确认。
5. **错题本条目里的 `questionStem` / `source` 是快照**，你直接显示即可，不用回题库查。
6. **不要自己再建数据库**。要展示的数据全部能从 `StoreApi` 这 14 个方法拿到；缺字段先找我加接口，别在 `:feature` 里另开一张表——
   那样两边的数据源会分叉，最后对不上账。

---

*最后更新：老何。数据来源：`StoreDatabase.java` 的 DDL、`SqliteStoreRepository.java` 的实际实现、`Policy.java` 的常量、43 个单测的实际断言。*
