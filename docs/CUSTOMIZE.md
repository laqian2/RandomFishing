# 自訂說明

**繁體中文** | [English](CUSTOMIZE.en.md)

改完打 `/fishing reload` 就生效，不用重開伺服器，也不用改程式。

文字都寫成「中文 | English」，照 `config.yml` 的 `language` 顯示一邊。只寫一種也可以。

## 我想改…

| 想改什麼 | 去哪裡 |
| --- | --- |
| 機率 | `/fishing chance`，或 `config.yml` → `chance` |
| 傷害、開關 | `config.yml` |
| 魚的名字、大小、哪裡釣 | `fish/` |
| 威脅、驚喜、離譜 | `oddities/` |
| 魚販換什麼、賣什麼、每類擺幾樣 | `trades.yml` → `trades`、`shelf` |
| 地方特產、雜魚 | `trades.yml` → `local`、`mix` |
| 魚吃了的效果 | `fish/` 裡的 `eat` |
| 傳聞的地點、天數、台詞 | `advanced.yml` → `hotspot` |
| 地獄釣魚的等待時間、機率、雜物 | `advanced.yml` → `nether` |
| 關掉地獄、終界、高空、冰洞的魚 | `config.yml` → `nether-fishing`、`end-fishing`、`high-fishing`、`ice-fishing` |
| 窩料、尋魚單 | `advanced.yml` → `chum`、`seek-chance` |
| 幸運的效果 | `advanced.yml` → `luck-effect` |
| 地點和圖鑑章節 | `places/` |
| 魚餌 | `baits/` |
| 瓶中信、圖鑑獎勵 | `advanced.yml` |
| 各稀有度佔幾 % | `/fishing chance`，或 `config.yml` → `rarity-percent` |
| 怪物數量上限 | `advanced.yml` |
| 聊天文字 | `advanced.yml` → `messages` |

寫壞的一項只會被略過，後台會告訴你是哪一個、哪裡錯。不想要的加 `enabled: false`。

## 檔案怎麼分

`fish/` 和 `oddities/` 的規則都一樣，跟 MythicMobs 的習慣相同：

- 最外層的名字就是代號，同一種東西的代號不能重複
- 一個檔案可以寫一種，也可以寫很多種。檔名隨便取
- 可以自己開子資料夾整理，例如 `fish/我的/湖.yml`
- 內建的檔案刪掉、搬走、改名都可以，不會再長回來。整個資料夾刪掉再 `/fishing reload`，內建的會全部回來
- 代號跟內建的一樣，就用你的。後台會提醒一次
- 寫錯只會少那一種，後台會說是哪個檔案的哪一個

1.19.0 以前的 `fish.yml` 和 `events.yml` 會自動搬過來，改過的都保留，原本的檔案在 `backup/before-split`。

## 加一種魚

在 `fish/` 開一個檔案，例如 `mine.yml`：

```yaml
my_fish:
  name: "我的魚 | My Fish"
  lore: "牠是我的 | It is mine"
  item: cod
  rarity: rare
  length: [30, 90]
  place: [hot]
```

`place` 是 `places/` 裡的代號，可以寫好幾個。圖鑑會自動放進那一章，也會自動寫出哪裡釣得到。

圖鑑裡的小圖示會照魚的外觀自己選。想換就加一行 `icon: item/clock_00` 或 `icon: block/stone`，寫的是原版材質的名字，寫錯會變成紫黑格。

材質包只有內建的 182 種魚、內建的魚餌、漁具、深海鱗片、圖鑑和信。你加的，或把內建的換成別的 `item`、`model`，都會維持你設定的樣子。

想加新地點，例如資料包的生態域，就在 `places/` 新增一個檔案：

```yaml
volcano:
  name: "火山 | Volcano"
  biomes: [volcanic_crater, ".*lava.*"]
```

地點加上 `ice-hole: true`，就變成只在冰上的小洞才算；`high-up: true` 是只在高空才算，`advanced.yml` 的 `high-from` 決定多高（預設 Y 180），`high-above` 決定空島離地多高就算（預設 30 格）。

只有一種魚要特別的地方，也可以直接寫 `where: [desert]`，提示用 `hint` 寫。

魚全部的欄位：

| 欄位 | 意思 | 沒寫的話 |
| --- | --- | --- |
| `name`、`lore` | 名字、說明 | 代號、空的 |
| `item` | 本體，用 `cod`、`salmon` 就能烤 | `cod` |
| `model` | 看起來像別的物品 | 跟 `item` 一樣 |
| `icon` | 圖鑑裡的小圖示 | 照外觀挑 |
| `rarity` | `common` `uncommon` `rare` `legendary` `mythic` | `common` |
| `length` | `[最小, 最大]` 公分 | 一定要寫 |
| `place` | 住在哪，`places` 的代號 | 到處都有 |
| `where`、`hint` | 直接寫生態域、圖鑑裡的提示 | 照 `place` |
| `world` | `overworld` `nether` `end` `any` | 主世界，有 `place` 就照地點 |
| `time` | `day` `night` `any` | `any` |
| `weather` | `clear` `rain` `thunder` `any` | `any` |
| `moon` | `full` `new` `any` | `any` |
| `eat` | 吃了的效果和秒數，例如 `night_vision 30`，最多 120 | 沒有 |
| `glint` | `true` 有附魔光澤 | 否 |
| `enabled` | `false` 就不會出現 | `true` |

