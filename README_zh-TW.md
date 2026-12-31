<p align="center">
  <a href="./README.md">简体中文</a> | <a href="./README_en.md">English</a> | <b>繁體中文</b>
</p>

# 更多炒股：貸款與熱點（Shared Stock Exchange 附屬）

一個 Minecraft Java 版（NeoForge 1.21.1）的附屬模組，模組 ID `more_stock_loans`，要配合主模組 **共享證券交易所**（`shared_stock_exchange`）一起用。

主模組讓整個伺服器的玩家共用一份股票行情，用等價交換（ProjectE）的 EMC 當錢來炒股：誰買入就推高市值，誰賣出就壓低市值，虧光了會背上**負數 EMC**。主模組已經單獨發布，**原始碼不在本倉庫**（見下方「本倉庫包含什麼」）。

這個附屬模組在主模組上加了：銀行借貸、玩家之間的借貸合約、按遊戲日計息、到期自動扣款、逾期與違約懲罰、信用分、強平線；再加上「股市熱點」系統 —— 兩百多條隨機事件驅動股價、公司會換 CEO 甚至被對手挖走、事件與連鎖會登上報紙（帶新聞插畫），裝了 MCphone 還能在手機的「應用程式商店」裡下載「貸款」「股市熱點」兩個 App。

