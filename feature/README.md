# :feature —— 前端（老白）

**你只改这个目录。** 别人的代码你一行都不用看，`BankApi` / `StoreApi` 你也碰不到。

## 起点：现在里面有什么

```
feature/
├── src/main/java/.../feature/
│   ├── FeatureHost.java            唯一入口（装配注入 + 路由）
│   └── PlaceholderActivity.java    占位页（你写完页面就删掉它）
├── src/main/AndroidManifest.xml    页面登记处
└── build.gradle.kts                依赖已经配好，别动
```

跑起来看到的是占位页，正常——因为你还没写页面。

## 你的作业范围

按设计文档把这几页写出来（类名可以自己定，但要在 manifest 里登记）：

| 页面 | 要做什么 |
| --- | --- |
| 登录 / 注册 | `facade.register` / `facade.login(u, p, rememberMe)` / `facade.tryAutoLogin()` |
| 首页 | 三个入口 + `facade.currentUser()` 显示积分等级 + `facade.stats()` 今日数据 |
| 阅读练习 | `facade.readQuestions()` 一屏一题，`facade.submitRead(qId, "B")` 提交 |
| 听力列表 / 答题 | `facade.listenGroups(type)` → `facade.listenQuestions(groupId)` → `facade.submitListen(groupId, map)` |
| 精听 | `facade.fineSentences(groupId)` 逐句播，`facade.fineQuestionOf(groupId, orderNo)` 取该句的题，`facade.submitFine(groupId, orderNo, ans)` |
| 错题本 | `facade.errors(module)` / `facade.fixError(qId)` |
| 我的 | `facade.stats()` / `facade.resetLearningData()` |

外加三样交互：**点词查词**（`facade.lookupWord(word)`）、**音频播放**、**进度续播**（`facade.saveProgress` / `progress`）。

## 交付标准

1. `./gradlew :feature:assembleDebug` 通过，且**没有 import 过 `cet4.bank.*` / `cet4.store.*`**。
2. 所有数据都从 `FeatureHost.facade()` 拿，不自己读 assets、不自己开数据库。
3. 删掉 `PlaceholderActivity`，改 `FeatureHost.start()` 为真实路由。
4. 文案放 `res/values/`，别硬编码在 Java 里。

## 你可能会想要这些

现在模块里**只有** `FeatureHost` 和占位页，播放器封装、四选一控件、点词 Span、列表适配器、后台线程工具类都还没写——这些是前端的一部分，归你。设计文档里要求的 `MediaPlayer` 封装、`ExoPlayer` 二选一，你自己定。

`ListenQuestion` 的结构看一眼契约就知道：`qId / orderNo / questionEn / optionA-D / correctAns / analysis / audioStartMs / audioEndMs / sentenceRef`，没有 `displayQuestion()` 这种便利方法。

## 别做这些

- 别改 `core/contract` 的接口签名（要加方法先在群里说）。  
- 别把判分逻辑写在页面里——交给 `submitXxx`，返回值 `JudgeResult` 里有 `correct / analysis / scoreDelta`。  
- 别在 UI 线程读 assets。