`places` 的欄位：`name` 名字、`biomes` 生態域、`world` 哪個世界、`ice-hole` 只算冰洞、`high-up` 只算高空。`world: nether` 的地點是在岩漿裡釣。

## 加一件怪事

在 `oddities/` 開一個檔案，例如 `mine.yml`：

```yaml
my_event:
  kind: threat
  name: "三隻生氣的山羊 | Three Angry Goats"
  say: "為什麼是山羊 | Why goats"
  weight: 10
  do:
    - {sound: entity.goat.screaming.ambient, far: true}
    - {wait: 20}
    - {mob: goat, count: 3, chase: 8, health: 40}
  prize: ["scale", "goat_horn 30%"]
```

| 欄位 | 意思 | 沒寫的話 |
| --- | --- | --- |
| `kind` | `threat` 威脅、`surprise` 驚喜、`absurd` 離譜 | 一定要寫 |
| `name`、`say` | 名字、只有自己看到的一句話，`%player%` 是釣到的人 | 代號、空的 |
| `weight` | 越大越常出現 | 10 |
| `sign` | 徵兆：`smoke` `dark` `sparkle` `strange` `bubbles` `none` | 威脅 `dark`、驚喜 `sparkle`、離譜 `strange` |
| `announce` | 通知全服 | 只有離譜的會 |
| `world` | `overworld` `nether` `end` `any` | `any` |
| `prize` | 打贏或撐過後拿到的東西 | 沒有 |
| `do` | 發生什麼事 | 一定要寫 |
| `enabled` | `false` 就不會出現 | `true` |

`do` 從上到下做。寫好後打 `/fishing test my_event` 馬上試。

### 動作

| 寫法 | 做什麼 | 其他參數 |
| --- | --- | --- |
| `mob: drowned` | 生怪 | 見下表 |
| `tower: [spider, zombie]` | 由下往上疊羅漢 | `count: [5, 7]` 隨機挑幾隻、順序也隨機；`seconds` |
| `tnt: 3` | 點燃的 TNT，不破壞方塊 | `fuse` 刻、`power` |
| `anvils: 20` | 頭上掉鐵砧 | `damage` 上限；`from: water` 從水裡甩出來 |
| `block: barrel` | 甩一個方塊上岸，落地就碎 | `damage` |
| `rainbow: 20` | 浮標旁的彩虹，幾秒 |  |
| `effect: poison` | 藥水效果 | `seconds`、`level`、`radius` 附近的人也有 |
| `rain: [poison 2 6]` | 噴濺藥水，「效果 等級 秒數」，只潑玩家。有 `block` 就從它落地的地方噴出來 | `count` |
| `pull: 1` | 把人拉進水裡 |  |
| `siren: 7` | 幾秒內慢慢拖向水裡 | `escape` 離多遠就沒事 |
| `zap: 3` | 電擊，最多跳幾個人 | `damage`、`reach`；`charge` 蓄力幾刻；`escape` 離多遠就電不到；`stun` 緩速幾秒 |
| `freeze: 10` | 結冰幾秒，穿皮革裝免疫 |  |
| `hurt: 4` | 直接扣血 |  |
| `give: ["diamond 1-3 50%"]` | 從水裡甩出物品 |  |
| `xp: [50, 100]` | 經驗球 |  |
| `school: 30` | 魚群幾秒 | `radius` |
| `thief: fox` | 叼走一條魚，摸到就還 | `steals`、`drops` |
| `letter: true` | 瓶中信 |  |
| `sound: entity.cat.ambient` | 聲音 | `volume`、`pitch`、`far: true` 在玩家身邊播 |
| `particle: splash` | 粒子 | `count`、`spread`、`player: true` |
| `lightning: true` | 只有閃電的樣子，不傷人 |  |
| `fireworks: 3` | 煙火 |  |
| `wait: 20` | 等一下，20 是 1 秒 |  |

### 生怪的參數

