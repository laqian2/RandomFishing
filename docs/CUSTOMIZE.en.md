# Customizing

[繁體中文](CUSTOMIZE.md) | **English**

Edit, then run `/fishing reload`. No restart and no code needed.

Texts are written "Chinese | English" and `language` in `config.yml` picks a side. Writing just one is fine.

## I want to change…

| What | Where |
| --- | --- |
| Chances | `/fishing chance`, or `config.yml` → `chance` |
| Damage, switches | `config.yml` |
| Fish names, sizes, places | `fish/` |
| Threats, surprises, absurdities | `oddities/` |
| What the fishmonger trades, how many of each kind | `trades.yml` → `trades`, `shelf` |
| Local goods, mixed fish | `trades.yml` → `local`, `mix` |
| What eating a fish does | `eat` in `fish/` |
| Rumor places, days and lines | `advanced.yml` → `hotspot` |
| Nether fishing: wait, odds and junk | `advanced.yml` → `nether` |
| Turn off Nether, End, high-place or ice-hole fish | `config.yml` → `nether-fishing`, `end-fishing`, `high-fishing`, `ice-fishing` |
| Chum, fish notes | `advanced.yml` → `chum`, `seek-chance` |
| What luck does | `advanced.yml` → `luck-effect` |
| Places and book chapters | `places/` |
| Bait | `baits/` |
| Letters, book rewards | `advanced.yml` |
| The % of each rarity | `/fishing chance`, or `config.yml` → `rarity-percent` |
| Mob limits | `advanced.yml` |
| Chat messages | `advanced.yml` → `messages` |

A broken entry is skipped and the console says which one and why. Add `enabled: false` to turn one off.

## How the files work

`fish/` and `oddities/` follow the same rules, much like MythicMobs:

- The outermost name is the id. No two of the same kind may share one
- A file can hold one entry or many. Name files as you like
- Use subfolders if it helps, such as `fish/mine/lake.yml`
- Built-in files can be deleted, moved or renamed and will not come back. Delete the whole folder and run `/fishing reload` to get them all back
- Use the id of a built-in one and yours wins. The console mentions it
- A mistake only loses that one entry, and the console names the file and the entry

`fish.yml` and `events.yml` from 1.19.0 and before move over by themselves with your changes. The old files are in `backup/before-split`.

## Adding a fish

Make a file in `fish/`, such as `mine.yml`:

```yaml
my_fish:
  name: "我的魚 | My Fish"
  lore: "牠是我的 | It is mine"
  item: cod
  rarity: rare
  length: [30, 90]
  place: [hot]
```

`place` uses the ids from the `places/` folder, one or more. The book files it in that chapter and writes the hint for you.

The small icon in the book follows how the fish looks. To change it, add `icon: item/clock_00` or `icon: block/stone`, using vanilla texture names. A wrong name shows as a purple and black square.

The texture pack covers the 182 built-in fish, the built-in bait and tackle, the Deep-Sea Scale, books and letters. Anything you add, or a built-in one given another `item` or `model`, keeps the look you set.

To add a place, such as a datapack biome:

```yaml
volcano:
  name: "火山 | Volcano"
  biomes: [volcanic_crater, ".*lava.*"]
```

Add `ice-hole: true` to a place and it only counts in small holes in the ice. `high-up: true` only counts in high places, above `high-from` in `advanced.yml` (Y 180 by default), or on a floating island `high-above` blocks over the ground (30 by default).

For a one-off spot, `where: [desert]` works too, with `hint` for the text.

Every field of a fish:

