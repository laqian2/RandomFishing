# 一起改

**繁體中文** | [English](CONTRIBUTING.en.md)

## 回報問題

到 [Issues](https://github.com/laqian2/RandomFishing/issues/new/choose) 照表單填。有錯誤訊息的話，請附上 `logs/latest.log` 裡的那一段。

## 自己編譯

需要 JDK 25 和 Maven。先把 [RandomCaravan.jar](https://github.com/laqian2/RandomCaravan/raw/main/release/RandomCaravan.jar) 放進 `libs` 資料夾，編譯時要用到它的 API。

```
mvn package
```

做好的檔案在 `target/RandomFishing.jar`。

## 檔案在哪

| 位置 | 內容 |
| --- | --- |
| `src/main/java/` | 程式 |
| `src/main/java/me/qian2/shared/` | 四個 Random 插件共用的，正本在 [RandomEvents](https://github.com/laqian2/RandomEvents)，這裡不要改，跑 `bash .github/shared.sh` 拿最新的 |
| `src/main/resources/` | 預設的設定檔 |
| `dev/textures/` | 畫材質包的腳本 |
| `release/` | 自動更新讀這裡，請不要手動改 |

## 改之前

- Paper 和 Spigot 都要能用，兩邊的差異集中在 `Bobber`。
- 生出來的臨時實體都要經過 `Beasts.temporary`，這樣才不存檔、會被收掉。
- 不能破壞方塊，也不能傷到動物、村民和擺設。原版釣得到的東西和機率不能少。
- 新文字寫成「中文 | English」。
- 說明文件中英分頁，改了一邊，另一邊也要改。
- 送出的內容會採用 [GPL v3](LICENSE)。
