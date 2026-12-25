# RandomFishing 隨機釣魚

[中文](#中文) | [English](#english)

支援 Paper、Spigot 26.3｜Supports Paper and Spigot 26.3

作者 Author：qian2

![特殊魚 Special fish](docs/fish.png)

## 中文

釣魚會釣到更多東西：特別的魚、一封信、一群苦力怕，或是一頭很大的牛。

原版釣得到的東西都還釣得到，大約七成的竿就是原版漁獲，機率也沒改。玩家不用裝任何東西。拔掉插件後，釣到的魚照樣能吃能烤，存檔不受影響。

### 特色

**看浮標決定拉不拉**

一竿只會上來一種東西，咬鉤前看浮標就知道：

| 徵兆 | 可能是 |
| --- | --- |
| 普通水花 | 原版漁獲 |
| 泡泡很密 | 特殊魚，特別密就是大魚 |
| 冒煙、嘶嘶聲 | TNT 這類會爆的 |
| 浮標周圍水色變暗 | 怪物 |
| 發亮 | 驚喜 |
| 水面一圈光，全服都聽到聲音 | 別放手 |
| 音符和紫煙 | 離譜的東西 |

覺得不對勁就不要拉，或切換快捷欄斷線。

**釣得到什麼**

- 159 種特殊魚：每種地形都有自己的魚，也看時間和天氣，每條都有體長
- 20 種威脅：TNT、沒有人的靴子、電鰻、海妖的歌、深海巨物……
- 17 種驚喜：瓶中信、魚群、偷魚賊、漁夫的便當……
- 13 種離譜的東西：苦力怕團體票、超巨大河豚、另一個你……
- 魚線會真的勾在釣上來的生物身上，再收一次竿可以把牠扯過來

**圖鑑**

- 打 `/fishing` 翻開一本書，記錄你釣過最大的、遇過的每件事
- 照地點分章，沒釣過的會提示哪裡找得到
- 有實體書：跟魚販買，或蹲下對漁夫村民右鍵買。給別人或放講台上，大家都能翻你的紀錄
- 打 `/fishing here` 看現在腳下這裡釣得到什麼
- 收集到 10、25、50、80、120 種和全部都有獎勵

![圖鑑 Fishing book](docs/book.png)

**放心玩**

- 怪物、TNT、鐵砧都不會破壞方塊，也不傷動物、村民和擺設
- 特別的東西只在開放水域出現，自動釣魚機維持原版產出
- 瓶中信的箱子只埋在自然地面，會避開建築，還能自己畫禁區

**換東西**

- 對漁夫村民蹲下右鍵，或拿著特殊魚右鍵，就能換魚餌、難找的原版物品和裝備
- 平常的右鍵還是原版交易，村民沒有被改動
- 大魚拿在手上右鍵直接交，越大換越好

**搭配旅行商團（不裝也可以）**

- 裝了 [RandomCaravan](https://github.com/laqian2/RandomCaravan) 2.19.0 以上，商團會多一位魚販
- 頭上會飄著這趟特別想收的魚，那一種只要一半的量
- 他不給綠寶石，換的是盲盒、護身符、詞條裝備這些東西
- 獎品也會多出商團的商品

### 安裝

1. 把 `release/RandomFishing.jar` 放進伺服器的 `plugins` 資料夾
2. 重開伺服器，設定檔會自動產生
3. 去釣魚

預設是繁體中文。想換英文就把 `config.yml` 的 `language` 改成 `en_us`。

### 更新

有新版時會通知管理員。打 `/fishing update` 下載，重開伺服器就會換上。設定檔會自動更新，你改過的地方會保留。

想全自動就把 `config.yml` 的 `updates` 改成 `auto`，不想連網檢查就改成 `off`。檢查時只會連到 GitHub，不會傳送伺服器的資料。

### 指令

| 指令 | 用途 |
| --- | --- |
| `/fishing` | 翻開圖鑑 |
| `/fishing help` | 列出指令，點了就執行 |
| `/fishing here` | 這裡現在釣得到什麼 |
| `/fishing top` | 全服最大紀錄 |

管理員（權限 `fishing.admin`，預設是 OP）：

| 指令 | 用途 |
| --- | --- |
| `/fishing test <事件>` | 馬上發生一件事，按 Tab 可以選 |
| `/fishing next <魚或事件>` | 指定你下一竿釣到什麼 |
| `/fishing give <東西> [數量]` | 拿魚、魚餌或物品 |
| `/fishing update` | 檢查並下載新版 |
| `/fishing reload` | 重新載入設定檔 |

`test`、`next`、`give` 後面不寫東西，會在聊天列出全部選項，點名字就好。

![指令說明 Commands](docs/commands.png)

不想讓某些人釣到這些東西，就拿掉他們的 `fishing.use` 權限。

### 設定檔

- `config.yml`：機率、傷害、開關，看這個就夠了
- `fish.yml`、`events.yml`、`trades.yml`：魚、奇遇、魚販，照格式就能加自己的
- `advanced.yml`：地點、魚餌、瓶中信、圖鑑獎勵、文字

更多說明：[魚和奇遇總表](docs/ITEMS.md)、[自訂說明](docs/CUSTOMIZE.md)、[更新紀錄](CHANGELOG.md)

## English

Fishing brings up more than fish: rare species, a letter, a crowd of creepers, or one very large cow.

Everything from vanilla fishing can still be caught. About 70% of casts are plain vanilla catches with the usual odds. Players install nothing, and your catches can still be eaten and cooked if the plugin is removed. Your world is not affected.

### Features

**Read the bobber**

Each cast brings up one thing, and the bobber tells you what before the bite:

| Sign | Probably |
| --- | --- |
| Plain splash | Vanilla catch |
| Thick bubbles | Special fish. Extra thick means a big one |
| Smoke and hissing | TNT or something else explosive |
| Water darkens around the bobber | Monsters |
| A glow | A surprise |
| A ring of light, and a sound the whole server hears | Do not let go |
| Notes and purple smoke | Something absurd |

Don't like it? Don't reel in, or switch hotbar slots to cut the line.

**What you can catch**

- 159 special fish. Every kind of terrain has its own, some only at certain times or weather, each with its own length
- 20 threats: TNT, empty boots, an electric eel, a siren song, a giant of the deep...
- 17 surprises: a letter in a bottle, a fish school, a fish thief, a fisher's lunch...
- 13 absurdities: a creeper group ticket, a gigantic pufferfish, another you...
- The line stays hooked to whatever creature you caught. Reel again to yank it

**The fishing book**

- `/fishing` opens a book with your biggest catches and everything you have met
- Split by place, with hints for fish you have not caught
- Buy it as a real item from the fishmonger or a fisherman villager (sneak and right-click). Hand it over or put it on a lectern, and anyone can read your catches
- `/fishing here` shows what is biting where you stand
- Rewards at 10, 25, 50, 80, 120 and all kinds

**Safe for your builds**

- Mobs, TNT and anvils never break blocks or hurt animals, villagers and decorations
- Extras appear only in open water, so fish farms keep vanilla loot
- Letter chests are buried only in natural ground, away from builds, and you can mark areas to keep out of

**Trading**

- Sneak and right-click a fisherman villager, or right-click holding a special fish, to trade for bait, hard-to-find vanilla items and gear
- A normal right-click still opens vanilla trades. The villager is not changed
- Hand in big fish by right-clicking with one. Bigger is better

**With the caravan (optional)**

- With [RandomCaravan](https://github.com/laqian2/RandomCaravan) 2.19.0 or newer, a fishmonger travels along
- The fish he wants most floats above his head, and he takes it at half the amount
- He pays in blind boxes, charms and rolled gear instead of emeralds
- Prizes include caravan goods too

### Install

1. Put `release/RandomFishing.jar` in your server's `plugins` folder
2. Restart the server. The settings files are created for you
3. Go fishing

The default language is Traditional Chinese. For English, set `language: en_us` in `config.yml` and type `/fishing reload`.

### Updating

Admins are told when a new version comes out. Type `/fishing update` to download it, then restart the server. Settings update themselves and keep your changes.

For fully automatic downloads, set `updates: auto` in `config.yml`. Set it to `off` to never check. Checking only contacts GitHub and sends nothing about your server.

### Commands

| Command | What it does |
| --- | --- |
| `/fishing` | Open your book |
| `/fishing help` | List the commands, click to run |
| `/fishing here` | What bites where you stand |
| `/fishing top` | Server records |

For admins (permission `fishing.admin`, ops by default):

| Command | What it does |
| --- | --- |
| `/fishing test <event>` | Make something happen now. Press Tab to choose |
| `/fishing next <fish or event>` | Pick what your next cast brings up |
| `/fishing give <item> [count]` | Get fish, bait or items |
| `/fishing update` | Check for and download a new version |
| `/fishing reload` | Reload the settings files |

Remove the `fishing.use` permission from anyone who should only get vanilla catches.

### Settings

- `config.yml`: chances, damage and switches, enough for most servers
- `fish.yml`, `events.yml`, `trades.yml`: add your own fish, events and trades
- `advanced.yml`: places, bait, letters, book rewards and texts

More: [fish and events](docs/ITEMS.md), [customizing](docs/CUSTOMIZE.md), [changelog](CHANGELOG.md)

## 授權 License

Copyright (C) 2026 qian2

以 [GPL v3](LICENSE) 授權：可以自由使用、修改、散布，但散布改過的版本時，要用同樣的授權公開原始碼，並保留作者名稱。

Licensed under the [GNU GPL v3](LICENSE). You may use, change and share it. If you share a changed version, publish its source under the same license and keep the author's name.
