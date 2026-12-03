# 四级英语碎片化学习 App —— 三层架构骨架

三个人，三个模块，互不干扰。**只改自己那个模块目录，剩下的一行都别动。**

```
app/                    壳工程（只有装配，组长维护）
core/contract/          契约层（模型 + 接口 + 积分规则，已冻结）
feature/                前端 UI        ← 老白
data/bank/              题库数据       ← 老王
data/store/             业务与存储      ← 老何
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

**骨架已经通到底**：能编译、能装机、能启动，点开看到占位页——这一页会告诉你哪几个模块还没接。

三个模块里都是**空实现 + TODO**，业务内容一行没写，等各自的人来填：

| 模块 | 当前文件 | 状态 |
| --- | --- | --- |
| `:feature` | `FeatureHost.java`、`PlaceholderActivity.java` | 待老白写页面 |
| `:data:bank` | `BankProvider`、`StubBankRepository`、空的 `assets/` | 待老王填题库与解析 |
| `:data:store` | `StoreProvider`、`StoreDatabase`（表已建好）、`PasswordHasher`、`StubStoreRepository` | 待老何写判分与存储 |

`core:contract` 是完整的，不需要任何人再动。

---

## 快速开始

```bash
# JDK 17+ / Android SDK（compileSdk 37）；local.properties 里写 sdk.dir
./gradlew :app:assembleDebug
./gradlew :app:installDebug        # 装机看占位页
```

各人只跑自己那一行：

| 谁 | 跑这条 | 改这个目录 |
| --- | --- | --- |
| 老白 | `./gradlew :feature:assembleDebug` | `feature/` |
| 老王 | `./gradlew :data:bank:assembleDebug` | `data/bank/` |
| 老何 | `./gradlew :data:store:assembleDebug` | `data/store/` |
| 组长 | `./gradlew :app:assembleDebug` | `app/` |

---

## 为什么这样切就能各干各的

`core:contract` 已经写死三件事：

- **数据形状**：`ReadQuestion` / `ListenGroup` / `JudgeResult` / `ErrorItem` / `StudyStats` ……
- **接口**：`BankApi`（老王实现）、`StoreApi`（老何实现）、`StudyFacade`（前端调用）
- **规则常量**：`Policy`（+2/+3/+4/+1、51 和 201 两条等级线）、`ModuleType`（1/2/3）

所以老白对着 `StudyFacade` 就能把页面全写完；老王、老何各自实现自己的接口；`app/DefaultStudyFacade` 是唯一装配点，把两边拼起来——谁先写完都能独立编译，最后一起跑。

## 硬规矩

1. 不改 `core/contract` 里的任何签名。要加方法，先在群里说，由组长统一加。
2. 不 import 别人的模块。`feature` 里出现 `cet4.bank.*` 或 `cet4.store.*` 就是写错了。
3. 不新增第三方依赖（三个人共用一份 `gradle/libs.versions.toml`）。
4. 提交前跑一次自己的 `assembleDebug`。

## 文档

- `docs/FACADE.md` —— 装配契约，`StudyFacade` 全量签名、异常码、未登录行为
- `docs/BANK_JSON_CONTRACT.md` —— 题库 JSON 与音频规范
- `docs/DB_SCHEMA.md` —— 五张表、事务边界、迁移约定
- `feature/README.md`、`data/bank/README.md`、`data/store/README.md` —— 各自的开工清单
