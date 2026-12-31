<p align="center">
  <a href="./README.md">简体中文</a> | <b>English</b> | <a href="./README_zh-TW.md">繁體中文</a>
</p>

# More Stock: Loans & Hot Spots (1.20.1 Forge Port)

A Minecraft Java Edition mod (add-on) for **Forge 1.20.1**, mod ID `more_stock_loans`, which must be used together with the base mod **Shared Stock Exchange** (`shared_stock_exchange`, also the 1.20.1 Forge edition).

The base mod gives all players on a server one shared stock market and uses the EMC of ProjectE (Equivalent Exchange) as money: whoever buys pushes the market value up, whoever sells pushes it down, and losing everything leaves you with **negative EMC**. The base mod is released separately; **its source code is not in this repository** (see "What this repository contains" below).

This add-on adds to the base mod: bank loans, player-to-player loan contracts, interest per game day, automatic deduction at maturity, overdue and default penalties, credit score, and a liquidation line; plus a "market hot spots" system — over two hundred random events drive stock prices, companies change CEOs and can even have them poached by rivals, and events and their chains make it into the newspaper (with news illustrations). With MCphone installed you can also download the "Loans" and "Market Hot Spots" apps from the phone's "App Store".

> This repository is the port of the original NeoForge 1.21.1 version to **Forge 1.20.1**, with the same gameplay as the original. Upstream project: [more-stock-loans](https://github.com/The-tao9178/more-stock-loans).

English: A Forge 1.20.1 addon mod, `more_stock_loans`. It requires the base mod `shared_stock_exchange` (a server-wide shared stock market settled in ProjectE EMC, including a negative-EMC penalty), whose source code is not part of this repository — only its published jar is bundled in `libs/` as a compile-time dependency. The addon adds bank loans, player-to-player lending contracts, credit scores, dynamic market events, CEO turnover, a hidden company rating and an in-game newspaper, plus an optional [MCphone](https://github.com/november521/mcphone) app integration.

## What this repository contains

| Path | Contents |
|---|---|
| `src/main/java/` | Java source of the add-on mod `more_stock_loans` |
| `src/main/resources/` | Resources: item models, textures, language files, recipes, advancements, bank data, Mixin config |
| `libs/shared_stock_exchange-1.0.0-r11.jar` | The finished jar of the base mod (1.20.1 Forge edition), **compile-time only**, not shaded into the add-on jar |
| `libs/mcphone-api-stub.jar` | Public API stub of MCphone, **compile-time only**, not shaded into any jar |
| `build.gradle` / `settings.gradle` / `gradle.properties` | Build scripts (ForgeGradle 6 + MixinGradle), producing only the single add-on mod jar |
| `.github/workflows/build.yml` | GitHub Actions: builds and uploads the add-on jar automatically when pushed |

The source code of the base mod `shared_stock_exchange` is not in this repository. The add-on's references to the base mod are resolved at compile time from `libs/shared_stock_exchange-1.0.0-r11.jar`, and at runtime are provided by the base mod that players install themselves.

## Basic information

| Item | Value |
|---|---|
| Game version | Minecraft **1.20.1** |
| Loader | **Forge** 47.4.0 (loader: the base that lets the game load mods) |
| Java | 17 |
| Required Forge version | `1.20.1-47.4.0` (see `build.gradle`) |
| Mod ID | `more_stock_loans` (requires the base mod `shared_stock_exchange`) |
| License | MIT |
| Current version | `1.0.0-r75` (see `version` in `build.gradle`) |

## Dependencies

- **Base mod "Shared Stock Exchange" (required)**: `shared_stock_exchange` — install the 1.20.1 Forge port ([source repository](https://github.com/The-tao9178/Shared-Stock-Exchange/tree/1.20.1forge-%E7%A7%BB%E6%A4%8D%E7%89%88)). This repository does not contain its source; it only ships its finished jar for compilation. The add-on's `mods.toml` declares the base mod as required, so **it will not load without the base mod**.
- **ProjectE (strongly recommended)**: [ProjectE](https://github.com/sinkillerj/ProjectE) — money is the player's EMC, and stock prices are anchored to item EMC. It still works without it; the base mod falls back to a built-in test wallet and hand-written issue prices.
- **MCphone (optional)**: [MCphone](https://github.com/november521/mcphone) — with it installed you get two extra phone apps, "Loans" and "Market Hot Spots", and the tutorial book can be read in the phone's bookstore; without it there is no effect at all and no existing functionality is affected.
- All of the above are **soft dependencies** (the base mod excepted): they are only called through public APIs or reflection, without binding to internal implementations; when MCphone is not installed, the add-on's integration code is not loaded.

## Installation

1. Put the base mod `shared_stock_exchange-<version>.jar` and the `more-stock-loans-<version>.jar` built from this repository into `.minecraft/mods` together.
2. For multiplayer, **put a copy of each on the server as well** (market data, the loan ledger and the newspaper are kept by the server; the client only draws the UI).
3. If you use MCphone, put its client on the client too. Install ProjectE as required.

The add-on only ships its own classes and resources; **it will not load without the base mod**.

## Gameplay overview

### Base mod: Shared Stock Exchange (source not in this repository)

Gives all players on a server one shared stock market: buying pushes up the server-wide price, selling pushes it down, and losing everything leaves you with negative EMC. See the base mod's repository for its screens, commands and gameplay explanation.

### Add-on mod: Loans & Hot Spots (source is in this repository)

- Craft at a crafting table: the **Loan Terminal** (4 paper + 4 books + 1 gold ingot, arranged as below), the **Borrowing Tutorial Book** (book + paper + gold nugget, shapeless recipe), and the **Market Hot Spots Newspaper** (8 paper + ink sac).
  ```
  PBP        P = Paper
  BGB        B = Book
  PBP        G = Gold Ingot
  ```
- The **Stock God Mode Tutorial Book** has no recipe; take it from the "Shared Stock Exchange" tab of the creative inventory (the add-on puts all these items into the base mod's tab), or `/give` it to yourself. It explains how to use test mode and the Stock God panel.
- **Bank loans**: three banks by default — Village Mutual, City Commercial Bank and Flash Loan Shoppe, each with different daily interest / term / limit / penalty interest; the world host can change the values on the "Bank Rules" page, or add custom banks with a datapack.
- **Player lending**: two-way listings on the "Player Lending" page — "I lend" posts an available amount and daily interest waiting for someone to take it, "I borrow" posts a request waiting for someone to lend; search is supported.
- **Interest, term, repayment**: interest is counted per game day (1 day = 24000 ticks, whether you sleep or not); at maturity the money is deducted automatically, and if cash is insufficient it is deducted into the negative; overdue loans charge penalty interest on the unpaid part, and after the grace period a default is declared: you are banned from borrowing for several game days and lose a large amount of credit score.
- **Credit score**: new players start at 700 points; overdue / default subtracts points, and it slowly recovers every day; the credit score is multiplied into the mortgage limit.
- **Liquidation line**: when equity (cash + position market value) falls below "position liquidation value × liquidation line ratio", stocks are sold automatically to repay the loan first, and any shortfall is recorded as a negative amount owed to the bank; the default is 10%, adjustable by the world host.
- **Market hot spots**: about 200 events (categories such as personnel / product / capital / PR / oddities / industry / listing and delisting) randomly drive stock prices at intervals of roughly 75 seconds, and 200+ chain relations let events trigger each other (poaching requires a rival in the same industry, starting your own company requires an existing CEO and an open slot in the market, acquiring a delisted company, etc.); companies change CEOs, and the old CEO may be poached by a rival.
- **Newspaper**: events, CEO changes and stock price reactions are printed in the "Market Hot Spots Newspaper", with news illustrations (drawn in code, no extra texture dependency) and company profiles; the newspaper can also be viewed on the phone as an app.
- **Company icons / UI experience**: the 8 default companies each have their own emblem; choosing a company / industry uses a popup list (scrollable, searchable, number entry allowed), and the stock screen supports search, filtering, paging and chart zoom.
- **Hidden advancements**: "Not a Single Share Left" (buy all shares of one company) and "Market Sweep" (buy all shares of every listed company on the market), both challenge advancements.
- **Common commands**:
  - `/loans` or `/loans rules` shows the current state of the two game rules
  - `/loans rules refund on|off` toggles "delete minor refund"
  - `/loans rules mortgage on|off` toggles the loan mortgage mechanic
  - `/loans banks` shows the banks currently open; `/loans credit` shows your own credit score and borrowing limit
  - Requires OP level 2 or the host of a singleplayer world
  - `/stocktest on|off|status` turns test mode on / off (OP level 2); afterwards a "Stock God" panel appears at the top-right of the newspaper: change company strength ratings, change CEO, delist, go bankrupt, force events, list a new company, adjust the event refresh interval, etc.; for helper commands such as `/stocktest list` and `/stocktest clear`, see the in-game hints
- **Game rules** (can also be changed with the game's own `/gamerule`):
  - `loanDisableRefund` (default `false`): deletes "minor refund"; the settings page button disappears and `/stock refund` is rejected outright
  - `loanMortgage` (default `true`): the loan mortgage mechanic — to borrow money you first need collateral (position market value + cash on hand)
- **Custom banks**: put `data/<namespace>/loans/banks/<name>.json` in a datapack; for the fields see `src/main/resources/data/more_stock_loans/loans/banks/city.json` (daily interest, penalty interest, term, limit, grace period, mode, etc.).

## Building from source

Requires JDK 17 and Gradle 8.12.1 (this repository does not include a gradle wrapper; generate one with `gradle wrapper` yourself, or use a system-installed Gradle).

```bash
gradle build
```

The output goes to `build/libs/`:

- `more-stock-loans-1.0.0-r75.jar` (the add-on mod)

This repository builds only the single add-on jar. At compile time, `libs/shared_stock_exchange-1.0.0-r11.jar` (the finished base mod jar) provides the base mod's classes; it is `compileOnly` and is not shaded into the output.

The first build downloads the development environment from Forge Maven (Forge 1.20.1-47.4.0, official MCP mappings), which needs network access and may take a few minutes.

## Directory structure

```
src/main/java/cn/blockforge/generated/morestockloans/
  logic/      Loan ledger, interest, credit score, liquidation line, bank market
  data/       Loan contracts, player listings, bank definitions and overrides
  market/     Dynamic companies, hot-spot events, chains, CEO, newspaper data, advancements
  client/     Loan screen, newspaper screen, Stock God panel, picker popups, filtering, illustrations
  net/        Loan / newspaper / Stock God / market panel network packets
  item/       Loan terminal, tutorial book, newspaper, Stock God tutorial book
  registry/   Add-on items and creative tab
  command/    /loans, /stocktest
  mcphone/    The two phone apps: Loans and Market Hot Spots
  mixin/      Patches into the base mod's screens for debt display, icons, paging, etc. (without modifying the base mod's source)

src/main/resources/                Resources (item models, textures, language files, recipes, advancements, bank data)
src/main/resources/more_stock_loans.mixins.json   Mixin config
```

The resource namespace is `more_stock_loans`. The source of the base mod `shared_stock_exchange` is not in this repository; only its finished jar is placed in `libs/`.

## Compliance notes on the MCphone integration

- Only the public interface layer `com.november.mcphone.api.*` of MCphone is used, without touching its internal implementation; apps are registered through Java SPI (`META-INF/services`).
- `libs/mcphone-api-stub.jar` is an interface stub used **only at compile time**; at runtime the implementation is provided by the MCphone that players install themselves, and it is not shaded into this mod's jar (`compileOnly`).
- `libs/shared_stock_exchange-1.0.0-r11.jar` is likewise a **compile-time-only** dependency and is not shaded into the add-on jar.

## Acknowledgements and disclaimer

- The authors of [ProjectE](https://github.com/ProjectE-Team/ProjectE) (Equivalent Exchange) and [MCphone](https://github.com/november521/mcphone): this mod integrates with them but is not affiliated with them.
- [Shared Stock Exchange](https://github.com/The-tao9178/Shared-Stock-Exchange): the required prerequisite mod for this mod.
- This mod is an in-game simulated trading game and has nothing to do with real-world financial products.
- Minecraft is a trademark of Mojang Studios; this project is not affiliated with Mojang / Microsoft.

## License

MIT License, see [LICENSE](LICENSE) for details.
