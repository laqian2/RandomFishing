# Changelog

[繁體中文](CHANGELOG.md) | **English**

## 1.23.0

- Places and bait moved from `advanced.yml` to the `places` and `baits` folders. Copy `example.yml` to add some. Your changes, additions and deletions move over by themselves, and the old file is in `backup/before-split`

## 1.22.0

- Ponds on floating islands now have the high altitude fish too, even below Y 180. `high-above` in `advanced.yml` is how far above the ground an island must be, 30 by default

## 1.21.1

- Textures: 113 fish touched up and centred. Eyes that sat on the outline are moved in, gaps in the outlines are closed, and loaches are redrawn
- Fish with an effect now say so the way vanilla potions do: "Fire Resistance (0:10)", blue for good and red for bad

## 1.21.0

- New: Nether fishing. Put **Fire Protection** on a rod at an anvil and fish in lava. The bobber floats on it, the wait and the feel follow vanilla, and Lure, Luck of the Sea, Unbreaking and luck all work
- Rods without it sink as in vanilla, with a hint above the hotbar
- 10 fish of the Nether, all with textures and a chapter of their own. Soul Sand Valleys, Crimson Forests and Warped Forests each have one. 182 in total
- When it is not a fish you get small things such as bones, charcoal and basalt, nothing valuable
- The fishmonger also takes fish from the Nether, for quartz, glowstone dust and such, and sells a fireproof rod for emeralds (not while Nether fishing is off)
- He only asks for fish from the Nether or the End once someone has caught them
- `config.yml` has switches for fishing in other dimensions: `nether-fishing` and `end-fishing`. `end-fishing` now turns off all special fish in the End
- Turning off Nether, End, high-place or ice-hole fish also takes them out of the book, so it can still be completed
- Fish notes only name a Nether fish while you are there
- If your book was complete it now shows 10 left. Rewards already claimed stay yours

## 1.20.0

- `fish.yml` is now the `fish` folder with a file per place. `events.yml` is now the `oddities` folder: threats, surprises and absurdities
- Much like MythicMobs: the outermost name is the id, a file can hold many, name files as you like, and subfolders work. Each folder has an `example.yml` to copy
- Oddities have a new field, `kind`: `threat`, `surprise` or `absurd`
- Everything you changed, added or removed moves over by itself. The old files are in `backup/before-split`

## 1.19.0

- New: fish of the high places. Water at Y 180 or above with open sky has 8 fish found nowhere else, with their own chapter in the book. They bring a little cloud up with them
- A small pool on a sky island is enough: 3×3 water, two deep, nothing above. Ground, leaves or thin air around it are fine. Trapdoors, fences and the like are not
- The End is relaxed the same way, to 3×3 and two deep
- The fishmonger also takes fish from high places, for wind charges, feathers, phantom membranes and such. Rumors can point there too
- 172 fish in total, all with textures. If your book was complete it now shows 8 left. Rewards already claimed stay yours
- Both can be turned off in `config.yml` (`high-fishing`, `end-fishing`). How high counts is `high-from` in `advanced.yml`
- For other authors: places have a new `high-up` option

## 1.18.0

- Right-click the fishmonger with a fish in hand to sell it, no more sneaking. If he wants it in his trades, they open first. The rest goes straight for local goods or something small. Sneaking is only for mounting big fish
- Facing a buyer with a fish in hand, a hint above the hotbar says what a right-click will do. Turn it off with `hints` in `config.yml`
- Walking up to a fisherman villager tells you once whether he buys what you hold
- Events from fishing are now called oddities, so they are not mixed up with RandomEncounters
- `/fishing clear` removes everything fished up

## 1.17.1

- Follows RandomCaravan 2.27.3. With an older caravan the fishmonger stays away, so update both. One `/fishing update` downloads them together
- After a rumor, nobody nearby starts other small talk right away
- The parts all four Random plugins share now come from one copy, so a fix reaches every one of them

## 1.17.0

- The fishmonger now sells some things for emeralds: bait, chum, enchanted rods, fish in buckets, nautilus shells and small seaside things. Three are always out, on top of the offers for fish
- The good things still take fish: local goods, fish notes, unusual live animals and caravan goods
- Prices and goods are the lines with `kind: buy` in `trades.yml`. Remove those lines to turn it off
- If you changed the `trades` list, your whole list is kept, so add the new lines yourself

## 1.16.3

- Monsters you fish up no longer use up the vanilla mob cap, so mob farms nearby keep running
- The customizing guide now lists every field for fish, events, the fishmonger and bait
- Download and bug report links on the GitHub page

## 1.16.2

- Fixed numbers and links in the Chinese fishing book not lining up for players using the Unicode font. The Chinese book now always uses that font, so it looks the same for everyone. The English book is unchanged
- For the same reason, progress bars stopped halfway, the ✔ of a finished chapter could drop to the next line, and stars were slightly off. Fixed too

