<p align="center">
  <b>简体中文</b> | <a href="./README_en.md">English</a> | <a href="./README_zh-TW.md">繁體中文</a>
</p>

# 更多炒股：贷款与热点（1.20.1 Forge 移植版）

一个 Minecraft Java 版（**Forge 1.20.1**）的附属模组，模组 ID `more_stock_loans`，要配合主模组 **共享证券交易所**（`shared_stock_exchange`，同样需要是 1.20.1 Forge 版）一起用。

主模组让全服玩家共享一份股票行情，用等价交换（ProjectE）的 EMC 当钱来炒股：谁买入就推高市值，谁卖出就压低市值，亏光了会背上**负数 EMC**。主模组已经单独发布，**源码不在本仓库**（见下方「本仓库包含什么」）。

这个附属模组在主模组上加了：银行借贷、玩家之间的借贷合同、按游戏日计息、到期自动扣款、逾期与违约惩罚、信用分、强平线；再加上「股市热点」系统 —— 两百多条随机事件驱动股价、公司会换 CEO 甚至被对手挖走、事件与连锁会登上报纸（带新闻插画），装了 MCphone 还能在手机的「应用商店」里下载「贷款」「股市热点」两个 App。

> 本仓库是原 NeoForge 1.21.1 版移植到 **Forge 1.20.1** 的版本，玩法与原版保持一致。上游项目：[more-stock-loans](https://github.com/The-tao9178/more-stock-loans)。

English: A Forge 1.20.1 addon mod, `more_stock_loans`. It requires the base mod `shared_stock_exchange` (a server-wide shared stock market settled in ProjectE EMC, including a negative-EMC penalty), whose source code is not part of this repository — only its published jar is bundled in `libs/` as a compile-time dependency. The addon adds bank loans, player-to-player lending contracts, credit scores, dynamic market events, CEO turnover, a hidden company rating and an in-game newspaper, plus an optional [MCphone](https://github.com/november521/mcphone) app integration.

## 本仓库包含什么

| 路径 | 内容 |
|---|---|
| `src/main/java/` | 附属模组 `more_stock_loans` 的 Java 源码 |
| `src/main/resources/` | 资源：物品模型、贴图、语言文件、配方、成就、银行数据、Mixin 配置 |
| `libs/shared_stock_exchange-1.0.0-r11.jar` | 主模组（1.20.1 Forge 版）的成品 jar，**只用于编译期**，不会被打进附属 jar |
| `libs/mcphone-api-stub.jar` | MCphone 的公开接口桩，**只用于编译期**，不会被打进任何 jar |
| `build.gradle` / `settings.gradle` / `gradle.properties` | 构建脚本（ForgeGradle 6 + MixinGradle），只产出附属模组这一个 jar |
| `.github/workflows/build.yml` | GitHub Actions：推上去自动构建并上传附属 jar |

主模组 `shared_stock_exchange` 的源码不在这个仓库里。附属代码对主模组的引用在编译时从 `libs/shared_stock_exchange-1.0.0-r11.jar` 读取，运行时由玩家自己安装的主模组提供。

## 基本信息

| 项目 | 值 |
|---|---|
| 游戏版本 | Minecraft **1.20.1** |
| 加载器 | **Forge** 47.4.0（加载器：给游戏装模组的底座） |
| Java | 17 |
| 依赖的 Forge 版本 | `1.20.1-47.4.0`（见 `build.gradle`） |
| 模组 ID | `more_stock_loans`（必需主模组 `shared_stock_exchange`） |
| 许可 | MIT |
| 当前版本 | `1.0.0-r75`（见 `build.gradle` 的 `version`） |

## 依赖

- **主模组「共享证券交易所」（必需）**：`shared_stock_exchange`，请装 1.20.1 Forge 移植版（[源码仓库](https://github.com/The-tao9178/Shared-Stock-Exchange/tree/1.20.1forge-%E7%A7%BB%E6%A4%8D%E7%89%88)），本仓库不含它的源码，只带了它的成品 jar 作编译用。附属的 `mods.toml` 把主模组写成必需，**没装主模组就不加载**。
- **等价交换 ProjectE（强烈推荐）**：[ProjectE](https://github.com/sinkillerj/ProjectE) —— 钱就是玩家的 EMC，股价锚定物品 EMC。没装也能跑，主模组会退回内置测试钱包和手写发行价。
- **MCphone（可选）**：[MCphone](https://github.com/november521/mcphone) —— 装了会多出「贷款」「股市热点」两个手机 App，并能在手机书城里看教程书；没装则完全无感，不影响任何原有功能。
- 以上都是**软依赖**（主模组除外）：只通过公开 API 或反射调用，不绑定内部实现；没装 MCphone 时附属的联动代码不加载。

## 安装

1. 把主模组 `shared_stock_exchange-<版本号>.jar` 和本仓库构建出的 `more-stock-loans-<版本号>.jar` 一起放进 `.minecraft/mods`。
2. 联机时**服务端也要各放一份**（行情、贷款账本和新闻由服务器保管，客户端只负责画界面）。
3. 装 MCphone 的话，它的客户端也放在客户端。ProjectE 按要求装即可。

附属只带自己的 class 和资源；**没装主模组就不加载**。

## 玩法速览

### 主模组：共享证券交易所（源码不在本仓库）

让全服玩家共享一份股票行情：买入会推高全服共享的价格，卖出会压低，亏光了会背上负数 EMC。主模组的界面、命令和玩法说明见主模组仓库。

### 附属模组：贷款与热点（本仓库源码）

- 工作台合成 **贷款终端**（4 张纸 + 4 本书 + 1 金锭，摆法如下）、**借钱教程书**（书 + 纸 + 金粒，无序合成）、**股市热点报纸**（8 张纸 + 墨囊）。
  ```
  PBP        P = 纸
  BGB        B = 书
  PBP        G = 金锭
  ```
- **股神模式教程书**没有配方，在创造模式物品栏的「共享证券交易所」那一格（附属把这几样物品都放进了主模组那一格）里拿，或 `/give` 给自己；它讲测试模式和股神面板怎么用。
- **银行借贷**：默认三家银行 —— 乡村互助社、城市商业银行、快闪钱庄，日息 / 期限 / 额度 / 罚息各不同；房主能在「银行规则」页里改数值，或用数据包加自己的银行。
- **玩家借贷**：「玩家借贷」页双向挂单 —— 「我放贷」挂出可借额度和日息等别人接，「我借款」挂出需求等别人出借；支持搜索。
- **利息、期限、还款**：利息按游戏日算（1 天 = 24000 tick，睡不睡觉都一样），到期自动扣款，现金不够会扣成负数；逾期按未还部分收罚息，过了宽限期判违约：禁贷若干游戏日并大幅扣信用分。
- **信用分**：新玩家 700 分起，逾期 / 违约扣分，每天缓慢回升；信用分乘在抵押额度上。
- **强平线**：权益（现金 + 持仓市值）跌破「持仓变现价值 × 强平线比例」时自动卖掉股票，先还贷款，不够的部分记成欠银行的负数；默认 10%，房主可调。
- **股市热点**：约 200 条事件（人事 / 产品 / 资本 / 公关 / 奇闻 / 行业 / 上市退市等分类）按 75 秒左右的间隔随机驱动股价，200+ 条连锁关系让事件互相引发（挖角需要同行业对手、自立门户需要还有 CEO 且市场有空位、收购退市公司等）；公司会换 CEO，旧 CEO 可能被对手挖走。
- **报纸**：事件、CEO 变动和股价反应会登上「股市热点报纸」，带新闻插画（代码绘制，无额外贴图依赖）和公司档案；报纸可在手机上以 App 查看。
- **公司图标 / 界面体验**：默认的 8 家公司各有自己的徽标；选择公司 / 行业是弹窗式列表（可滚动、可搜索、可输数字），股票界面支持搜索、筛选、翻页和图表缩放。
- **隐藏成就**：「一股不剩」（买下一家公司的全部股份）、「扫货全市场」（买光全市场所有上市公司的股份），均为挑战成就。
- **常用命令**：
  - `/loans` 或 `/loans rules` 看两条游戏规则当前状态
  - `/loans rules refund on|off` 开关「删掉未成年退款」
  - `/loans rules mortgage on|off` 开关贷款抵押机制
  - `/loans banks` 看正在营业的银行；`/loans credit` 看自己的信用分与可借额度
  - 需要 OP 2 级或单人存档房主
  - `/stocktest on|off|status` 打开 / 关闭测试模式（OP 2 级），之后报纸右上角出现「股神」面板：改公司实力评级、换 CEO、退市、破产、指定事件、新公司上市、调事件刷新间隔等；`/stocktest list`、`/stocktest clear` 等辅助命令见游戏内提示
- **游戏规则**（也可用游戏自带的 `/gamerule` 改）：
  - `loanDisableRefund`（默认 `false`）：删掉「未成年退款」，设置页按钮消失、`/stock refund` 直接拒绝
  - `loanMortgage`（默认 `true`）：贷款抵押机制，想借钱得先有抵押物（持仓市值 + 手头现金）
- **自定义银行**：在数据包里放 `data/<命名空间>/loans/banks/<名字>.json`，字段见 `src/main/resources/data/more_stock_loans/loans/banks/city.json`（日息、罚息、期限、额度、宽限期、模式等）。

## 从源码构建

需要 JDK 17 和 Gradle 8.12.1（本仓库不含 gradle wrapper，可自行 `gradle wrapper` 生成，或用系统安装的 Gradle）。

```bash
gradle build
```

产物在 `build/libs/`：

- `more-stock-loans-1.0.0-r75.jar`（附属模组）

本仓库只构建附属模组这一个 jar。编译时用 `libs/shared_stock_exchange-1.0.0-r11.jar`（主模组成品 jar）提供主模组的类，它是 `compileOnly`，不会被打进产物。

首次构建会从 Forge Maven 下载开发环境（Forge 1.20.1-47.4.0、MCP 官方映射），需要联网，可能跑几分钟。

## 目录结构

```
src/main/java/cn/blockforge/generated/morestockloans/
  logic/      贷款账本、计息、信用分、强平线、银行市场
  data/       贷款合同、玩家挂单、银行定义与覆盖
  market/     动态公司、热点事件、连锁、CEO、报纸数据、成就
  client/     贷款界面、报纸界面、股神面板、挑选弹窗、筛选、插画
  net/        贷款 / 报纸 / 股神 / 行情面板网络包
  item/       贷款终端、教程书、报纸、股神教程书
  registry/   附属物品与创造标签页
  command/    /loans、/stocktest
  mcphone/    贷款与股市热点两个手机 App
  mixin/      往主模组界面补欠款显示、图标、分页等（不改主模组源码）

src/main/resources/                资源（物品模型、贴图、语言、配方、成就、银行数据）
src/main/resources/more_stock_loans.mixins.json   Mixin 配置
```

资源命名空间是 `more_stock_loans`。主模组 `shared_stock_exchange` 的源码不在此仓库，只有成品 jar 放在 `libs/`。

## 与 MCphone 联动的合规说明

- 只使用 MCphone 公开的 `com.november.mcphone.api.*` 接口层，不碰它的内部实现；通过 Java SPI（`META-INF/services`）注册 App。
- `libs/mcphone-api-stub.jar` 是**仅编译期**使用的接口桩，运行时由玩家自己安装的 MCphone 提供实现，也不会被打进本模组的 jar（`compileOnly`）。
- `libs/shared_stock_exchange-1.0.0-r11.jar` 同样是**仅编译期**依赖，也不会被打进附属的 jar。

## 致谢与声明

- [ProjectE](https://github.com/ProjectE-Team/ProjectE)（等价交换）与 [MCphone](https://github.com/november521/mcphone) 的作者们：本模组与它们联动，但不隶属于它们。
- [Shared Stock Exchange](https://github.com/The-tao9178/Shared-Stock-Exchange)：本模组的必需前置模组。
- 本模组是游戏内的模拟交易玩法，与现实金融产品无关。
- Minecraft 是 Mojang Studios 的商标；本项目与 Mojang / Microsoft 无关。

## 许可

MIT License，详见 [LICENSE](LICENSE)。
