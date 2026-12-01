# ChestQuest 1.0.0 for Minecraft Java 1.21.1

ChestQuest is a client-side Fabric mod that remembers the contents of vanilla storage you open. Press **K** to search your cache and **J** to clear an active waypoint.

## Included

- Search by localized item name or registry ID, with cached totals, container coordinates, last-seen times, and same-dimension distances.
- Support for chests, trapped chests, barrels, and placed shulker boxes. Double chests count once and player inventory slots are excluded.
- Depth-tested waypoint outlines, direction and distance in the HUD, recent searches, and favorites.
- Separate local-world and server profiles, with local backups and configurable per-profile indexing.

## Install

Use **Minecraft Java 1.21.1**, **Java 21**, **Fabric Loader 0.16.14**, and **Fabric API 0.116.4+1.21.1**. Download `ChestQuest-1.0.0+mc1.21.1.jar` from **Assets** and place it alongside Fabric API in the client instance’s `mods` folder.

Every result is cached. Open a container again to refresh it. Custom-titled remote containers are skipped. The release passed 14 automated tests and was exercised in Minecraft against an unmodified 1.21.1 LAN host. Dedicated servers and shader mods are outside the verified test matrix.

**JAR SHA-256** `8d2abb011d3a4536f17e2f00f3b3c8467e822244eb5c901ed0fb3c6724025423`