## 1.16.1

- The fishmonger now says it all in one line: "Trade Mud Loach (half price)  Sneak to give fish from deserts, caves, deep oceans". Each way of doing it has its own color. Open chat and hover for the details
- How to sell or mount a big fish is only mentioned while you carry one
- He does not repeat himself within ten minutes, and rumors no longer pile on top
- Places use short names in chat. Set your own with `name` in each `local` group of `trades.yml`
- Fixed the test chest hiding its own help, category counts and encounter descriptions on 26.3
- Bait, tackle, and scales and books are now separate in the test chest, and the sample trophy is gone. To get a trophy, take a biggest fish and sneak-click the fishmonger

## 1.16.0

- New: trophies. Hold a big fish and **sneak**-click the fishmonger or a fisherman villager to mount it for an item frame, with its length, the date and who caught it. A normal right-click still sells it
- Big fish caught before 1.16.0 did not record who caught them, so they name the collector instead
- New: rumors. Every three in-game days the fishing is better at another place, with 30% more special fish and more local ones. The fishmonger and fisherman villagers will tell you, and `/fishing rumor` shows it again
- Rumors and chum do not multiply. The better one counts
- Both can be turned off in `config.yml` (`trophies`, `rumors`)
- Other plugins can get a line of gossip with `FishingApi.rumor()`

## 1.15.0

- New stock for the fishmonger: mostly tackle, live animals, sea finds and leads, with some of each always out. Caravan goods went from 16 offers to 6
- Local goods: each visit he wants fish from a few places, any kind. Hold one and sneak-click, 3 for local materials such as blue ice, living coral, sea lanterns, resin and terracotta
- Mixed fish: 5 different kinds, one of each, for a small something. He never takes rare or big fish this way
- New tackle: chum, storm bait, night bait, fish notes and sealed letters in bottles
- 52 kinds of fish give a short effect when eaten raw. It is written on the item. Add your own with `eat` in `fish.yml`
- Pictures for the new tackle in the texture pack, still off by default
- Older fish you carry are updated when you join or open a fishmonger. If you changed anything in the `trades` list of `trades.yml`, your whole list is kept, so add the new offers yourself, or delete the file and reload to get them
- Searching with `/fishing menu` now finds bait and tackle too

## 1.14.0

- 10 more pictures in the texture pack: all five baits, the Deep-Sea Scale, the blank and written fishing book, the letter in a bottle and the opened letter. Bait no longer looks like plain slime balls and rotten flesh
- The pack is still off by default. Turn it on with `/fishing textures on`
- Older items you carry get the new look when you join or open a fishmonger, with their contents unchanged. Items in chests follow once you carry them
- Bait you added, or gave another `item`, keeps the look you set

## 1.13.0

- New: ice fishing. Special fish and encounters now work in a small hole cut in the ice. It needs water two blocks deep, nothing above, and ice around it. A bank on one side is fine. Frosted ice does not count
- 5 new fish that live only in ice holes, for 164 in total, all with textures. The book has a new Ice holes chapter
- New: luck. Luck potions, gear bonuses and Luck of the Sea now change your catch. More luck means more of the rarer fish, bigger fish, and some threats turning into surprises. Bad luck does the opposite
- Luck counts up to 5. The total chance of special fish and encounters stays the same, and `/fishing chance` shows the odds at luck 0
- New command `/fishing luck` shows your luck and what it does
- Both can be turned off in `config.yml` (`ice-fishing`, `luck`). The luck numbers are under `luck-effect` in `advanced.yml`
- If you had all 159 fish, the book now shows 5 left. Rewards already claimed stay yours

## 1.12.0

- New test chest for admins: type `/fishing menu`. Fish are sorted by place, along with bait, scales and every encounter. Click to take, or click to make it happen
- Left-click takes one, Shift takes a stack, right-click takes the biggest
- `/fishing test`, `next` and `give` with nothing after them open the chest too, instead of filling the chat
- `/fishing menu salmon` searches
- Everything in it is read from the settings files. Whatever you add shows up after a `reload`, with an icon picked for you. Write `icon` to choose one for an encounter
- Admins only. Things come out but never go in, you take copies, and it closes by itself on a reload or shutdown

## 1.11.0

- More special fish: about 1 in 4 casts, up from 1 in 5. Threats, surprises, absurd catches and the split between rarities are unchanged. Vanilla catches go from about 70% to 65%
- New `/fishing chance`: see the current and default odds, and click a line to change it right away. `/fishing chance default` resets everything
- New `rarity-percent` in `config.yml`: set the share of any rarity among special fish. The ones you leave alone split the rest as usual
- Odds you changed yourself are kept
- `/fishing update` now checks and downloads every installed Random plugin at once. `/fishing update only` does just this one
- Before a download is used, the Minecraft and Java it needs are checked. If this server is too old, the current version stays and you are told what is missing
- If an even newer version comes out before you restart, that one is downloaded instead

