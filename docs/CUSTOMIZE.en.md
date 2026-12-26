# Customizing

[繁體中文](CUSTOMIZE.md) | **English**

Edit, then run `/fishing reload`. No restart and no code needed.

Texts are written "Chinese | English" and `language` in `config.yml` picks a side. Writing just one is fine.

## I want to change…

| What | Where |
| --- | --- |
| Chances | `/fishing chance`, or `config.yml` → `chance` |
| Damage, switches | `config.yml` |
| Fish names, sizes, places | `fish.yml` |
| Threats, surprises, absurdities | `events.yml` |
| What the fishmonger trades, how many of each kind | `trades.yml` → `trades`, `shelf` |
| Local goods, mixed fish | `trades.yml` → `local`, `mix` |
| What eating a fish does | `fish.yml` → `eat` |
| Rumor places, days and lines | `advanced.yml` → `hotspot` |
| Chum, fish notes | `advanced.yml` → `chum`, `seek-chance` |
| What luck does | `advanced.yml` → `luck-effect` |
| Places and book chapters | `advanced.yml` → `places` |
| Bait, letters, book rewards | `advanced.yml` |
| The % of each rarity | `/fishing chance`, or `config.yml` → `rarity-percent` |
| Mob limits | `advanced.yml` |
| Chat messages | `advanced.yml` → `messages` |

A broken entry is skipped and the console says which one and why. Add `enabled: false` to turn one off.

## Adding a fish

```yaml
my_fish:
  name: "我的魚 | My Fish"
  lore: "牠是我的 | It is mine"
  item: cod
  rarity: rare
  length: [30, 90]
  place: [hot]
```

`place` uses the ids under `places` in `advanced.yml`, one or more. The book files it in that chapter and writes the hint for you.

The small icon in the book follows how the fish looks. To change it, add `icon: item/clock_00` or `icon: block/stone`, using vanilla texture names. A wrong name shows as a purple and black square.

The texture pack covers the 164 built-in fish, the built-in bait and tackle, the Deep-Sea Scale, books and letters. Anything you add, or a built-in one given another `item` or `model`, keeps the look you set.

To add a place, such as a datapack biome:

```yaml
places:
  volcano:
    name: "火山 | Volcano"
    biomes: [volcanic_crater, ".*lava.*"]
```

Add `ice-hole: true` to a place and it only counts in small holes in the ice.

For a one-off spot, `where: [desert]` works too, with `hint` for the text.

Every field is explained at the top of `fish.yml`.

## Adding an event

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

## Still in code

- The kinds of actions
- The layout of the book
