<p align="center">
  <a href="./README.md">简体中文</a> | <b>English</b> | <a href="./README_zh-TW.md">繁體中文</a>
</p>

# More Stock: Loans & Hot Spots (Shared Stock Exchange Add-on)

An addon mod for Minecraft Java Edition (NeoForge 1.21.1), mod ID `more_stock_loans`. It has to be used together with the base mod **Shared Stock Exchange** (`shared_stock_exchange`).

The base mod gives every player on a server one shared stock market, and uses Equivalent Exchange (ProjectE) EMC as money for trading: whoever buys pushes the market cap up, whoever sells pushes it down, and if you lose it all you end up carrying **negative EMC**. The base mod has already been published separately, and **its source code is not in this repository** (see "What This Repository Contains" below).

On top of the base mod, this addon adds: bank loans, loan contracts between players, interest charged per game day, automatic deduction at maturity, overdue and default penalties, credit scores and a liquidation line; plus a "Stock Hot Spots" system — over two hundred random events drive stock prices, companies change CEOs or even get poached by rivals, events and chains show up in the newspaper (with news illustrations), and if MCphone is installed you can also download two apps, "Loans" and "Stock Hot Spots", from the phone's "App Store".

English: A NeoForge 1.21.1 addon mod, `more_stock_loans`. It requires the base mod `shared_stock_exchange` (a server-wide shared stock market settled in ProjectE EMC, including a negative-EMC penalty), whose source code is not part of this repository — only its published jar is bundled in `libs/` as a compile-time dependency. The addon adds bank loans, player-to-player lending contracts, credit scores, dynamic market events, CEO turnover, a hidden 5-tier company rating and an in-game newspaper, plus an optional [MCphone](https://github.com/november521/mcphone) app integration.

## What This Repository Contains

| Path | Content |
|---|---|
| `src/loans/` | Source code and resources of the addon mod `more_stock_loans` (all of the source code in this repository) |
| `libs/shared_stock_exchange-1.0.0-r66.jar` | The built jar of the base mod (the published version), **compile-time only**, it will not be packaged into the addon jar |
| `libs/mcphone-api-stub.jar` | API stub for MCphone, **compile-time only**, it will not be packaged into any jar |
| `tools/check-mcphone-contract.py` | Self-check script that verifies "we only use MCphone's public API" |
| `build.gradle` / `settings.gradle` / `gradle.properties` | Build scripts; they produce only the single addon mod jar |
| `.github/workflows/build.yml` | GitHub Actions: builds automatically on push and uploads the addon jar |

The source code of the base mod `shared_stock_exchange` has been removed from this repository (the base mod is published separately), and this repository no longer contains it. References to the base mod from the addon code are read at compile time from `libs/shared_stock_exchange-1.0.0-r66.jar`, and at runtime they are provided by the base mod that the player installs.

## Basic Information

| Item | Value |
|---|---|
| Game version | Minecraft **1.21.1** |
| Loader | **NeoForge** 21.1.x (a loader: the foundation that lets the game load mods) |
| Java | 21 |
| Mod ID | `more_stock_loans` (requires the base mod `shared_stock_exchange`) |
| License | MIT |
| Current version | Addon `1.0.0` (see `gradle.properties` and `src/loans/resources/META-INF/neoforge.mods.toml`) |

## Dependencies

- **Base mod "Shared Stock Exchange" (required)**: `shared_stock_exchange`. This repository does not contain its source code and only ships its built jar for compilation; players should install the published release of the base mod. The addon's `mods.toml` declares the base mod as `required`, so **it will not load unless the base mod is installed**.
- **ProjectE / Equivalent Exchange (strongly recommended)**: money is the player's EMC, and stock prices are anchored to item EMC. It also runs without it — the base mod falls back to a built-in test wallet and hand-written issue prices, which makes it convenient to try in singleplayer.
- **MCphone (optional)**: with it installed you get two extra phone apps, "Loans" and "Stock Hot Spots", and you can read tutorial books in the phone's bookstore; without it nothing at all changes and no existing feature is affected.
- All of the above are **soft dependencies** (except the base mod): they are called through reflection and public APIs, with no binding to internal implementations; when MCphone is not installed, the addon's integration code is not loaded.

## Installation

1. Put the published `shared_stock_exchange-<version>.jar` and the `more-stock-loans-<version>.jar` built from this repository together into `.minecraft/mods`.
2. For multiplayer, **the server also needs a copy of each** (market data, the loan ledger and the newspaper are kept by the server; the client only draws the interface).
3. If you install MCphone, put its client side on the client too. Install ProjectE as required.

The addon ships only its own classes and resources; **it will not load unless the base mod is installed**.

## Gameplay Overview

### Base mod: Shared Stock Exchange (not in this repository)

- Craft a **Stock Trading Terminal**, right-click to open the exchange interface, sneak + right-click to open the gameplay handbook (the materials can be looked up in the in-game recipe book / JEI / REI).
- The market interface has candlestick charts, holdings and dividends; buying pushes the server-wide shared price up, and selling pushes it down.
- The interface supports search, filtering by industry / recent gains and losses, paging and zooming the chart; companies change CEOs, and new companies can go public.
- Common chat commands:
  - `/stock list` shows all stocks; `/stock status` shows the overall market
  - `/stock buy <stock> <amount>`, `/stock sell <stock> <amount>`
  - `/stock mine` shows my holdings, `/stock claim` claims dividends
  - `/stock top` shows the leaderboard, `/stock chart <stock>` shows a trend chart from the command line
  - `/stock wallet` checks the balance; `/stock refund` refunds a full liquidation
  - Admin: `/stock interval <seconds>` sets the interval at which the market advances, `/stock debt on|off` toggles the negative EMC penalty, `/stock liquidation on|off` toggles forced liquidation, `/stock clear` resets the market

**How the negative EMC penalty is implemented**: the base mod applies a small Mixin (a runtime bytecode patch) to Equivalent Exchange's transmutation table inventory class, so that when settling it keeps negative EMC instead of clamping it to 0. The whole patch is only loaded when ProjectE is installed, and it only affects the case of "going negative". After trading losses put you into negative EMC, you have to keep selling an equivalent amount of value to get back to 0 — this state persists with the world save and is not reset when you rejoin the game. (This implementation belongs to the base mod; its source code is not in this repository.)

### Addon mod: Loans & Hot Spots (source code in this repository)

- Craft a **Loan Terminal** at a crafting table (paper + book + gold ingot), right-click to open the loan system; there are also a **Borrowing Tutorial Book** (book + paper + gold nugget), a **Stock Hot Spots Newspaper** (right-click to view the latest issue) and a **Stock Guru Mode Tutorial Book**.
- **Bank loans**: three banks by default — Village Mutual, City Commercial Bank and Flash Pawnshop, each with different daily interest / term / credit limit / penalty interest; the host can change the values on the "Bank Rules" page, or add their own banks with a data pack.
- **Player lending**: the "Player Lending" page has two-way orders — "I lend" posts a lendable amount and daily interest for others to take, "I borrow" posts a request for others to fund; search is supported.
- **Interest, term, repayment**: interest is calculated per game day (1 day = 24000 ticks, no matter whether you sleep or not), it is deducted automatically at maturity, and if there is not enough cash it deducts into the negative; overdue loans are charged penalty interest on the unpaid part, and after the grace period it is ruled a default: banned from borrowing for a number of game days and the credit score drops sharply.
- **Credit score**: new players start at 700 points, overdue / default deducts points, and it slowly recovers every day; the credit score is multiplied onto the collateral limit.
- **Liquidation line**: when equity (cash + holdings market value) falls below "holdings liquidation value × liquidation line ratio", stocks are sold automatically to repay the loan first, and whatever is still short is recorded as a negative amount owed to the bank; the default is 10%, adjustable by the host.
- **Stock hot spots**: about 200 events (categories such as personnel / products / capital / PR / oddities / industry / listing and delisting) randomly drive stock prices at intervals of about 75 seconds, and 200+ chain relations let events trigger each other (poaching requires a rival in the same industry, striking out on your own requires a current CEO and a free market slot, acquiring a delisted company, and so on); companies change CEOs, and the old CEO may be poached by a rival.
- **Newspaper**: events, CEO changes and stock price reactions appear in the "Stock Hot Spots Newspaper", with news illustrations (drawn in code, with no extra texture dependency) and company profiles; the newspaper can be viewed as an app on the phone.
- **Company icons / interface experience**: each of the 8 default companies has its own logo; company / industry selection uses pop-up lists (scrollable, searchable, numbers can be typed in), and the stock interface supports search, filtering, paging and chart zooming.
- **Hidden advancements**: "Not a Single Share Left" (buy all shares of one company) and "Sweep the Whole Market" (buy up the shares of every listed company in the whole market), both challenge advancements.
- Common commands:
  - `/loans` or `/loans rules` shows the current state of the two game rules
  - `/loans rules refund on|off` toggles "Remove Underage Refund"
  - `/loans rules mortgage on|off` toggles the loan collateral mechanism
  - `/loans banks` shows the banks currently open; `/loans credit` shows your own credit score and borrowable amount
  - Alias `/loanrules`; requires OP level 2 or being the host of a singleplayer save
  - `/stocktest on|off|status` turns test mode on / off / shows its status (OP level 2); afterwards a "Stock Guru" panel appears in the top right of the newspaper: change company strength ratings, change the CEO, delist, go bankrupt, force an event, list a new company, adjust the event refresh interval and so on; helper commands such as `/stocktest list` and `/stocktest clear` are described by the in-game prompts
- **Game rules** (can also be changed with the game's own `/gamerule`):
  - `loanDisableRefund` (default `false`): removes "Underage Refund", the button disappears from the settings page and `/stock refund` is rejected outright
  - `loanMortgage` (default `true`): the loan collateral mechanism, you need collateral first (holdings market value + cash on hand) if you want to borrow
- **Custom banks**: put `data/<namespace>/loans/banks/<name>.json` in a data pack; for the fields see `src/loans/resources/data/more_stock_loans/loans/banks/city.json` (daily interest, penalty interest, term, credit limit, grace period, mode, etc.)

## Building from Source

Requires JDK 21 and Gradle 8.12.1+ (this repository does not contain a gradle wrapper; you can generate one yourself with `gradle wrapper`, or use a Gradle installed on your system).

```bash
gradle build
```

The output is in `build/libs/`:

- `more-stock-loans-1.0.0.jar` (the addon mod)

This repository only builds the single addon mod jar. At compile time, `libs/shared_stock_exchange-1.0.0-r66.jar` (the base mod's built jar) provides the base mod's classes; it is `compileOnly` and will not be packaged into the output.

The first build downloads the development environment from the NeoForge Maven, so it needs a network connection and may take a few minutes.

## Directory Structure

```
src/loans/java/.../morestockloans/        addon mod
  logic/      loan ledger, interest calculation, credit scores, liquidation line, bank market
  data/       loan contracts, player orders, bank definitions and overrides
  market/     dynamic companies, hot spot events, chains, CEO, newspaper data, advancements
  client/     loan interface, newspaper interface, Stock Guru panel, picker pop-ups, filters, illustrations
  net/        loan / newspaper / Stock Guru / market panel network packets
  item/       loan terminal, tutorial books, newspaper, Stock Guru tutorial book
  registry/   addon items and creative tabs
  command/    /loans, /stocktest
  mcphone/    the two phone apps: Loans and Stock Hot Spots
  mixin/      adds debt display, icons, paging etc. to the base mod's interface (without modifying the base mod's source code)
```

Resources are in `src/loans/resources`, and the resource namespace is `more_stock_loans`. The source code of the base mod `shared_stock_exchange` is not in this repository; only its built jar is placed in `libs/`.

## Compliance Notes on the MCphone Integration

- Only MCphone's public `com.november.mcphone.api.*` interface layer is used, its internal implementation is not touched; apps are registered through Java SPI (`META-INF/services`).
- `libs/mcphone-api-stub.jar` is an interface stub used **at compile time only**; at runtime the implementation is provided by the MCphone that the player installed themselves, and it will not be packaged into this mod's jar either (`compileOnly`).
- `libs/shared_stock_exchange-1.0.0-r66.jar` is likewise a **compile-time-only** dependency, and it will not be packaged into the addon's jar either.
- After changing the integration code, you can run `python3 tools/check-mcphone-contract.py` to self-check: it verifies that we do not reference MCphone internal classes out of bounds, that the SPI registration is intact, and that no classes from the other side are mixed into the output jar.

## Credits and Disclaimers

- The authors of [ProjectE](https://github.com/ProjectE-Team/ProjectE) (Equivalent Exchange) and [MCphone](https://github.com/november521/mcphone): this mod integrates with them but is not affiliated with them.
- This mod's code was written with AI assistance from [AutoMods](https://automods.cn).
- This mod is a simulated trading gameplay inside the game and has nothing to do with real-world financial products.
- Minecraft is a trademark of Mojang Studios; this project is not affiliated with Mojang / Microsoft.

## License

MIT License, see [LICENSE](LICENSE) for details.
