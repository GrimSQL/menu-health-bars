# Menu Health Bars

A small green and red health bar sits beside each NPC **Attack** entry in RuneLite's right-click menu. Compare monsters with the same name without changing the order of the menu or adding overhead graphics.

![Default menu with six Greater Nechryaels at different health levels](docs/default.png)

## Options

| Setting | Default | Effect |
| --- | --- | --- |
| Show health bar | On | Green shows remaining health. Red shows the missing portion. |
| Show percentage | Off | Adds the percentage represented by the in-game bar. |
| Show estimated HP | Off | Adds estimated hitpoints if RuneLite knows the NPC's maximum health. |
| Stacks only | Off | Requires two or more different NPCs with Attack options on the same tile in the menu when opened. |

The three display options work independently. Reopen the menu after changing a setting. Other plugins that colour the menu still apply their changes. Disable Monster Menu HP if you want the original text colours.

![Menu with both estimated HP and percentage enabled](docs/numbers.png)

The bar updates on game ticks while the menu stays open. It stays blank while the game provides no health reading. The server reports health in steps, so hitpoints are estimates and may differ from the percentage multiplied by maximum HP. The examples above use synthetic NPCs and the plugin's actual bar renderer.

## Local development

Use JDK 21. On Windows double-click **Start Menu Health Bars.cmd**, or run `./gradlew run` from the project directory on macOS or Linux. This starts a separate RuneLite development client with the plugin included. It leaves the normal launcher installation alone. The raw plugin JAR requires a RuneLite host.

Run `gradlew.bat clean check jar` on Windows or `./gradlew clean check jar` elsewhere. The tests use the RuneLite event bus, icon manager and sprite conversion with a simulated game client. They also render all seven visible setting combinations in `build/screens/`.
