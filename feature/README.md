# :feature —— 前端（表现层）

**这个模块只管"画出来"和"点下去"。** 数据从哪来、存到哪去，它一概不知道——只认 `StudyFacade` 这一个接口。

## 它现在是什么状态

**已经写完并跑通**，不是骨架了。装出来的 APK 里所有页面都能点、能答题、能判分、能看统计。

```
feature/
├── src/main/java/.../cet4/feature/
│   ├── FeatureHost.java            模块唯一出口：install / start / facade
│   ├── LoginActivity.java          登录 + 注册
│   ├── HomeActivity.java           首页（积分、今日、四个入口）
│   ├── ReadPracticeActivity.java   阅读理解（点词查词 + 中文对照）
│   ├── ListenGroupListActivity.java 题组列表（听力 / 精听共用，靠 mode 区分）
│   ├── ListenPracticeActivity.java 整体听力（整段播放 + 整组提交）
│   ├── FineListenActivity.java     精听（逐句播放 + 逐句作答）
│   ├── ProfileActivity.java        我的（总体 / 分模块 / 近 7 天）
│   ├── ErrorBookActivity.java      错题本（分类浏览 + 订正）
│   ├── AudioPlayer.java            MediaPlayer 封装：播放 / 进度 / 循环 / 倍速
│   ├── AudioAssets.java            assets 音频 → 缓存文件
│   ├── OptionPicker.java           四个选项的选中 / 判分着色
│   ├── QuestionBlock.java          运行时生成"一题一块"（听力、精听共用）
│   ├── RowAdapter.java             通用列表适配器
│   ├── WordSpans.java              文章逐词可点（查词典）
│   ├── Tasks.java                  后台任务 + 主线程回调
│   └── Ui.java                     dp / toast / 对话框 / 时间格式化
├── src/main/res/
│   ├── layout/                     每页一个布局 + 列表行布局
│   ├── drawable/                   卡片、选项、输入框、标签等背景
│   └── values/                     f_colors.xml / f_strings.xml
└── src/main/AndroidManifest.xml    页面登记（全部 exported=false）
```

## 页面之间怎么走

```
MainActivity(:app)
   └─► FeatureHost.start()
         ├─ 已登录 ─► HomeActivity
         │              ├─► ReadPracticeActivity
         │              ├─► ListenGroupListActivity(MODE_LISTEN) ─► ListenPracticeActivity
         │              ├─► ListenGroupListActivity(MODE_FINE)   ─► FineListenActivity
         │              ├─► ErrorBookActivity
         │              ├─► ProfileActivity
         │              └─ 退出登录 ─► LoginActivity
         └─ 未登录 ─► LoginActivity ─(登录/注册成功)─► HomeActivity
```

## 三个必须知道的约定

### 1. 只依赖契约，不碰实现

```java
StudyFacade facade = FeatureHost.facade();   // 就这一个入口
```

`StudyFacade` 定义了全部可用操作。**不要** import `BankApi`、`StoreApi`、`SqliteStoreRepository` 之类——那些在前端是看不见的，import 了会编译失败（模块间没有依赖）。

### 2. 回调一律在主线程，界面刷新直接写

耗时活儿走 `Tasks.run`，返回时自动切回主线程：

```java
Tasks.run(this, () -> facade().readQuestions(), (List<ReadQuestion> list, Throwable e) -> {
    if (e != null) { Ui.toast(this, e.getMessage()); return; }
    adapter.submit(list);
});
```

传了 `Activity` 的版本会在页面销毁后丢弃回调，不会出现"Activity 已泄漏"的崩溃。

### 3. 按钮是 TextView，不是 Button

这套布局的自定义按钮（`btn_xxx`）全是带 `f_bg_primary` 背景的 `TextView`。`findViewById` 时按 `TextView` 取，按 `Button` 取会 `ClassCastException`。

## 常见改动怎么做

**加一个页面**：新建 Activity → `res/layout/` 加布局 → manifest 里登记（全限定类名）→ 在跳转处 `startActivity`。

**改积分文案 / 等级名**：不要在前端硬编码，`Policy` 里已经统一定义（`SCORE_READ`、`levelName()` 等），直接引用。

**换播放器**：`AudioPlayer` 是唯一封装层，把 `MediaPlayer` 换成 ExoPlayer 时只改这一个文件，页面代码一行不动（对外仍是 `play/pause/seekTo/setLooping/setSpeed`）。

**改配色**：`res/values/f_colors.xml` 里改，布局全部引用它。

## 已实现的交互细节

- **阅读**：短文逐词可点，弹窗显示音标 + 词性 + 释义；"显示中文"切换对照译文；已提交的题锁定，不能再改。
- **听力**：整段音频播放，SeekBar 可拖，1.0x/1.25x/1.5x 变速，"从头"重播，原文可显隐；底部实时显示"n / m 已选"；提交后每题标出你的答案与正确答案，并给出解析。
- **精听**：一句一个音频文件，可单句循环；带题目的句子才出题，其余提示"跟着听、跟读就好"；判分结果里写明"答案对应第 N 句音频"。
- **断点续听**：听力按题组记住播放位置，下次进来自动停在原处。
- **错题本**：按模块分 tab；点开看详情，可"标记已订正"移出本子。
- **我的**：总体正确率、分模块正确率、近 7 天作答柱状图；可退出登录、清空练习数据。

## 不要做的事

- 不要在 `:feature` 里直接读写 SQLite 或解析 assets——那是 `:data:store` / `:data:bank` 的事。
- 不要新增第三方依赖（ExoPlayer、Retrofit、Room 之类）。当前依赖只有 appcompat / material / constraintlayout，硬加会让另外两个人的编译环境变脏。
- 不要把 `FeatureHost.facade()` 存成静态字段长期持有——它内部持有 Context，容易泄漏。
- 不要改 `AndroidManifest.xml` 里已有的 `android:exported="false"`，页面不对外。

## 自己验证

```bash
./gradlew :feature:assembleDebug     # 只编这个模块
./gradlew :app:assembleDebug         # 整包（含题库和数据库）
./gradlew :app:installDebug          # 装到设备/模拟器
```
