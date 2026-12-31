<p align="center">
  <a href="./README.md">简体中文</a> | <a href="./README_en.md">English</a> | <b>繁體中文</b>
</p>

# 更多炒股：貸款與熱點（1.20.1 Forge 移植版）

一個 Minecraft Java 版的附屬模組（**Forge 1.20.1**），模組 ID `more_stock_loans`，要配合主模組 **共享證券交易所**（`shared_stock_exchange`，同樣需要是 1.20.1 Forge 版）一起用。

主模組讓整個伺服器的玩家共用一份股票行情，用等價交換（ProjectE）的 EMC 當錢來炒股：誰買入就推高市值，誰賣出就壓低市值，虧光了會背上**負數 EMC**。主模組已經單獨發布，**原始碼不在本倉庫**（見下方「本倉庫包含什麼」）。

這個附屬模組在主模組上加了：銀行借貸、玩家之間的借貸合約、按遊戲日計息、到期自動扣款、逾期與違約懲罰、信用分、強平線；再加上「股市熱點」系統 —— 兩百多條隨機事件驅動股價、公司會換 CEO 甚至被對手挖走、事件與連鎖會登上報紙（帶新聞插畫），裝了 MCphone 還能在手機的「應用程式商店」裡下載「貸款」「股市熱點」兩個 App。