## 1.10.1

- `/fishing help` now ends with a GitHub line. Click it to open this page
- The texture pack has its own icon and author name instead of a grey stone. Players who already have it get the new one when they join. The fish look the same

## 1.10.0

- New texture pack: each of the 159 built-in fish has its own picture, in the inventory, in hand and in the book. **Off by default**
- `/fishing textures on` turns it on and `off` turns it off, right away. Or set `textures` in `config.yml`
- When on, players are asked once as they join. Yes downloads it by itself. No still works, and everything looks as before
- Updates to the pack reach players by themselves. Remove the plugin and the fish look vanilla again
- Fish you already carry are converted when you join, so they stack with new ones. Take older fish out of chests and visit a fishmonger, or rejoin, to convert them

## 1.9.0

- Redesigned fishing book: a small icon for every fish, a progress bar for every chapter, and uncaught fish say when they bite
- New stars: one for any catch, more as it nears the size limit of its kind. ★★★ is a trophy. Looks only. Thresholds are `book-stars` in `advanced.yml`
- Each fish has a length bar, and you can flip straight to the previous or next one
- The end of a chapter leads to the next. Hover a name for its full name, rarity and your record
- Icons are vanilla items, no resource pack needed. Set `icon` on a fish in `fish.yml` to change one

## 1.8.1

- Fixed: when a travelling caravan went out of sight and came back, the fishmonger lost his sign and wanted fish
- Fixed: the limit of 3 big fish per visit reset when a caravan came back into view or a resident one restarted

## 1.8.0

- Fixed on Spigot: signs only showed at the moment of the bite. They now appear as the fish approaches, 1-4 seconds earlier, as on Paper
- Fixed on Spigot: the line never stayed hooked to creatures you caught, and logged an error each time
- Fixed: in shallow water you could see a sign, reel in on time, and still get a vanilla catch
- Keeps up with RandomCaravan 2.21.0: when several caravans visit at once, every fishmonger has his own sign, his own wanted fish, and his own count of the big fish you handed in
- Command help is chat text again: one line per command, click to run, hover for details. `/fishing test`, `next` and `give` list every choice as clickable names
- The minute-by-minute entity scan and the timed search for the fishmonger are gone
- Records are saved in the background, and a crash halfway through no longer damages them

## 1.7.0

The fishing book is now a real item, sold by the caravan's fishmonger and by fisherman villagers (sneak and right-click) for 8 cod and a book. It is blank until someone opens it, then it is theirs. Give it away or put it on a lectern and anyone can read your catches, always up to date, even while you are offline. Price under `book` in `trades.yml`.

## 1.6.1

Nothing gets left behind: mobs leave 10 seconds after everyone is gone, the fishmonger's sign goes with him, and a sweep at startup and every minute removes anything a crash or lag left over. Records are saved every minute.

## 1.6.0

The caravan's fishmonger shows the fish he wants most, and how many, above his head until that trade runs out. Set `fishmonger-sign: false` to hide it.

## 1.5.0

The command help is now a clickable book, and admins can pick encounters, fish and bait from lists. The line stays hooked to creatures you catch. Encounters show their name. Pufferfish and anvils are now flung from the water, the electric eel and potion barrel are real things you can see and dodge, the rainbow is visible and has gold, monster towers are random, and letters are numbered keepsakes. Special fish from encounters now count in the book.

## 1.4.0

Works fully without the caravan: fisherman villagers trade special fish, and caravan goods become vanilla items. Six mythic fish with demanding conditions. The whole server hears them approach. New `moon` setting for fish, and `/fishing next` for admins to pick their next catch.

## 1.3.2

Every legendary catch is announced.

## 1.3.1

Threats that vanish on their own no longer give a prize, slimes must be fully cleared, bobber sounds no longer pile up, and bait is always used.

## 1.3.0

Each cast now brings up one thing, and the signs around the bobber are clearer. Set `instead-of-vanilla: false` to get both. Fixed anvil rain and letters in bottles on Spigot, which is now supported. Anvil rain, pufferfish rain and phantoms now work indoors and under low ceilings, and anvils shatter on landing.

## 1.2.0

Updates itself: admins are told about new versions and can type `/fishing update`. The fishmonger needs RandomCaravan 2.19.0 or newer. Licensed under GPL v3.

## 1.1.0

Special fish go from 29 to 153, with their own species for every kind of terrain. The book is now split by place and shows what is biting where you stand. Rewards at 10, 25, 50, 80, 120 and all kinds. The fishmonger mostly asks for fish caught lately. Adding fish is easier with `place`.

## 1.0.0

First release: 29 special fish, 20 threats, 17 surprises and 13 absurd catches, all on top of vanilla loot. Signs before the bite, a fishing book with rewards, letters in bottles, five baits, and a fishmonger for RandomCaravan.
