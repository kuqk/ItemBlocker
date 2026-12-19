# Building from source

You need Java 21 to build. The plugin itself is compiled for Java 16.

```bash
git clone https://github.com/kuqk/ItemBlocker.git
cd ItemBlocker
./gradlew build
```

The jar is written to `build/libs/ItemBlocker-<version>.jar`.

## Useful tasks

| Task | Does |
|---|---|
| `./gradlew test` | Runs the tests, on a mock server |
| `./gradlew runServer` | Starts a Paper 1.21.11 test server with the plugin |
| `./gradlew runServer -Pmc=26.4.1` | Starts a Paper 26.4.1 test server with the plugin using Java 25 |

## Layout

| Folder | Contains |
|---|---|
| `src/main` | The plugin, compiled against the Spigot API so it runs on every platform |
| `src/paper` | Extras for Paper and its forks, such as the Folia schedulers |
| `src/integrations` | Hooks into WorldGuard and PlaceholderAPI, loaded only when they are installed |
| `src/modern` | Listeners for events of newer versions, such as the 1.21 crafter |
| `docs` | This documentation |

Continuous integration checks the compiled plugin against Spigot and Paper APIs from Minecraft 1.17 to 26.4.1. It includes the Paper extension on Paper 1.20 and newer and the crafter listener on both platforms from 1.21.

## Contributing

Issues and pull requests are welcome on [GitHub](https://github.com/kuqk/ItemBlocker).