| 參數 | 意思 |
| --- | --- |
| `count` | 幾隻，可寫 `[2, 4]` |
| `name`、`bar` | 名牌、血條上的名字，`%player%` 是釣到的人 |
| `health`、`damage`、`speed`、`sturdy` | 血量、攻擊、速度、抗擊退 |
| `ranged` | 音波、三叉戟這類遠程傷害 |
| `scale` | 大小倍數 |
| `size` | 史萊姆和幻翼的大小 |
| `chase` | 讓不會打人的動物撲過去，數字是傷害 |
| `from` | `water` 從水裡甩出來、`sky` 從天上、`around` 圍住玩家 |
| `aura` | 身上一直冒的粒子 |
| `stay` | `true` 留在水裡，不甩上岸 |
| `rides` | 騎著什麼 |
| `baby`、`invisible`、`silent`、`glowing`、`powered` | `true` 就有 |
| `power` | 苦力怕的爆炸半徑 |
| `hand`、`offhand`、`head`、`chest`、`legs`、`feet` | 裝備，`head: player` 是釣到的人的頭 |
| `drops` | 打死掉什麼 |
| `seconds` | 幾秒後自己離開 |
| `harmless` | `true` 不會主動打人 |
| `keep` | `true` 是送你的，會永久留下 |
| `nbt` | 原版資料，例如 `"Variant:4"` |

不管怎麼寫，這些怪、TNT 和鐵砧都不會破壞方塊，也不會傷到動物、村民、展示框和盔甲座。`keep: true` 的除外，牠們就是普通的原版生物。

### 物品的寫法

「東西 數量 機率」，後面兩個可以省略。用 ` / ` 隔開代表隨機挑一樣。

| 寫法 | 是什麼 |
| --- | --- |
| `diamond 1-3 50%` | 原版物品 |
| `fishing_rod[enchantments={lure:3}]` | 帶組件，跟 `/give` 一樣 |
| `fish:moonfish`、`fish:rare`、`fish:any` | 特殊魚 |
| `bait:big`、`scale` | 魚餌、深海鱗片 |
| `chest:shipwreck_treasure` | 沒開過的原版寶箱 |
| `caravan:box`、`caravan:lucky-bag`、`caravan:gear rare` | 商團的商品，沒裝商團就換成 `without-caravan` 寫的 |

## 改魚販

都在 `trades.yml`：

| 哪一段 | 欄位 |
| --- | --- |
| 最上面 | `offers` 每趟擺幾樣、`offers-by-the-sea` 海邊主題多幾樣、`recent-share` 幾 % 收大家最近釣到的魚 |
| `book` | 實體圖鑑：`take` 要什麼（留空不賣）、`times` 可以買幾次 |
| `shelf` | 每一類固定擺幾樣，類別就是下面的 `kind` |
| `trades` 每一行 | `take` 他要什麼、`give` 給什麼、`times` 幾次（2）、`weight` 多常出現（10）、`kind` 哪一類、`sea: true` 只在水邊的主題、`nether: true` 關掉地獄釣魚就不賣 |
| `local` | 地方特產：`groups` 每趟幾組、`take` 交幾條、`times` 每人幾次；`goods` 每組有 `name`、`from`（地點）、`give`、`weight` |
| `mix` | 雜魚：`take` 幾種不同的、`times`、`give` |
| `big` | 大魚：`per-visit` 每人每趟幾條、`bonus` 稀有度加分、`prizes` 每一行 `from` 幾分以上給 `give` |

`take` 寫 `common 3` 是隨機一種普通魚 3 條，也能寫 `fish:moonfish 2`、`scale 3`，兩樣用 `+` 接。`give` 用 `/` 隔開代表隨機一樣。

## 魚餌、瓶中信和其他

除了魚餌，其他都在 `advanced.yml`。魚餌和地點各有自己的資料夾，複製 `example.yml` 就能加：

| 哪一段 | 欄位 |
| --- | --- |
| `baits/` 資料夾，一種一段 | `item`、`name`、`lore`；倍數 `fish` `rare` `size` `threat` `surprise` `absurd`；`time`、`weather` 讓魚以為是那個時間或天氣 |
| `chum`、`hotspot` | 窩料和傳聞：`radius`、`minutes`、`days`、`fish`、`local`、`places`、`says` |
| `rarity`、`local-bonus`、`fooled-bonus` | 各稀有度的比例、當地的魚多幾倍、被魚餌騙來的多幾倍 |
| `luck-effect` | 每 1 點幸運：`rare` `size` `swap`，最多算到 `max` |
| `seek-chance` | 尋魚單：每種稀有度有幾 % 會是單子上那種 |
| `big-from`、`book-stars` | 多大算大魚、圖鑑的星星要多大 |
| `book-prizes` | 收集獎勵：`at` 幾種、`give` 給什麼 |
| `letter` | 瓶中信：`distance` 多遠、`trap-chance` 陷阱機率、`loot` 箱子裡的東西、`notes` 信的內容 |
| `without-caravan` | 沒裝商團時，`caravan:` 的東西換成什麼 |
| `limits` | 怪物數量、停留秒數、爆炸傷害的上限 |
| `messages` | 全部文字，留空就不顯示 |

## 其他插件

```java
String line = FishingApi.rumor(); // 「聽說櫻花林最近魚很多」，沒有就是 null
```

只能在主執行緒呼叫。想認出特殊魚就讀物品上的標記：`randomfishing:kind` 是 `fish:代號`，大魚另外有 `randomfishing:length`。

## 還是寫在程式裡的

- 動作的種類
- 圖鑑的版面
