# ChestQuest 1.0.0 QA report

Tested 1 December 2026 in Sydney time on Windows with Microsoft OpenJDK 21.0.13.1, Minecraft Java 1.21.1, Fabric Loader 0.16.14 and Fabric API 0.116.4+1.21.1. The test clients used isolated game directories. The final multiplayer host ran the original Minecraft client and integrated LAN server with no mods.

## Build and automated regression

`./gradlew.bat clean test build releaseJar` completed successfully. Gradle reported **14 tests passed, 0 failures and 0 errors**.

| Area | Result | Evidence |
| --- | --- | --- |
| Aggregation, filtering and search | PASS | Five tests covered ID and localized Unicode matching, unknown registry IDs, base-item aggregation, age and invalidity filters, scope, distance sorting and capped rows with exact totals. |
| Profile identity and JSON | PASS | Seven tests covered symmetric double-chest keys, world and server namespaces, same-name save paths, round trips, corrupt-primary recovery, corrupt-without-backup reset and unsupported newer schema preservation. |
| Capture timeout and waypoint dimension guard | PASS | Two tests checked the pending timeout boundary and dimension matching. |
| Release contents | PASS | One remapped JAR in `release/`. Inspected the client-only entrypoint, refmap, declared dependencies, compiled classes, original icon and license. |

## Compiled Minecraft regressions

The capture and rendering checks began on an earlier build of the remapped JAR. The final JAR was subsequently launched in an isolated Fabric client, opened a local save, and connected to the unmodified LAN host. The last change adjusted singular labels in the search totals and cleaned up a capture source import and line break.

| Scenario | Result | Observation |
| --- | --- | --- |
| Single chest and player-slot exclusion | PASS | A vanilla chest with 12 iron ingots produced exactly 12 in its record while the hotbar contained another 40. |
| In-session inventory removal and insertion | PASS | Moving the 12 ingots out produced an empty snapshot. Moving the 40 from the hotbar into the chest produced exactly 40. Both snapshots recorded local-action provenance. |
| Barrel, trapped chest and placed shulker box | PASS | The three opened containers recorded 7, 9 and 5 ingots respectively with their expected types and server-sync provenance. |
| Empty chest and unsupported inventory | PASS | A legitimately opened empty chest produced an empty server-sync record. The ender-chest interaction produced no record. |
| Double chest from both halves | PASS | Halves containing 11 and 13 ingots produced one record with two positions and 24 ingots when opened from both sides. Reopening the other half on the unmodified LAN host kept the same key and total. |
| Vanilla multiplayer and indexed-only search | PASS | The clean Fabric client joined a vanilla 1.21.1 LAN host. A fresh server profile found zero cached ingots before any open during the first LAN test. On the final vanilla host, opening the barrel added just 7 to the existing 24. |
| Local and server profile switch | PASS | The final client opened a local save and got zero results, then switched to the LAN endpoint and loaded its own 24-ingot record. Profile JSON contained independent local and server documents. |
| Named remote menu rejection | PASS | A legitimate remote chest with a custom title and 17 diamonds opened in Minecraft. ChestQuest returned zero diamonds and created no record for the chest. |
| Search and details | PASS | Registry ID and item-name queries returned expected quantities. Native item icons, cached age, dimensions and distance rendered. A renamed double chest displayed its label and contents. Favorite and recent entries were persisted. |
| Dimension switching | PASS | The Overworld target’s HUD showed only its target dimension and coordinates in the Nether. Current-dimension search found zero, all-dimension search showed 24 without a distance, and returning to the Overworld restored the outline and distance. |
| Waypoint rendering and clear | PASS | The gold outline covered both halves. A solid stone wall occluded it while HUD guidance remained. At 2,109 blocks the unloaded target retained only HUD guidance. Returning restored the outline. Pressing J cleared both visuals. |
| Disable per profile | PASS | With indexing disabled, opening a shulker box containing 5 ingots created no record. Re-enabling restored the existing 7-ingot result. |
| Confirmed block removal | PASS | Changing one loaded half of the double chest to air marked the paired record invalid. Search dropped from 31 ingots in two records to 7 in one. |
| Restart and corrupt profile | PASS | After closing the client and damaging its disposable primary JSON, the final JAR recovered the backup at login. The UI showed the recovery notice, 24 ingots and the saved label. The corrupt file was preserved as a recovery file. |
| GUI scales | PASS | At GUI scales 1 and 2, the search field, parchment text, row metadata, focus and action buttons rendered and accepted input at 900 × 600. |

Representative Minecraft screenshots are in `.tooling/runtime/guest/screenshots/`. The filenames ending in `20.41.47.png`, `20.41.48.png`, `20.43.02.png`, `20.43.04.png`, `20.46.09.png` and `20.46.30.png` show the outline, wall occlusion, dimension HUD, cross-dimension results, profile recovery and post-removal results. Client and host logs are under `.tooling/runtime/`.

## Defects found and fixed

- Compilation failed when persistence used a Gson API newer than Minecraft 1.21.1 ships. The build now uses the bundled Gson type adapter with a non-lenient reader and an end-of-document check.
- The actual client blurred backgrounds and labels because the native screen render pass applied its default blur over the already drawn panels. The ChestQuest screens now supply their own background and retain native widgets and tooltips. Retested in-game at scales 1 and 2.
- The result count used a plural noun for a single container. The final build displays `24 known items in 1 container`, verified in the recovery scenario.

## Remaining coverage and limitations

| Scenario | Result | Follow-up |
| --- | --- | --- |
| Dedicated server and third-party menu plugins | NOT TESTED | On a server you administer, open each supported container and an unrelated plugin menu. Vanilla LAN was tested. A virtual menu that precisely mimics a vanilla response after a matching interaction cannot be authenticated by the client. |
| Disconnect before full sync and race at close | NOT TESTED in Minecraft | On an authorized high-latency test server, close immediately or disconnect during opening, then reconnect and check the profile for false empty records or wrong coordinates. The timeout boundary is unit-tested. |
| Shader mods, high GUI scales, live window resize and long localized titles | NOT TESTED | Repeat the search and wall-occlusion checks with the desired shader or GUI scale. Check truncation and tooltips with a long custom label. |
| Schema migration from older releases | NOT APPLICABLE | This is the first schema. A test verifies that newer profiles are preserved. |

Search uses base registry IDs. Custom-titled remote containers are skipped. Export/import is deferred. ChestQuest only observes ordinary client inventory updates. Vanilla can accept player clicks without echoing each predicted slot, so such snapshots carry local-action provenance until a later full sync. All amounts in the UI are labeled as cached.

The first direct-address LAN attempt rejected the test client’s offline session. Using Minecraft’s built-in LAN discovery allowed the local test to proceed. No change to Minecraft’s authentication code or to ChestQuest was required.

## Verified artifact

`release/ChestQuest-1.0.0+mc1.21.1.jar`

SHA-256 `8d2abb011d3a4536f17e2f00f3b3c8467e822244eb5c901ed0fb3c6724025423`
