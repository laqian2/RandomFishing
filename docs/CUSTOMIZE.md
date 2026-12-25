# 自訂說明 Customizing

改完打 `/fishing reload` 就生效，不用重開伺服器，也不用改程式。
Edit, then run `/fishing reload`. No restart and no code needed.

文字都寫成「中文 | English」，照 `config.yml` 的 `language` 顯示一邊。只寫一種也可以。
Texts are written "Chinese | English" and `language` in `config.yml` picks a side. Writing just one is fine.

## 我想改… / I want to change…

| 想改什麼 What | 去哪裡 Where |
| --- | --- |
| 機率、傷害、開關 Chances, damage, switches | `config.yml` |
| 魚的名字、大小、哪裡釣 Fish names, sizes, places | `fish.yml` |
| 威脅、驚喜、離譜 Threats, surprises, absurdities | `events.yml` |
| 魚販換什麼 What the fishmonger trades | `trades.yml` |
| 地點和圖鑑章節 Places and book chapters | `advanced.yml` → `places` |
| 魚餌、瓶中信、圖鑑獎勵 Bait, letters, book rewards | `advanced.yml` |
| 稀有度機率、怪物數量上限 Rarity odds, mob limits | `advanced.yml` |
| 聊天文字 Chat messages | `advanced.yml` → `messages` |

寫壞的一項只會被略過，後台會告訴你是哪一個、哪裡錯。不想要的加 `enabled: false`。
A broken entry is skipped and the console says which one and why. Add `enabled: false` to turn one off.

## 加一種魚 Adding a fish

```yaml
my_fish:
  name: "我的魚 | My Fish"
  lore: "牠是我的 | It is mine"
  item: cod
  rarity: rare
  length: [30, 90]
  place: [hot]
```

`place` 是 `advanced.yml` 裡 `places` 的代號，可以寫好幾個。圖鑑會自動放進那一章，也會自動寫出哪裡釣得到。
`place` uses the ids under `places` in `advanced.yml`, one or more. The book files it in that chapter and writes the hint for you.

想加新地點，例如資料包的生態域 To add a place, such as a datapack biome:

```yaml
places:
  volcano:
    name: "火山 | Volcano"
    biomes: [volcanic_crater, ".*lava.*"]
```

只有一種魚要特別的地方，也可以直接寫 `where: [desert]`，提示用 `hint` 寫。
For a one-off spot, `where: [desert]` works too, with `hint` for the text.

全部欄位寫在 `fish.yml` 最上面。Every field is explained at the top of `fish.yml`.

## 加一件事 Adding an event

```yaml
threat:
  my_event:
    name: "三隻生氣的山羊 | Three Angry Goats"
    say: "為什麼是山羊 | Why goats"
    weight: 10
    do:
      - {sound: entity.goat.screaming.ambient, far: true}
      - {wait: 20}
      - {mob: goat, count: 3, chase: 8, health: 40}
    prize: ["scale", "goat_horn 30%"]
```

`do` 從上到下做。寫好後打 `/fishing test my_event` 馬上試。
Steps run top to bottom. Try it right away with `/fishing test my_event`.

### 動作 Actions

| 寫法 Write | 做什麼 What it does | 其他參數 Options |
| --- | --- | --- |
| `mob: drowned` | 生怪 Spawn mobs | 見下表 See below |
| `tower: [spider, zombie]` | 由下往上疊羅漢 Stack mobs bottom to top | `count: [5, 7]` 隨機挑幾隻、順序也隨機 pick that many at random；`seconds` |
| `tnt: 3` | 點燃的 TNT，不破壞方塊 Lit TNT, breaks nothing | `fuse` 刻 ticks、`power` |
| `anvils: 20` | 頭上掉鐵砧 Falling anvils | `damage` 上限 max；`from: water` 從水裡甩出來 flung from the water |
| `block: barrel` | 甩一個方塊上岸，落地就碎 Fling a block ashore, it shatters on landing | `damage` |
| `rainbow: 20` | 浮標旁的彩虹，幾秒 A rainbow at the bobber, in seconds | |
| `effect: poison` | 藥水效果 Potion effect | `seconds`、`level`、`radius` 附近的人也有 also nearby players |
| `rain: [poison 2 6]` | 噴濺藥水，「效果 等級 秒數」，只潑玩家。有 `block` 就從它落地的地方噴出來 Splash potions, players only, from where a `block` landed | `count` |
| `pull: 1` | 把人拉進水裡 Yank the angler in | |
| `siren: 7` | 幾秒內慢慢拖向水裡 Drag toward the water | `escape` 離多遠就沒事 safe distance |
| `zap: 3` | 電擊，最多跳幾個人 Chain lightning | `damage`、`reach`；`charge` 蓄力幾刻 wind-up ticks；`escape` 離多遠就電不到 safe distance；`stun` 緩速幾秒 slowness |
| `freeze: 10` | 結冰幾秒，穿皮革裝免疫 Freeze, leather armor protects | |
| `hurt: 4` | 直接扣血 Direct damage | |
| `give: ["diamond 1-3 50%"]` | 從水裡甩出物品 Fling items ashore | |
| `xp: [50, 100]` | 經驗球 Experience | |
| `school: 30` | 魚群幾秒 Fish school | `radius` |
| `thief: fox` | 叼走一條魚，摸到就還 Steals a fish until tagged | `steals`、`drops` |
| `letter: true` | 瓶中信 A letter in a bottle | |
| `sound: entity.cat.ambient` | 聲音 Sound | `volume`、`pitch`、`far: true` 在玩家身邊播 play at the player |
| `particle: splash` | 粒子 Particles | `count`、`spread`、`player: true` |
| `lightning: true` | 只有閃電的樣子，不傷人 Harmless lightning | |
| `fireworks: 3` | 煙火 Fireworks | |
| `wait: 20` | 等一下，20 是 1 秒 Pause, 20 is one second | |

