# Changelog

[繁體中文](CHANGELOG.md) | **English**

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