| Field | Meaning | If left out |
| --- | --- | --- |
| `name`, `lore` | Name and description | The id, empty |
| `item` | The real item. `cod` and `salmon` can be cooked | `cod` |
| `model` | Look like another item | Same as `item` |
| `icon` | Small icon in the book | From its looks |
| `rarity` | `common` `uncommon` `rare` `legendary` `mythic` | `common` |
| `length` | `[smallest, largest]` in cm | Required |
| `place` | Where it lives, ids from the `places/` folder | Anywhere |
| `where`, `hint` | Biomes written directly, and the hint in the book | From `place` |
| `world` | `overworld` `nether` `end` `any` | Overworld, or that of its `place` |
| `time` | `day` `night` `any` | `any` |
| `weather` | `clear` `rain` `thunder` `any` | `any` |
| `moon` | `full` `new` `any` | `any` |
| `eat` | An effect and its seconds, such as `night_vision 30`, up to 120 | None |
| `glint` | `true` for an enchanted glint | No |
| `enabled` | `false` turns it off | `true` |

`places` take `name`, `biomes`, `world`, `ice-hole` for holes in the ice only, and `high-up` for high places only. Places with `world: nether` are fished in lava.

## Adding an oddity

Make a file in `oddities/`, such as `mine.yml`:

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

| Field | Meaning | If left out |
| --- | --- | --- |
| `kind` | `threat`, `surprise` or `absurd` | Required |
| `name`, `say` | Name, and a line only the angler sees. `%player%` is the angler | The id, empty |
| `weight` | Higher comes up more often | 10 |
| `sign` | `smoke` `dark` `sparkle` `strange` `bubbles` `none` | Threats `dark`, surprises `sparkle`, absurd ones `strange` |
| `announce` | Tell the server | Only absurd ones |
| `world` | `overworld` `nether` `end` `any` | `any` |
| `prize` | Given for winning or surviving | None |
| `do` | What happens | Required |
| `enabled` | `false` turns it off | `true` |

Steps run top to bottom. Try it right away with `/fishing test my_event`.

### Actions

| Write | What it does | Options |
| --- | --- | --- |
| `mob: drowned` | Spawn mobs | See below |
| `tower: [spider, zombie]` | Stack mobs bottom to top | `count: [5, 7]` picks that many at random, in random order; `seconds` |
| `tnt: 3` | Lit TNT, breaks nothing | `fuse` in ticks, `power` |
| `anvils: 20` | Falling anvils | `damage` is the maximum; `from: water` flings them from the water |
| `block: barrel` | Fling a block ashore, it shatters on landing | `damage` |
| `rainbow: 20` | A rainbow at the bobber, in seconds |  |
| `effect: poison` | Potion effect | `seconds`, `level`, `radius` to include nearby players |
| `rain: [poison 2 6]` | Splash potions, written "effect level seconds". Hits players only. With a `block`, they burst from where it landed | `count` |
| `pull: 1` | Yank the angler in |  |
| `siren: 7` | Drag toward the water | `escape` is the safe distance |
| `zap: 3` | Chain lightning, up to this many people | `damage`, `reach`; `charge` wind-up in ticks; `escape` safe distance; `stun` seconds of slowness |
| `freeze: 10` | Freeze for this many seconds, leather armor protects |  |
| `hurt: 4` | Direct damage |  |
| `give: ["diamond 1-3 50%"]` | Fling items ashore |  |
| `xp: [50, 100]` | Experience |  |
| `school: 30` | Fish school, in seconds | `radius` |
| `thief: fox` | Steals a fish until tagged | `steals`, `drops` |
| `letter: true` | A letter in a bottle |  |
| `sound: entity.cat.ambient` | Sound | `volume`, `pitch`, `far: true` plays it at the player |
| `particle: splash` | Particles | `count`, `spread`, `player: true` |
| `lightning: true` | Harmless lightning |  |
| `fireworks: 3` | Fireworks |  |
| `wait: 20` | Pause, 20 is one second |  |

### Mob options