### 生怪的參數 Mob options

| 參數 Option | 意思 Meaning |
| --- | --- |
| `count` | 幾隻，可寫 `[2, 4]` How many |
| `name`、`bar` | 名牌、血條上的名字，`%player%` 是釣到的人 Name tag and boss bar |
| `health`、`damage`、`speed`、`sturdy` | 血量、攻擊、速度、抗擊退 Health, attack, speed, knockback resistance |
| `ranged` | 音波、三叉戟這類遠程傷害 Damage of ranged attacks |
| `scale` | 大小倍數 Size |
| `size` | 史萊姆和幻翼的大小 Slime and phantom size |
| `chase` | 讓不會打人的動物撲過去，數字是傷害 Makes peaceful animals attack |
| `from` | `water` 從水裡甩出來、`sky` 從天上、`around` 圍住玩家 |
| `aura` | 身上一直冒的粒子 Particles around it |
| `stay` | `true` 留在水裡，不甩上岸 Stay in the water |
| `rides` | 騎著什麼 What it rides |
| `baby`、`invisible`、`silent`、`glowing`、`powered` | `true` 就有 `true` to turn on |
| `power` | 苦力怕的爆炸半徑 Creeper blast radius |
| `hand`、`offhand`、`head`、`chest`、`legs`、`feet` | 裝備，`head: player` 是釣到的人的頭 Gear |
| `drops` | 打死掉什麼 Drops |
| `seconds` | 幾秒後自己離開 Leaves after this long |
| `harmless` | `true` 不會主動打人 Does not attack |
| `keep` | `true` 是送你的，會永久留下 A gift that stays for good |
| `nbt` | 原版資料，例如 `"Variant:4"` Vanilla entity data |

不管怎麼寫，這些怪、TNT 和鐵砧都不會破壞方塊，也不會傷到動物、村民、展示框和盔甲座。`keep: true` 的除外，牠們就是普通的原版生物。
Whatever you write, these mobs, TNT and anvils never break blocks or hurt animals, villagers, item frames or armor stands. `keep: true` mobs are the exception: they are ordinary vanilla mobs.

### 物品的寫法 Writing items

「東西 數量 機率」，後面兩個可以省略。用 ` / ` 隔開代表隨機挑一樣。
"item count chance". The last two are optional. ` / ` picks one at random.

| 寫法 Write | 是什麼 What |
| --- | --- |
| `diamond 1-3 50%` | 原版物品 Vanilla item |
| `fishing_rod[enchantments={lure:3}]` | 帶組件，跟 `/give` 一樣 With components, like `/give` |
| `fish:moonfish`、`fish:rare`、`fish:any` | 特殊魚 Special fish |
| `bait:big`、`scale` | 魚餌、深海鱗片 Bait, deep-sea scale |
| `chest:shipwreck_treasure` | 沒開過的原版寶箱 Unopened vanilla chest |
| `caravan:box`、`caravan:lucky-bag`、`caravan:gear rare` | 商團的商品，沒裝商團就換成 `without-caravan` 寫的 Caravan goods, or `without-caravan` in its place |

## 還是寫在程式裡的 Still in code

- 動作的種類 The kinds of actions
- 圖鑑的版面 The layout of the book
