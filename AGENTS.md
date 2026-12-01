# ChestQuest development

ChestQuest targets Minecraft Java 1.21.1 and runs entirely on the Fabric client. Use Java 21 and the Gradle wrapper.

## Architecture

- Capture binds an accepted block interaction in the current client world to a matching standard container handler. A full server slot sync must initialize every observation session. Container slots are bounded by vanilla handler type and count.
- Search uses base registry IDs and localized names. Stable position keys include the dimension and both confirmed halves of a double chest. Profile paths derive from the local save root or normalized server endpoint.
- The client thread owns the profile and the waypoint. A single background executor reads and writes versioned profile documents. File writes receive immutable snapshots and run in submission order.
- Waypoint outlines use Fabric rendering callbacks and vanilla depth-tested lines. HUD and world rendering share the selected key, with dimension checks before distance or direction calculations.

## Conventions

- Keep Minecraft-facing code compatible with the pinned Yarn mappings. Verify mixin targets against mapped bytecode or sources when changing versions.
- Treat handler contents as cached observations with provenance. Preserve labels across refreshes. Exclude player inventory, virtual menus where identifiable, unsupported handlers and unresolved double chests.
- Keep disk and network operations out of rendering. Capture uses messages from normal game interactions and never requests an inventory.
- Use native Minecraft controls and game-rendered item icons. Keep UI text readable on parchment and forest surfaces.

## Testing and release

Run `gradlew.bat clean test build releaseJar` on Windows or `./gradlew clean test build releaseJar` elsewhere. Test the remapped JAR on a clean Fabric 1.21.1 client with only Fabric API. Exercise the scenarios in QA_REPORT.md, including a vanilla multiplayer server. Record actual results and evidence. Ship the remapped JAR under `release/` and keep build tools, game files and profiles outside it.
