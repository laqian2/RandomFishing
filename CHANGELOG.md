# 更新紀錄 Changelog

## 1.8.0
- `/fishing help` 改回聊天文字：一行一個指令，點了就執行，游標停著看得到細節
- 管理員打 `/fishing test`、`next`、`give`，會直接列出所有選項，點名字就好
- 省效能：不再每分鐘掃過全部實體，也不再定時尋找魚販，改成開機、載入區塊和他出現時才檢查

Command help is chat text again: one line per command, click to run, hover for details. `/fishing test`, `next` and `give` list every choice as clickable names. The minute-by-minute entity scan and the timed search for the fishmonger are gone.

## 1.7.0
- 圖鑑有實體書了：跟商團魚販買，或蹲下對漁夫村民右鍵買，8 條鱈魚加一本書
- 買來是空白的，誰先翻開就寫上誰的名字，所以可以買來送人
- 寫好之後丟給別人或放在講台上，大家都能翻到你釣過什麼，看到的一直是最新紀錄，你不在線上也行
- 原版抄書的方法也能用。放在講台上的，蹲下空手右鍵可以拿下來
- 價格在 `trades.yml` 的 `book`，不想賣就把 `config.yml` 的 `fishing-book` 改成 `false`

The fishing book is now a real item, sold by the caravan's fishmonger and by fisherman villagers (sneak and right-click) for 8 cod and a book. It is blank until someone opens it, then it is theirs. Give it away or put it on a lectern and anyone can read your catches, always up to date, even while you are offline. Price under `book` in `trades.yml`.

## 1.6.1
- 人離開、下線或死掉後，釣上來的怪 10 秒內就會走，不會留在原地。時間在 `advanced.yml` 的 `alone-seconds`
- 魚販一離開，頭上的魚和字馬上收掉
- 區塊卸載又載回來時，不會再有沒人管的怪留下來
- 開機時和每分鐘會掃一次，清掉當機或卡頓留下的怪和字
- 紀錄改成每分鐘存檔，當機最多少一分鐘

Nothing gets left behind: mobs leave 10 seconds after everyone is gone, the fishmonger's sign goes with him, and a sweep at startup and every minute removes anything a crash or lag left over. Records are saved every minute.

## 1.6.0
- 商團的魚販頭上會飄著這趟特別想收的魚和數量，那一格換完就收起來。不想要就把 `fishmonger-sign` 改成 `false`

The caravan's fishmonger shows the fish he wants most, and how many, above his head until that trade runs out. Set `fishmonger-sign: false` to hide it.

## 1.5.0
- `/fishing help` 變成一本可以點的書：每個指令一行名字、一行說明，點了就執行。管理員可以直接點奇遇、魚和魚餌，不用打代號
- 魚線會真的勾在釣上來的生物身上，再收一次竿可以把牠扯過來。不想要就把 `hook-line` 改成 `false`
- 奇遇發生時，畫面中間和聊天都會寫出名字。不想要就把 `event-title` 改成 `false`
- 河豚雨改成「一堆河豚」，鐵砧雨改成「一整串鐵砧」，都是從水裡甩上來
- 電鰻：看得到一條冒電的電鰻，蓄力兩秒才放電。打掉牠或離牠 7 格以上就不會被電
- 壞掉的藥水桶：真的有一個桶子甩上岸，落地破掉噴出噴濺藥水，只會潑到玩家
- 海上彩虹改成「彩虹的盡頭」：看得到彩虹，還會拉上黃金
- 怪物疊疊樂：每次從 17 種裡隨機挑 5 到 7 隻
- 瓶中信有編號，找到箱子後不會收走，會寫上誰在哪天找到，留作紀念
- 修正：偷魚賊、一鉤雙魚這些奇遇給的特殊魚沒有算進圖鑑
- 經驗泡泡的經驗變多

The command help is now a clickable book, and admins can pick encounters, fish and bait from lists. The line stays hooked to creatures you catch. Encounters show their name. Pufferfish and anvils are now flung from the water, the electric eel and potion barrel are real things you can see and dodge, the rainbow is visible and has gold, monster towers are random, and letters are numbered keepsakes. Special fish from encounters now count in the book.

