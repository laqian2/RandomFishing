# RandomFishing

[繁體中文](README.md) | **English**

A Minecraft server plugin for Paper and Spigot 26.3

[Download](https://github.com/laqian2/RandomFishing/raw/main/release/RandomFishing.jar) | [Report a problem](https://github.com/laqian2/RandomFishing/issues/new/choose)

Author: qian2

![Artwork, not a screenshot](docs/cover.png)

The pictures show Traditional Chinese. The in-game text comes in English too.

Fishing brings up more than fish: rare species, a letter, a crowd of creepers, or one very large cow.

Everything from vanilla fishing can still be caught. About 65% of casts are plain vanilla catches with the usual odds. Players install nothing, and your catches can still be eaten and cooked if the plugin is removed. Your world is not affected.

## Features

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

- 182 special fish. Every kind of terrain has its own, some only at certain times or weather, each with its own length
- Ice fishing: cut a small hole in the ice and fish there, with 5 fish found nowhere else. The water must be two blocks deep with nothing above it
- High places: water on a floating island, or at Y 180 and above, with open sky has 8 fish found nowhere else. A pool of 3×3, two deep, will do
- You bring your own water to the End, and there too 3×3, two deep, is enough
- The Nether: put **Fire Protection** on a rod at an anvil and fish in lava, with 10 fish of its own
- 20 threats: TNT, empty boots, an electric eel, a siren song, a giant of the deep...
- 17 surprises: a letter in a bottle, a fish school, a fish thief, a fisher's lunch...
- 13 absurdities: a creeper group ticket, a gigantic pufferfish, another you...
- The line stays hooked to whatever creature you caught. Reel again to yank it

![Special fish](docs/fish.png)

The picture above shows the texture pack, which is off by default. See [Texture pack](#texture-pack-optional).

**Luck**

- Luck potions, gear bonuses and Luck of the Sea all change your catch, and luck from other plugins counts too
- More luck means more of the rarer fish, bigger fish, and some threats turning into surprises. Bad luck does the opposite
- It counts up to 5, so stacking more does nothing. Type `/fishing luck` to see yours

**The fishing book**

- `/fishing` opens a book with your biggest catches and everything you have met
- Split by place, each with its own progress. Caught fish show an icon and name, the rest hint when and where they bite
- One to three stars for the size of your best catch. ★★★ is a trophy
- Buy it as a real item from the fishmonger or a fisherman villager (sneak and right-click). Hand it over or put it on a lectern, and anyone can read your catches
- `/fishing here` shows what is biting where you stand
- Rewards at 10, 25, 50, 80, 120 and all kinds

![Fishing book](docs/book.png)

**Safe for your builds**

- Mobs, TNT and anvils never break blocks or hurt animals, villagers and decorations
- Extras appear only in open water and ice holes, so fish farms keep vanilla loot
- Letter chests are buried only in natural ground, away from builds, and you can mark areas to keep out of

**Trading**

- Sneak and right-click a fisherman villager, or right-click holding a special fish, to trade for bait, hard-to-find vanilla items and gear
- A normal right-click still opens vanilla trades. The villager is not changed
- **Right-click with a fish in hand to sell it.** A hint above the hotbar says what you will get
- Hand in big fish by right-clicking with one. Bigger is better
- Each visit he wants fish from a few places, any kind. Right-click with one in hand, 3 for something local: blue ice, coral, resin, terracotta...
- He takes odds and ends too: 5 different kinds for a small something
- Tackle: chum brings more local fish for everyone nearby, storm and night bait fool fish about the weather and the time, and a fish note makes one you are missing bite more often
- Also axolotls and unusual tropical fish in buckets, and sealed letters in bottles

**Trophies**

- Hold a big fish and sneak-click the fishmonger or a fisherman villager to mount it, with its length, the date and who caught it
- It hangs in a vanilla item frame. It cannot be eaten or cooked, and it stays even without the plugin

**Rumors**

- Every three in-game days the fishing is better at another place. The fishmonger and fisherman villagers will tell you
- Type `/fishing rumor` to see where you heard it is

**Fish are worth eating**

- 62 kinds give a short effect when eaten raw: night vision, water breathing, a little dizziness... It is written on the item
- The effect is part of the item, so it stays even without the plugin

**With the caravan (optional)**

- With [RandomCaravan](https://github.com/laqian2/RandomCaravan) 2.27.3 or newer, a fishmonger travels along. With several caravans at once, each fishmonger wants a different fish
- The fish he wants most floats above his head, and he takes it at half the amount
- Trade fish for tackle, live animals, sea finds, blind boxes and rolled gear
- Basics such as bait, chum and rods can also be bought with emeralds, so you can start without a catch. The good things still take fish
- Prizes include caravan goods too

## Install

1. [Download RandomFishing.jar](https://github.com/laqian2/RandomFishing/raw/main/release/RandomFishing.jar) and put it in the `plugins` folder
2. Restart the server. The settings files are created for you
3. Go fishing

The default language is Traditional Chinese. For English, set `language: en_us` in `config.yml` and type `/fishing reload`.

## Updating

Admins are told when a new version comes out. Type `/fishing update` to download it, then restart the server. Your other Random plugins are updated too, and nothing is downloaded that this server is too old to run. Settings update themselves and keep your changes.

For fully automatic downloads, set `updates: auto` in `config.yml`. Set it to `off` to never check. Checking only contacts GitHub and sends nothing about your server.

## Texture pack (optional)

**All 182 built-in fish come with a texture pack**, each with its own picture. Bait, Deep-Sea Scales, fishing books and letters have one too. It is off by default. To use it:

- Type `/fishing textures on` in game, which works right away. Or set `textures` to `true` in `config.yml` and run `/fishing reload`
- Players are asked once as they join. Yes downloads it by itself (about 150 KB)
- Players who choose No can still play and see the vanilla items
- Fish and bait you add yourself have no picture and keep the look you set

![Bait, scales, books and letters](docs/items.png)

## Commands

| Command | What it does |
| --- | --- |
| `/fishing` | Open your book |
| `/fishing help` | List the commands, click to run |
| `/fishing here` | What bites where you stand |
| `/fishing luck` | Your luck and what it does |
| `/fishing rumor` | Where the fish are these days |
| `/fishing top` | Server records |

For admins (permission `fishing.admin`, ops by default):

| Command | What it does |
| --- | --- |
| `/fishing menu [word]` | Open the test chest: click fish, bait or oddities |
| `/fishing clear` | Remove everything fished up |
| `/fishing test <event>` | Make something happen now. Press Tab to choose |
| `/fishing next <fish or event>` | Pick what your next cast brings up |
| `/fishing give <item> [count]` | Get fish, bait or items |
| `/fishing chance [name] [%]` | See and change the odds, `default` resets |
| `/fishing textures <on\|off>` | Turn the fish textures on or off |
| `/fishing update` | Check for and download new versions of every Random plugin. Add `only` for just this one |
| `/fishing reload` | Reload the settings files |

Type `test`, `next` or `give` with nothing after it to pick from a chest.

Remove the `fishing.use` permission from anyone who should only get vanilla catches.

## Settings

- `config.yml`: chances, the % of each rarity, damage and switches, enough for most servers
- `fish/`, `oddities/`: fish and strange events. Copy the `example.yml` inside to add your own. A file can hold many, and subfolders work too
- `trades.yml`: what the fishmonger trades
- `places/`, `baits/`: places and bait
- `advanced.yml`: letters, book rewards and texts

More: [fish and events](docs/ITEMS.en.md), [customizing](docs/CUSTOMIZE.en.md), [changelog](CHANGELOG.en.md)

## For developers

- Other plugins can ask `FishingApi` where the fish are biting, see [Customizing](docs/CUSTOMIZE.en.md#other-plugins)
- To build it, install JDK 25 and Maven and read [CONTRIBUTING.en.md](CONTRIBUTING.en.md)

## License

Copyright (C) 2026 qian2

Licensed under the [GNU GPL v3](LICENSE). You may use, change and share it. If you share a changed version, publish its source under the same license and keep the author's name.