English: A NeoForge 1.21.1 addon mod, `more_stock_loans`. It requires the base mod `shared_stock_exchange` (a server-wide shared stock market settled in ProjectE EMC, including a negative-EMC penalty), whose source code is not part of this repository — only its published jar is bundled in `libs/` as a compile-time dependency. The addon adds bank loans, player-to-player lending contracts, credit scores, dynamic market events, CEO turnover, a hidden 5-tier company rating and an in-game newspaper, plus an optional [MCphone](https://github.com/november521/mcphone) app integration.

## 本倉庫包含什麼

| 路徑 | 內容 |
|---|---|
| `src/loans/` | 附屬模組 `more_stock_loans` 的原始碼與資源（本倉庫的全部原始碼） |
| `libs/shared_stock_exchange-1.0.0-r66.jar` | 主模組的成品 jar（已發布版本），**只用於編譯期**，不會被打進附屬 jar |
| `libs/mcphone-api-stub.jar` | MCphone 的介面樁，**只用於編譯期**，不會被打進任何 jar |
| `tools/check-mcphone-contract.py` | 檢查「我們只用了 MCphone 公開介面」的自檢腳本 |
| `build.gradle` / `settings.gradle` / `gradle.properties` | 建置腳本，只產出附屬模組這一個 jar |
| `.github/workflows/build.yml` | GitHub Actions：推上去自動建置並上傳附屬 jar |

主模組 `shared_stock_exchange` 的原始碼已經從這個倉庫剔除（主模組已單獨發布），本倉庫不再包含它。附屬程式碼裡對主模組的引用在編譯時從 `libs/shared_stock_exchange-1.0.0-r66.jar` 讀取，執行時由玩家自己安裝的主模組提供。

## 基本資訊

| 項目 | 值 |
|---|---|
| 遊戲版本 | Minecraft **1.21.1** |
| 載入器 | **NeoForge** 21.1.x（載入器：讓遊戲能載入模組的基礎） |
| Java | 21 |
| 模組 ID | `more_stock_loans`（必需主模組 `shared_stock_exchange`） |
| 授權 | MIT |
| 目前版本 | 附屬 `1.0.0`（見 `gradle.properties` 與 `src/loans/resources/META-INF/neoforge.mods.toml`） |

## 相依性

- **主模組「共享證券交易所」（必需）**：`shared_stock_exchange`，本倉庫不含它的原始碼，只帶了它的成品 jar 作編譯用；玩家請安裝主模組發布版。附屬的 `mods.toml` 把主模組寫成 `required`，**沒裝主模組就不載入**。
- **等價交換 ProjectE（強烈推薦）**：錢就是玩家的 EMC，股價錨定物品 EMC。沒裝也能跑 —— 主模組退回內建測試錢包和手寫發行價，方便單人體驗。
- **MCphone（選用）**：裝了會多出「貸款」「股市熱點」兩個手機 App，並能在手機書城裡看教學書；沒裝則完全無感，不影響任何原有功能。
- 以上都是**軟相依**（主模組除外）：透過反射和公開 API 呼叫，不綁定內部實作；沒裝 MCphone 時附屬的連動程式碼不載入。

## 安裝

1. 把已發布的 `shared_stock_exchange-<版本號>.jar` 和本倉庫建置出的 `more-stock-loans-<版本號>.jar` 一起放進 `.minecraft/mods`。
2. 多人連線時**伺服器端也要各放一份**（行情、貸款帳本和新聞由伺服器保管，用戶端只負責畫介面）。
3. 裝 MCphone 的話，它的用戶端也放在用戶端。ProjectE 按要求裝即可。

附屬只帶自己的 class 和資源；**沒裝主模組就不載入**。

## 玩法速覽

### 主模組：共享證券交易所（不在本倉庫）

- 合成 **股票交易終端**，右鍵開啟交易所介面，潛行右鍵開啟玩法手冊（材料在遊戲內配方書 / JEI / REI 裡可查）。
- 行情介面有 K 線圖、持倉、股利；買入會推高整個伺服器共用的價格，賣出會壓低。
- 介面支援搜尋、按產業/近期漲跌篩選、分頁和放大圖表；公司會換 CEO，新公司可以上市。
- 常用聊天指令：
  - `/stock list` 看全部股票；`/stock status` 看大盤
  - `/stock buy <股票> <數量>`、`/stock sell <股票> <數量>`
  - `/stock mine` 我的持倉，`/stock claim` 領股利
  - `/stock top` 排行榜，`/stock chart <股票>` 指令列看走勢圖
  - `/stock wallet` 查餘額；`/stock refund` 清倉退款
  - 管理員：`/stock interval <秒>` 行情推進間隔，`/stock debt on|off` 負 EMC 懲罰開關，`/stock liquidation on|off` 強平開關，`/stock clear` 重置行情

**負數 EMC 懲罰怎麼實作**：主模組對等價交換的轉化桌庫存類別打了一個小 Mixin（執行時位元組碼補丁），讓它在結算時保留負數 EMC 而不是抹成 0。整個補丁只在裝了 ProjectE 時載入，且只影響「往負數走」這一種情況。炒股虧成負數後，得持續賣出等量價值才能回到 0 —— 這個狀態會隨世界存檔持久化，重進遊戲不重置。（這段實作屬於主模組，原始碼不在此倉庫。）

### 附屬模組：貸款與熱點（本倉庫原始碼）

- 工作台合成 **貸款終端**（紙 + 書 + 金錠），右鍵開啟貸款系統；另有 **借錢教學書**（書 + 紙 + 金粒）、**股市熱點報紙**（右鍵看最新一期）、**股神模式教學書**。
- **銀行借貸**：預設三家銀行 —— 鄉村互助社、城市商業銀行、快閃錢莊，日息 / 期限 / 額度 / 罰息各不同；房主能在「銀行規則」頁裡改數值，或用資料包加自己的銀行。
- **玩家借貸**：「玩家借貸」頁雙向掛單 —— 「我放貸」掛出可借額度和日息等別人接，「我借款」掛出需求等別人出借；支援搜尋。
- **利息、期限、還款**：利息按遊戲日算（1 天 = 24000 tick，睡不睡覺都一樣），到期自動扣款，現金不夠會扣成負數；逾期按未還部分收罰息，過了寬限期判違約：禁貸若干遊戲日並大幅扣信用分。
- **信用分**：新玩家 700 分起，逾期 / 違約扣分，每天緩慢回升；信用分乘在抵押額度上。
- **強平線**：權益（現金 + 持倉市值）跌破「持倉變現價值 × 強平線比例」時自動賣掉股票，先還貸款，不夠的部分記成欠銀行的負數；預設 10%，房主可調。
- **股市熱點**：約 200 條事件（人事 / 產品 / 資本 / 公關 / 奇聞 / 產業 / 上市下市等分類）按 75 秒左右的間隔隨機驅動股價，200+ 條連鎖關係讓事件互相引發（挖角需要同產業對手、自立門戶需要還有 CEO 且市場有空位、收購下市公司等）；公司會換 CEO，舊 CEO 可能被對手挖走。
- **報紙**：事件、CEO 變動和股價反應會登上「股市熱點報紙」，帶新聞插畫（程式碼繪製，無額外貼圖依賴）和公司檔案；報紙可在手機上以 App 查看。
- **公司圖示 / 介面體驗**：預設的 8 家公司各有自己的徽標；選擇公司 / 產業是彈窗式清單（可捲動、可搜尋、可輸數字），股票介面支援搜尋、篩選、翻頁和圖表縮放。
- **隱藏成就**：「一股不剩」（買下一家公司的全部股份）、「掃貨全市場」（買光全市場所有上市公司的股份），均為挑戰成就。
- 常用指令：
  - `/loans` 或 `/loans rules` 看兩條遊戲規則目前狀態
  - `/loans rules refund on|off` 開關「刪掉未成年退款」
  - `/loans rules mortgage on|off` 開關貸款抵押機制
  - `/loans banks` 看正在營業的銀行；`/loans credit` 看自己的信用分與可借額度
  - 別名 `/loanrules`；需要 OP 2 級或單人存檔房主
  - `/stocktest on|off|status` 開啟 / 關閉測試模式（OP 2 級），之後報紙右上角出現「股神」面板：改公司實力評級、換 CEO、下市、破產、指定事件、新公司上市、調事件刷新間隔等；`/stocktest list`、`/stocktest clear` 等輔助指令見遊戲內提示
- **遊戲規則**（也可用遊戲自帶的 `/gamerule` 改）：
  - `loanDisableRefund`（預設 `false`）：刪掉「未成年退款」，設定頁按鈕消失、`/stock refund` 直接拒絕
  - `loanMortgage`（預設 `true`）：貸款抵押機制，想借錢得先有抵押物（持倉市值 + 手頭現金）
- **自訂銀行**：在資料包裡放 `data/<命名空間>/loans/banks/<名字>.json`，欄位見 `src/loans/resources/data/more_stock_loans/loans/banks/city.json`（日息、罰息、期限、額度、寬限期、模式等）。

## 從原始碼建置

需要 JDK 21 和 Gradle 8.12.1+（本倉庫不含 gradle wrapper，可自行 `gradle wrapper` 產生，或用系統安裝的 Gradle）。

```bash
gradle build
```

產物在 `build/libs/`：

- `more-stock-loans-1.0.0.jar`（附屬模組）

本倉庫只建置附屬模組這一個 jar。編譯時用 `libs/shared_stock_exchange-1.0.0-r66.jar`（主模組成品 jar）提供主模組的類別，它是 `compileOnly`，不會被打進產物。

首次建置會從 NeoForge Maven 下載開發環境，需要連網，可能跑幾分鐘。

## 目錄結構

```
src/loans/java/.../morestockloans/        附屬模組
  logic/      貸款帳本、計息、信用分、強平線、銀行市場
  data/       貸款合約、玩家掛單、銀行定義與覆寫
  market/     動態公司、熱點事件、連鎖、CEO、報紙資料、成就
  client/     貸款介面、報紙介面、股神面板、挑選彈窗、篩選、插畫
  net/        貸款 / 報紙 / 股神 / 行情面板網路封包
  item/       貸款終端、教學書、報紙、股神教學書
  registry/   附屬物品與創造標籤頁
  command/    /loans、/stocktest
  mcphone/    貸款與股市熱點兩個手機 App
  mixin/      往主模組介面補欠款顯示、圖示、分頁等（不改主模組原始碼）
```

資源在 `src/loans/resources`，資源命名空間是 `more_stock_loans`。主模組 `shared_stock_exchange` 的原始碼不在此倉庫，只有成品 jar 放在 `libs/`。

## 與 MCphone 連動的合規說明

- 只使用 MCphone 公開的 `com.november.mcphone.api.*` 介面層，不碰它的內部實作；透過 Java SPI（`META-INF/services`）註冊 App。
- `libs/mcphone-api-stub.jar` 是**僅編譯期**使用的介面樁，執行時由玩家自己安裝的 MCphone 提供實作，也不會被打進本模組的 jar（`compileOnly`）。
- `libs/shared_stock_exchange-1.0.0-r66.jar` 同樣是**僅編譯期**相依，也不會被打進附屬的 jar。
- 改了連動程式碼後，可執行 `python3 tools/check-mcphone-contract.py` 自檢：它會檢查我們沒有越界引用 MCphone 內部類別、SPI 註冊完好、產物 jar 裡沒有混入對方的類別。

## 致謝與聲明

- [ProjectE](https://github.com/ProjectE-Team/ProjectE)（等價交換）與 [MCphone](https://github.com/november521/mcphone) 的作者們：本模組與它們連動，但不隸屬於它們。
- 本模組程式碼由 [AutoMods](https://automods.cn) AI 協助編寫。
- 本模組是遊戲內的模擬交易玩法，與現實金融產品無關。
- Minecraft 是 Mojang Studios 的商標；本專案與 Mojang / Microsoft 無關。

## 授權

MIT License，詳見 [LICENSE](LICENSE)。