## 1.4.0
- 新稀有度「神話」：6 種，條件很刁，例如滿月晴朗夜晚的深海、雷雨的沙漠。條件都對時大約 1000 竿一條
- 神話魚靠近時全服都聽得到，浮標周圍會有一圈光
- 神話魚不管大小都能拿給魚販，換商團的神話裝備
- 圖鑑全收集不用包含神話魚
- 魚可以設定月相：`moon: full` 滿月、`moon: new` 新月
- 沒裝旅行商團也能完整玩：漁夫村民就是魚販，蹲下右鍵或拿著特殊魚右鍵；獎品裡的商團商品換成原版的東西
- 管理員指令 `/fishing next <魚或事件>`：指定下一竿釣到什麼

Works fully without the caravan: fisherman villagers trade special fish, and caravan goods become vanilla items. Six mythic fish with demanding conditions. The whole server hears them approach. New `moon` setting for fish, and `/fishing next` for admins to pick their next catch.

## 1.3.2
- 釣到傳說魚都會全服公告

Every legendary catch is announced.

## 1.3.1
- 修正：和平難度或走太遠時怪自己消失，也會拿到獎品
- 修正：史萊姆還沒打完小隻的就先給獎品
- 修正：大魚和冒煙的徵兆聲音一直重疊，現在每秒一次
- 修正：魚靠近後把魚餌收起來，就不會扣魚餌

Threats that vanish on their own no longer give a prize, slimes must be fully cleared, bobber sounds no longer pile up, and bait is always used.

## 1.3.0
- 一竿只會上來一種東西：普通水花是原版漁獲，有徵兆就是那個東西，不會再兩個一起上來
- 徵兆更明顯：特殊魚的泡泡更密，大魚特別密；怪物會讓浮標周圍的水色變暗
- 想要兩個都給，把 `config.yml` 的 `instead-of-vanilla` 改成 `false`
- 修正：Spigot 上鐵砧雨不會掉、瓶中信釣不到
- 正式支援 Spigot 26.3
- 修正：在室內或天花板低的地方，鐵砧雨不會掉、河豚雨和幻翼會生在屋頂上。現在會從天花板底下出現
- 鐵砧落地會碎開，看得出來砸在哪

Each cast now brings up one thing, and the signs around the bobber are clearer. Set `instead-of-vanilla: false` to get both. Fixed anvil rain and letters in bottles on Spigot, which is now supported. Anvil rain, pufferfish rain and phantoms now work indoors and under low ceilings, and anvils shatter on landing.

## 1.2.0
- 自動更新：開機和每天檢查一次 GitHub，有新版會通知管理員，打 `/fishing update` 下載，重開伺服器換上
- `config.yml` 新增 `updates`：`notify` 只通知（預設）、`auto` 自動下載、`off` 不檢查
- 魚販需要 RandomCaravan 2.19.0 以上
- 採用 GPL v3 授權

Updates itself: admins are told about new versions and can type `/fishing update`. The fishmonger needs RandomCaravan 2.19.0 or newer. Licensed under GPL v3.

## 1.1.0
- 特殊魚 29 → 153 種，海洋、深海、河流、沼澤、叢林、沙漠、雪地、高山、洞穴、蘑菇島、終界……每種地形都有自己的魚
- 原本的 29 種都還在，圖鑑和紀錄不受影響
- 當地的魚比較容易釣到，走到不同地方釣才湊得齊
- 圖鑑改成照地點分章，並多一頁「這裡現在釣得到」，也可以打 `/fishing here`
- 收集獎勵改成 10、25、50、80、120 種和全部
- 魚販大多要大家最近釣到的魚，需要的數量變少，每趟多擺 2 樣
- 新的 `place` 寫法和 `advanced.yml` 的 `places`：加魚更簡單，也能放資料包的生態域

Special fish go from 29 to 153, with their own species for every kind of terrain. The book is now split by place and shows what is biting where you stand. Rewards at 10, 25, 50, 80, 120 and all kinds. The fishmonger mostly asks for fish caught lately. Adding fish is easier with `place`.

## 1.0.0
- 第一版：29 種特殊魚、20 種威脅、17 種驚喜、13 種離譜的東西
- 原版漁獲完全不變，這些都是額外多出來的
- 咬鉤前浮標會有徵兆，可以選擇不拉
- 圖鑑：打 `/fishing` 翻開，記錄最大體長和遇過的事，收集到一定數量有獎勵
- 瓶中信：照座標找箱子，箱子只埋在自然地面，會避開建築
- 5 種魚餌，拿在副手使用
- 搭配 RandomCaravan，商團會多一位魚販

First release: 29 special fish, 20 threats, 17 surprises and 13 absurd catches, all on top of vanilla loot. Signs before the bite, a fishing book with rewards, letters in bottles, five baits, and a fishmonger for RandomCaravan.