> 本倉庫是原 NeoForge 1.21.1 版移植到 **Forge 1.20.1** 的版本，玩法與原版保持一致。上游專案：[more-stock-loans](https://github.com/The-tao9178/more-stock-loans)。

English: A Forge 1.20.1 addon mod, `more_stock_loans`. It requires the base mod `shared_stock_exchange` (a server-wide shared stock market settled in ProjectE EMC, including a negative-EMC penalty), whose source code is not part of this repository — only its published jar is bundled in `libs/` as a compile-time dependency. The addon adds bank loans, player-to-player lending contracts, credit scores, dynamic market events, CEO turnover, a hidden company rating and an in-game newspaper, plus an optional [MCphone](https://github.com/november521/mcphone) app integration.

## 本倉庫包含什麼

| 路徑 | 內容 |
|---|---|
| `src/main/java/` | 附屬模組 `more_stock_loans` 的 Java 原始碼 |
| `src/main/resources/` | 資源：物品模型、貼圖、語言檔、配方、成就、銀行資料、Mixin 設定 |
| `libs/shared_stock_exchange-1.0.0-r11.jar` | 主模組（1.20.1 Forge 版）的成品 jar，**只用於編譯期**，不會被打進附屬 jar |
| `libs/mcphone-api-stub.jar` | MCphone 的公開介面樁，**只用於編譯期**，不會被打進任何 jar |
| `build.gradle` / `settings.gradle` / `gradle.properties` | 建置腳本（ForgeGradle 6 + MixinGradle），只產出附屬模組這一個 jar |
| `.github/workflows/build.yml` | GitHub Actions：推上去自動建置並上傳附屬 jar |

主模組 `shared_stock_exchange` 的原始碼不在這個倉庫裡。附屬程式碼對主模組的引用在編譯時從 `libs/shared_stock_exchange-1.0.0-r11.jar` 讀取，執行時由玩家自己安裝的主模組提供。

## 基本資訊

| 項目 | 值 |
|---|---|
| 遊戲版本 | Minecraft **1.20.1** |
| 載入器 | **Forge** 47.4.0（載入器：讓遊戲能載入模組的基礎） |
| Java | 17 |
| 相依的 Forge 版本 | `1.20.1-47.4.0`（見 `build.gradle`） |
| 模組 ID | `more_stock_loans`（必需主模組 `shared_stock_exchange`） |
| 授權 | MIT |
| 目前版本 | `1.0.0-r75`（見 `build.gradle` 的 `version`） |

## 相依性

- **主模組「共享證券交易所」（必需）**：`shared_stock_exchange`，請裝 1.20.1 Forge 移植版（[原始碼倉庫](https://github.com/The-tao9178/Shared-Stock-Exchange/tree/1.20.1forge-%E7%A7%BB%E6%A4%8D%E7%89%88)），本倉庫不含它的原始碼，只帶了它的成品 jar 作編譯用。附屬的 `mods.toml` 把主模組寫成必需，**沒裝主模組就不載入**。
- **等價交換 ProjectE（強烈推薦）**：[ProjectE](https://github.com/sinkillerj/ProjectE) —— 錢就是玩家的 EMC，股價錨定物品 EMC。沒裝也能跑，主模組會退回內建測試錢包和手寫發行價。
- **MCphone（選用）**：[MCphone](https://github.com/november521/mcphone) —— 裝了會多出「貸款」「股市熱點」兩個手機 App，並能在手機書城裡看教學書；沒裝則完全無感，不影響任何原有功能。
- 以上都是**軟相依**（主模組除外）：只透過公開 API 或反射呼叫，不綁定內部實作；沒裝 MCphone 時附屬的連動程式碼不載入。

## 安裝

1. 把主模組 `shared_stock_exchange-<版本號>.jar` 和本倉庫建置出的 `more-stock-loans-<版本號>.jar` 一起放進 `.minecraft/mods`。
2. 多人連線時**伺服器端也要各放一份**（行情、貸款帳本和新聞由伺服器保管，用戶端只負責畫介面）。
3. 裝 MCphone 的話，它的用戶端也放在用戶端。ProjectE 按要求裝即可。

附屬只帶自己的 class 和資源；**沒裝主模組就不載入**。

## 玩法速覽

### 主模組：共享證券交易所（原始碼不在本倉庫）

讓整個伺服器的玩家共用一份股票行情：買入會推高整個伺服器共用的價格，賣出會壓低，虧光了會背上負數 EMC。主模組的介面、指令和玩法說明見主模組倉庫。

### 附屬模組：貸款與熱點（本倉庫原始碼）

- 工作台合成 **貸款終端**（4 張紙 + 4 本書 + 1 個金錠，擺法如下）、**借錢教學書**（書 + 紙 + 金粒，無序合成）、**股市熱點報紙**（8 張紙 + 墨囊）。
  ```
  PBP        P = 紙
  BGB        B = 書
  PBP        G = 金錠
  ```
- **股神模式教學書**沒有配方，在創造模式物品欄的「共享證券交易所」那一格（附屬把這幾樣物品都放進了主模組那一格）裡拿，或 `/give` 給自己；它講測試模式和股神面板怎麼用。
- **銀行借貸**：預設三家銀行 —— 鄉村互助社、城市商業銀行、快閃錢莊，日息 / 期限 / 額度 / 罰息各不同；房主能在「銀行規則」頁裡改數值，或用資料包加自己的銀行。
- **玩家借貸**：「玩家借貸」頁雙向掛單 —— 「我放貸」掛出可借額度和日息等別人接，「我借款」掛出需求等別人出借；支援搜尋。
- **利息、期限、還款**：利息按遊戲日算（1 天 = 24000 tick，睡不睡覺都一樣），到期自動扣款，現金不夠會扣成負數；逾期按未還部分收罰息，過了寬限期判違約：禁貸若干遊戲日並大幅扣信用分。
- **信用分**：新玩家 700 分起，逾期 / 違約扣分，每天緩慢回升；信用分乘在抵押額度上。
- **強平線**：權益（現金 + 持倉市值）跌破「持倉變現價值 × 強平線比例」時自動賣掉股票，先還貸款，不夠的部分記成欠銀行的負數；預設 10%，房主可調。
- **股市熱點**：約 200 條事件（人事 / 產品 / 資本 / 公關 / 奇聞 / 行業 / 上市退市等分類）按 75 秒左右的間隔隨機驅動股價，200+ 條連鎖關係讓事件互相引發（挖角需要同行業對手、自立門戶需要還有 CEO 且市場有空位、收購退市公司等）；公司會換 CEO，舊 CEO 可能被對手挖走。
- **報紙**：事件、CEO 變動和股價反應會登上「股市熱點報紙」，帶新聞插畫（程式碼繪製，無額外貼圖相依）和公司檔案；報紙可在手機上以 App 查看。
- **公司圖示 / 介面體驗**：預設的 8 家公司各有自己的徽標；選擇公司 / 行業是彈窗式清單（可捲動、可搜尋、可輸數字），股票介面支援搜尋、篩選、翻頁和圖表縮放。
- **隱藏成就**：「一股不剩」（買下一家公司的全部股份）、「掃貨全市場」（買光全市場所有上市公司的股份），均為挑戰成就。
- **常用指令**：
  - `/loans` 或 `/loans rules` 看兩條遊戲規則目前狀態
  - `/loans rules refund on|off` 開關「刪掉未成年退款」
  - `/loans rules mortgage on|off` 開關貸款抵押機制
  - `/loans banks` 看正在營業的銀行；`/loans credit` 看自己的信用分與可借額度
  - 需要 OP 2 級或單人存檔房主
  - `/stocktest on|off|status` 打開 / 關閉測試模式（OP 2 級），之後報紙右上角出現「股神」面板：改公司實力評級、換 CEO、退市、破產、指定事件、新公司上市、調事件刷新間隔等；`/stocktest list`、`/stocktest clear` 等輔助指令見遊戲內提示
- **遊戲規則**（也可用遊戲自帶的 `/gamerule` 改）：
  - `loanDisableRefund`（預設 `false`）：刪掉「未成年退款」，設定頁按鈕消失、`/stock refund` 直接拒絕
  - `loanMortgage`（預設 `true`）：貸款抵押機制，想借錢得先有抵押物（持倉市值 + 手頭現金）
- **自訂銀行**：在資料包裡放 `data/<命名空間>/loans/banks/<名字>.json`，欄位見 `src/main/resources/data/more_stock_loans/loans/banks/city.json`（日息、罰息、期限、額度、寬限期、模式等）。

## 從原始碼建置

需要 JDK 17 和 Gradle 8.12.1（本倉庫不含 gradle wrapper，可自行 `gradle wrapper` 生成，或用系統安裝的 Gradle）。

```bash
gradle build
```

產物在 `build/libs/`：

- `more-stock-loans-1.0.0-r75.jar`（附屬模組）

本倉庫只建置附屬模組這一個 jar。編譯時用 `libs/shared_stock_exchange-1.0.0-r11.jar`（主模組成成品 jar）提供主模組的 class，它是 `compileOnly`，不會被打進產物。

首次建置會從 Forge Maven 下載開發環境（Forge 1.20.1-47.4.0、MCP 官方映射），需要連網，可能跑幾分鐘。

## 目錄結構

```
src/main/java/cn/blockforge/generated/morestockloans/
  logic/      貸款帳本、計息、信用分、強平線、銀行市場
  data/       貸款合約、玩家掛單、銀行定義與覆蓋
  market/     動態公司、熱點事件、連鎖、CEO、報紙資料、成就
  client/     貸款介面、報紙介面、股神面板、挑選彈窗、篩選、插畫
  net/        貸款 / 報紙 / 股神 / 行情面板網路封包
  item/       貸款終端、教學書、報紙、股神教學書
  registry/   附屬物品與創造標籤頁
  command/    /loans、/stocktest
  mcphone/    貸款與股市熱點兩個手機 App
  mixin/      往主模組介面補欠款顯示、圖示、分頁等（不改主模組原始碼）

src/main/resources/                資源（物品模型、貼圖、語言、配方、成就、銀行資料）
src/main/resources/more_stock_loans.mixins.json   Mixin 設定
```

資源命名空間是 `more_stock_loans`。主模組 `shared_stock_exchange` 的原始碼不在此倉庫，只有成品 jar 放在 `libs/`。

## 與 MCphone 連動的合規說明

- 只使用 MCphone 公開的 `com.november.mcphone.api.*` 介面層，不碰它的內部實作；透過 Java SPI（`META-INF/services`）註冊 App。
- `libs/mcphone-api-stub.jar` 是**僅編譯期**使用的介面樁，執行時由玩家自己安裝的 MCphone 提供實作，也不會被打進本模組的 jar（`compileOnly`）。
- `libs/shared_stock_exchange-1.0.0-r11.jar` 同樣是**僅編譯期**相依，也不會被打進附屬的 jar。

## 致謝與聲明

- [ProjectE](https://github.com/ProjectE-Team/ProjectE)（等價交換）與 [MCphone](https://github.com/november521/mcphone) 的作者們：本模組與它們連動，但不隸屬於它們。
- [Shared Stock Exchange](https://github.com/The-tao9178/Shared-Stock-Exchange)：本模組的必需前置模組。
- 本模組是遊戲內的模擬交易玩法，與現實金融產品無關。
- Minecraft 是 Mojang Studios 的商標；本專案與 Mojang / Microsoft 無關。

## 授權

MIT License，詳見 [LICENSE](LICENSE)。
