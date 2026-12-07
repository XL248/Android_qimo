# 装配契约：StudyFacade

> 一句话：**前端只认 `StudyFacade`，题库只认 `BankApi`，存储只认 `StoreApi`。三个接口都在 `:core:contract`，谁都不许改签名。**

```
MainActivity / 各页面
        │  只依赖
        ▼
  FeatureHost.facade()  ──►  StudyFacade（接口，core:contract）
                                   ▲
                                   │ 唯一实现
                          DefaultStudyFacade（app 模块，装配层）
                              │                    │
                     BankApi ▼                    ▼ StoreApi
                    （老王 data:bank）      （老何 data:store）
```

## 1. 为什么这样切

| 关注点 | 归属 | 能不能碰别人的代码 |
| --- | --- | --- |
| 页面、播放器、点词、渲染 | `:feature`（老白） | 不碰 |
| 题目内容、音频、词典 | `:data:bank`（老王） | 不碰 |
| 判分、积分、错题、进度、统计 | `:data:store`（老何） | 不碰 |
| 把三者拼起来 + 登录态 | `:app`（组长/最后合） | 只改这一个类 |

任何一方只要**不改 `core:contract` 的签名**，改完自己模块就能独立编译：

```bash
./gradlew :feature:assembleDebug      # 老白
./gradlew :data:bank:assembleDebug    # 老王
./gradlew :data:store:assembleDebug   # 老何
./gradlew :app:assembleDebug          # 合起来
```

> 三个模块现在挂的都是**真实实现**（`AssetBankRepository` / `SqliteStoreRepository` / 各页面 Activity），
> 各自仍然只依赖 `core:contract`。换实现时只改 `Cet4App` 里构造 `DefaultStudyFacade` 的那一行。

## 2. StudyFacade 全量签名

### 登录态
```java
long currentUserId();
UserProfile currentUser();
UserProfile register(String username, String password);
UserProfile login(String username, String password, boolean rememberMe);
void logout();
UserProfile tryAutoLogin();
```

### 题库透传
```java
String bankVersion();
List<ReadQuestion> readQuestions();
ReadQuestion readQuestion(String qId);
List<ListenGroup> listenGroups(int type);       // type: 0=全部 1=长对话 2=短文听写
ListenGroup listenGroup(String groupId);
List<ListenQuestion> listenQuestions(String groupId);
List<FineSentence> fineSentences(String groupId);
ListenQuestion fineQuestionOf(String groupId, int orderNo);
DictEntry lookupWord(String rawWord);
BankReport bankReport();
```

### 提交
```java
JudgeResult submitRead(String qId, String answer);
SubmitOutcome submitListen(String groupId, Map<String, String> answers);
JudgeResult submitFine(String groupId, int orderNo, String answer);
```

### 错题 / 统计 / 进度
```java
List<ErrorItem> errors(int module);            // module: 0=全部 1=阅读 2=整体听力 3=精听
boolean fixError(String qId);
void clearErrors();
StudyStats stats();
void saveProgress(String groupId, int module, int index, long playedMs);
ProgressRecord progress(String groupId);
void clearProgress(String groupId);
void resetLearningData();
```

### 音频
```java
boolean hasAudio(String relativePath);
String audioAssetPath(String relativePath);    // 返回 assets 相对路径，供前端落盘播放
```

## 3. 装配层干的三件事

1. **补对象**：前端只给 `qId` / `groupId` / `orderNo`，装配层去 `BankApi` 把完整的 `ReadQuestion` / `ListenGroup` / `FineSentence` 捞出来，再交给 `StoreApi`。
2. **管登录态**：`userId` 存 `SharedPreferences("cet4_session")`，`rememberMe` 决定下次是否自动登录。
3. **兜空**：找不到题/句子统一抛 `ContractException(DATA_MISSING)`，前端 `Tasks` 统一提示。

## 4. 未登录时的行为（已经约定死）

- `saveProgress` / `progress` / `clearProgress`：未登录**静默返回**，不抛异常（页面可能还没登录就被打开）。
- 其余带 `requireUser()` 的方法：抛 `ContractException(NOT_LOGGED_IN)`。

## 5. 异常码

| code | 常量 | 前端提示 |
| --- | --- | --- |
| 1001 | BAD_INPUT | 输入不合法 |
| 1002 | USER_EXISTS | 用户名已存在 |
| 1003 | USER_NOT_FOUND | 用户不存在 |
| 1004 | WRONG_PASSWORD | 密码错误 |
| 1005 | NOT_LOGGED_IN | 请先登录 |
| 1006 | DATA_MISSING | 题库数据缺失 |
| 1099 | INTERNAL | 内部错误 |

## 6. 想换实现怎么办

`app/.../Cet4App.java` 里只有一行：
```java
facade = new DefaultStudyFacade(this);
```
换成别的 `StudyFacade` 实现即可，前端一行都不用动。
