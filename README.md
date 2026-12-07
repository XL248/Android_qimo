# 四级英语碎片化学习 App

三层架构，三个模块，互不干扰。现在**三层已经全部接通**，装出来就是一个能用的 App。

```
app/                    壳工程（装配 + 启动路由，组长维护）
core/contract/          契约层（模型 + 接口 + 积分规则，已冻结）
feature/                前端 UI        ← 老白
data/bank/              题库数据       ← 老王
data/store/             业务与存储      ← 老何
tools/                  题库生产脚本（老王的数据管线）
docs/                   三份契约文档
```

依赖方向（**无环**）：

```
app ──► feature ──┐
  │               ├──► core:contract
  ├──► data:bank ─┤
  └──► data:store ┘
```

`feature`、`data:bank`、`data:store` **互相不依赖**，都只依赖 `core:contract`。
所以任何一个人改自己的模块，另外两个人照样能编译、能跑。

---

## 现在是什么状态

| 模块 | 状态 |
| --- | --- |
| `:core:contract` | 完整，已冻结 |
| `:feature` | **已实现**：登录、首页、阅读、听力、精听、错题本、我的，共 8 个页面 |
| `:data:bank` | **已实现**：4 篇阅读、3 组听力（18 句）、293 词词典、配套音频 |
| `:data:store` | **已实现**：判分、积分、错题、进度、统计，SQLite 五张表 |
| `:app` | **已装配**：`DefaultStudyFacade` 把题库与存储拼成前端要的那一个接口 |

装到设备上点开就是登录页，注册一个账号（账号 4~20 位字母数字，密码 6~20 位）即可开始用。

---

## 快速开始

```bash
./gradlew :app:assembleDebug       # 打整包
./gradlew :app:installDebug        # 装到已连接的设备/模拟器
```

产物在 `app/build/outputs/apk/debug/app-debug.apk`。

**环境要求**：JDK 17+、Android SDK（compileSdk 37、minSdk 24）。
`local.properties` 里的 `sdk.dir` 由 Android Studio 自动生成，换电脑不用手抄，打开工程它会重写。

各人只跑自己那一行：

| 谁 | 跑这条 | 改这个目录 |
| --- | --- | --- |
| 老白 | `./gradlew :feature:assembleDebug` | `feature/` |
| 老王 | `./gradlew :data:bank:assembleDebug` | `data/bank/` |
| 老何 | `./gradlew :data:store:assembleDebug` | `data/store/` |
| 组长 | `./gradlew :app:assembleDebug` | `app/` |

---

## 为什么这样切就能各干各的

`core:contract` 写死了三件事：

- **数据形状**：`ReadQuestion` / `ListenGroup` / `JudgeResult` / `ErrorItem` / `StudyStats` ……
- **接口**：`BankApi`（题库侧）、`StoreApi`（存储侧）、`StudyFacade`（前端只认这个）
- **规则常量**：`Policy`（+2/+3/+4/+1、51 和 201 两条等级线）、`ModuleType`（1/2/3）

前端对着 `StudyFacade` 就能把页面全写完，完全不知道数据是 SQLite 还是内存；
题库侧只要按 JSON 契约产出文件，存储侧只要实现 `StoreApi`。
`app/DefaultStudyFacade` 是唯一装配点，它的职责只有三件：补全对象、管登录态、把两边拼起来。

## 硬规矩

1. 不改 `core/contract` 里的任何签名。要加方法，先在群里说，由组长统一加。
2. 不 import 别人的模块。`feature` 里出现 `cet4.bank.*` 或 `cet4.store.*` 就是写错了。
3. 不新增第三方依赖（三个人共用一份 `gradle/libs.versions.toml`）。
4. 提交前跑一次自己的 `assembleDebug`。

## 文档

- `docs/FACADE.md` —— 装配契约，`StudyFacade` 全量签名、异常码、未登录行为
- `docs/BANK_JSON_CONTRACT.md` —— 题库 JSON 与音频规范
- `docs/DB_SCHEMA.md` —— 五张表、事务边界、迁移约定
- `feature/README.md` —— 页面结构、导航图、改哪里
- `data/bank/README.md`、`data/store/README.md` —— 各自的实现说明

## 已知取舍

- **播放器用 `MediaPlayer` 而不是 ExoPlayer**：少一个依赖，够用。要换只改 `feature/AudioPlayer.java` 一个文件。
- **没有用 ViewModel / Flow**：页面是 `Activity` 直连 `StudyFacade`，回调统一走 `Tasks` 切主线程。课程规模够，少一层心智负担。
- **题库是示例语料**：4 篇阅读 + 3 组听力是自造的 TTS 语料，不是真题原文，用于跑通链路；换成真题只需按 `docs/BANK_JSON_CONTRACT.md` 放文件。
- **数据库升级是 DROP 重建**：`StoreDatabase.onUpgrade` 目前直接删表重建，发版前要改成 `ALTER TABLE`。
