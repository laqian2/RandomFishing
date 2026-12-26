# Contributing

[繁體中文](CONTRIBUTING.md) | **English**

## Reporting a problem

Fill in the form under [Issues](https://github.com/laqian2/RandomFishing/issues/new/choose). If there was an error, include that part of `logs/latest.log`.

## Building

You need JDK 25 and Maven. First put [RandomCaravan.jar](https://github.com/laqian2/RandomCaravan/raw/main/release/RandomCaravan.jar) in a `libs` folder, since its API is needed to compile.

```
mvn package
```

The result is `target/RandomFishing.jar`.

## Where things are

| Path | Contents |
| --- | --- |
| `src/main/java/` | The code |
| `src/main/java/me/qian2/shared/` | Shared by all four Random plugins. The master copy is in [RandomEvents](https://github.com/laqian2/RandomEvents). Do not edit it here, run `bash .github/shared.sh` to take the newest |
| `src/main/resources/` | Default settings |
| `dev/textures/` | Scripts that draw the texture pack |
| `release/` | Read by the updater. Please do not edit by hand |

## Before you change things

- It has to work on both Paper and Spigot. Differences live in `Bobber`.
- Pass every temporary entity through `Beasts.temporary` so it is not saved and gets cleaned up.
- Never break blocks or hurt animals, villagers or decorations. Vanilla catches and their chances must stay.
- Write new text as "Chinese | English".
- Documents come in Chinese and English pairs. Change both.
- Contributions are licensed under [GPL v3](LICENSE).