| Option | Meaning |
| --- | --- |
| `count` | How many, `[2, 4]` works too |
| `name`, `bar` | Name tag and boss bar name, `%player%` is the angler |
| `health`, `damage`, `speed`, `sturdy` | Health, attack, speed, knockback resistance |
| `ranged` | Damage of ranged attacks |
| `scale` | Size |
| `size` | Slime and phantom size |
| `chase` | Makes peaceful animals attack, the number is the damage |
| `from` | `water` flung from the water, `sky` from above, `around` surrounds the player |
| `aura` | Particles around it |
| `stay` | `true` keeps it in the water |
| `rides` | What it rides |
| `baby`, `invisible`, `silent`, `glowing`, `powered` | `true` to turn on |
| `power` | Creeper blast radius |
| `hand`, `offhand`, `head`, `chest`, `legs`, `feet` | Gear, `head: player` is the angler's head |
| `drops` | Drops |
| `seconds` | Leaves after this long |
| `harmless` | `true` means it does not attack |
| `keep` | `true` makes it a gift that stays for good |
| `nbt` | Vanilla entity data, such as `"Variant:4"` |

Whatever you write, these mobs, TNT and anvils never break blocks or hurt animals, villagers, item frames or armor stands. `keep: true` mobs are the exception: they are ordinary vanilla mobs.

### Writing items

"item count chance". The last two are optional. ` / ` picks one at random.

| Write | What |
| --- | --- |
| `diamond 1-3 50%` | Vanilla item |
| `fishing_rod[enchantments={lure:3}]` | With components, like `/give` |
| `fish:moonfish`, `fish:rare`, `fish:any` | Special fish |
| `bait:big`, `scale` | Bait, deep-sea scale |
| `chest:shipwreck_treasure` | Unopened vanilla chest |
| `caravan:box`, `caravan:lucky-bag`, `caravan:gear rare` | Caravan goods, or what `without-caravan` lists if the caravan is not installed |

## The fishmonger

All in `trades.yml`:

| Section | Fields |
| --- | --- |
| Top | `offers` per visit, `offers-by-the-sea` extra, `recent-share` % that ask for fish people caught lately |
| `book` | The book as an item: `take` (empty to stop selling it), `times` |
| `shelf` | How many of each kind are always out, matching `kind` below |
| Each line of `trades` | `take`, `give`, `times` (2), `weight` (10), `kind`, `sea: true` only near water, `nether: true` not sold while Nether fishing is off |
| `local` | Local goods: `groups` per visit, `take` fish per swap, `times` per player. Each of `goods` has `name`, `from` (places), `give`, `weight` |
| `mix` | Mixed fish: `take` different kinds, `times`, `give` |
| `big` | Big fish: `per-visit` per player, `bonus` for rarity, and `prizes` with `from` a score and what to `give` |

`take: common 3` means 3 of one random common fish. `fish:moonfish 2` and `scale 3` work too, joined with `+`. In `give`, `/` picks one at random.

## Bait, letters and the rest

All in `advanced.yml` except bait. Bait and places have folders of their own; copy `example.yml` to add some:

| Section | Fields |
| --- | --- |
| `baits/` folder, one block each | `item`, `name`, `lore`; multipliers `fish` `rare` `size` `threat` `surprise` `absurd`; `time` and `weather` to fool the fish |
| `chum`, `hotspot` | Chum and rumors: `radius`, `minutes`, `days`, `fish`, `local`, `places`, `says` |
| `rarity`, `local-bonus`, `fooled-bonus` | Rarity weights, how much likelier local fish are, and fish fooled by bait |
| `luck-effect` | Per point of luck: `rare` `size` `swap`, up to `max` points |
| `seek-chance` | Fish notes: % that a fish of each rarity is the one on the note |
| `big-from`, `book-stars` | What counts as big, and sizes for stars in the book |
| `book-prizes` | Collection rewards: `at` how many kinds, `give` what |
| `letter` | Letters: `distance`, `trap-chance`, `loot` in the chest, `notes` |
| `without-caravan` | What `caravan:` goods become without RandomCaravan |
| `limits` | Limits for mobs, how long they stay, and blast damage |
| `messages` | Every text. Leave empty to hide |

## Other plugins

```java
String line = FishingApi.rumor(); // where the fish are biting, or null
```

Call it on the main thread only. To recognise special fish, read the tags on the item: `randomfishing:kind` is `fish:<id>`, and big fish also have `randomfishing:length`.

## Still in code

- The kinds of actions
- The layout of the book
