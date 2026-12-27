# Installing LittleTiles (Fabric port)

## Requirements

- Minecraft 26.3
- Fabric Loader 0.19.5 or newer
- Java 25

## Jars to put in `mods/`

Exactly these three:

| Jar | Where it comes from |
| --- | --- |
| `LittleTiles-1.6.0-fabric-port.0.jar` | built here, in `build/libs/` |
| `CreativeCore.jar` | built here, in `CreativeCore/build/libs/` |
| `fabric-api-0.165.0+26.3.jar` | [Fabric API](https://modrinth.com/mod/fabric-api), version 0.165.0+26.3 |

Use the `CreativeCore.jar` built from this repository, not a download. Nothing else is needed (Mod Menu is optional).

Every player needs all three. A dedicated server boots with these jars and passes the game tests; playing on a separate remote server is not tested yet.

## Building the two jars

With Java 25 (set `JAVA_HOME` to it):

```
sh gradlew jar :CreativeCore:jar
```

## Checking the built jars (developers)

`runProduction` starts a normal, non-development client with the built jars, using `build/run/production/` as its game directory.
`-PprodTest` adds the client game tests; look for `LTTEST` in the output.

```
gamescope --backend headless -- sh gradlew runProduction -PprodTest
```
