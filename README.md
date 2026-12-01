<div align="center">

<img src="src/main/resources/assets/chestquest/icon.png" width="80" height="80" alt="ChestQuest pixel-art chest">

# ChestQuest

**Find the items you’ve stored in Minecraft.**

Minecraft Java 1.21.1 · Fabric · Client-side · MIT

[Download](https://github.com/almirarana31/ChestQuest/releases) · [Install](#install) · [Screenshots](#screenshots) · [How to play](#how-to-play) · [Troubleshooting](#troubleshooting)

</div>

ChestQuest remembers the contents of chests, trapped chests, barrels, and placed shulker boxes you open. Search by item name or registry ID to see how many you last saw and where you left them. Pick a result to inspect the container or set an in-world waypoint.

> **Every quantity is cached.** Each result shows when ChestQuest last observed it. Open the container again to refresh its record.

## Screenshots

**Search your storage**

![ChestQuest search screen showing 31 cached iron ingots in two containers, with item icons, coordinates, distances, and last-seen times](docs/screenshots/search.png)

| Container details | In-world waypoint |
| --- | --- |
| ![ChestQuest container details showing cached iron ingots and controls to rename, highlight, copy coordinates, or forget the record](docs/screenshots/container-details.png) | ![A gold outline around a double chest and a HUD showing its name, direction, distance, and cached age](docs/screenshots/waypoint.png) |
| Inspect cached contents, rename containers, or copy coordinates. | Follow the HUD to the selected container. Solid blocks occlude the outline. |

## Install

| Requirement | Version |
| --- | --- |
| Minecraft Java Edition | **1.21.1** |
| Java (64-bit) | **21**, supplied by the official launcher by default |
| Fabric Loader | **0.16.14** |
| Fabric API | **0.116.4+1.21.1** |

1. Open the Fabric Installer, choose **Client**, select **Minecraft 1.21.1** and **Loader 0.16.14**, then install. [Fabric Installer](https://fabricmc.net/use/installer/)
2. Download **`ChestQuest-1.0.0+mc1.21.1.jar`** from the release’s **Assets** and download the matching Fabric API JAR. If you built ChestQuest locally, use the JAR in `release/`. [Fabric API JAR](https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/0.116.4%2B1.21.1/fabric-api-0.116.4%2B1.21.1.jar)
3. Put both JARs in the Fabric instance’s `mods` folder. Create that folder if needed.

   | Platform | Default mods folder |
   | --- | --- |
   | Windows | `%APPDATA%\.minecraft\mods` |
   | macOS | `~/Library/Application Support/minecraft/mods` |
   | Linux | `~/.minecraft/mods` |

   If your launcher uses a custom game directory, use that directory’s `mods` folder.
4. Launch the **Fabric 1.21.1** installation, enter a world, open a container, then press **K** to search.

## How to play

| Action | What to do |
| --- | --- |
| Find an item | Press **K** and type **Iron Ingot** or `minecraft:iron_ingot`. Sort by distance, quantity, or recency. |
| Inspect a result | Click the row to see its contents, cached age, and coordinates. |
| Set a waypoint | Click **Highlight** in the details screen or press **Enter** in the search field to select the first result. |
| Clear a waypoint | Press **J**. Rebind either shortcut in **Options → Controls → Key Binds → ChestQuest**. |
| Reuse a search | Click **Favorite**. Clear the search field and click the heading to switch between favorites and recent searches. |

Use **Settings** to adjust search scope, default sort, maximum cached age, history size, and waypoint behavior. Use **Index here** to disable ChestQuest for the current profile.

## Storage and multiplayer

- ChestQuest observes normal inventory updates from containers you open. Double chests are recorded once, and player inventory slots are excluded.
- Each local save directory and multiplayer address has its own profile under `config/chestquest/`. If a server resets or changes the world behind its address, **Settings → Clear profile** clears the old records after confirmation.
- ChestQuest is installed on the client. Follow the server’s rules on mods. Remote custom-titled containers are skipped. Ender chests and entity inventories are outside the supported set.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| Fabric reports a dependency error | Confirm the launcher selected Fabric for **1.21.1** and that the active instance’s `mods` folder contains one ChestQuest JAR and one matching Fabric API JAR. |
| **K** or **J** does nothing | Close chat or inventory, then check for conflicting keybindings under Controls. |
| Search misses an item or shows an old count | Reopen the container and let it load. Check scope, age limit, and **Index here**. Try the item’s registry ID. |
| The waypoint shows a dimension instead of a distance | Travel to that dimension. An unloaded target in your current dimension still provides HUD guidance. |
| ChestQuest reports a profile recovery or save problem | Check free disk space and write permissions. Recovery files are preserved in `config/chestquest/`. Back up that folder before clearing a profile. |

## Build and verification

Use Java 21 and the included Gradle wrapper.

```powershell
.\gradlew.bat clean test build releaseJar
```

```sh
./gradlew clean test build releaseJar
```

The remapped JAR is written to `release/`. See the [QA report](QA_REPORT.md) for in-game verification, the release checksum, and remaining test coverage. The source is distributed under the [MIT license](LICENSE).
