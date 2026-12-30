# Menu Health Bars

Right-click a stack of Greater Nechryaels and each **Attack** row has its own health bar. You can pick a monster with plenty of HP left before casting another barrage or using a crystal halberd special attack.

The bars sit after the NPC's name and level. The menu keeps its original text colours, order and click actions. Nothing is drawn above the monsters.

![Default menu with six Greater Nechryaels at different health levels](docs/default.png)

## Finding the highest HP

Turn on **Pulse highest HP** to highlight the largest estimated number of hitpoints remaining in the menu. A Greater Nechryael with 159 HP left ranks above a Death spawn with 60 HP left, even if the spawn is at full health.

![The third Attack row pulses green while the other five stay still](docs/pulse.gif)

The highlight follows changes while the menu is open. Tied leaders pulse together. If all comparable values are equal, or fewer than two are available, nothing pulses. The comparison uses the health shown in the menu, including remembered and assumed values. NPCs with a blank bar or no known maximum HP are excluded.

## Options

| Setting | Default | Effect |
| --- | --- | --- |
| Show health bar | On | Green shows remaining health. Red shows the missing portion. |
| Show percentage | Off | Adds the percentage represented by the in-game bar. |
| Show estimated HP | Off | Adds estimated hitpoints if RuneLite knows the NPC's maximum health. |
| Stacks only | Off | Requires two or more different NPCs with Attack options on the same tile in the menu when opened. |
| Pulse highest HP | Off | Pulse the leading bar in green, or its numbers in text-only mode. |
| Remember last HP | On | Keep the last reading for that NPC when its health bar fades. |
| Assume full HP | Off | Show 100% when neither a live nor a remembered reading is available. |

The three display options work independently. Reopen the menu after changing a setting. Other plugins that colour the menu still apply their changes. Disable Monster Menu HP if you want the original text colours.

![Menu with both estimated HP and percentage enabled](docs/numbers.png)

## When the game stops showing HP

Live readings always take priority. **Remember last HP** keeps the last reading in memory for the individual NPC, including damage seen while the menu was closed. It can go stale if the monster heals. Death, despawn or a world hop clears the reading. A respawn starts fresh even if the game reuses the same NPC index.

By default, an NPC with no reading has a blank space. Turn on **Assume full HP** to show a full green bar instead. This can make a monster that was injured before you arrived look healthy and cause it to pulse. The next live reading replaces the assumption. Assumed values are never saved. Turn both options off to show live readings only.

The bar updates on game ticks while the menu stays open. The server reports health in steps, so hitpoints are estimates and may differ from the percentage multiplied by maximum HP. The previews use synthetic NPCs and the plugin's actual bar renderer.

## Local development

Use JDK 21. On Windows double-click **Start Menu Health Bars.cmd**, or run `./gradlew run` from the project directory on macOS or Linux. This starts a separate RuneLite development client with the plugin included. It leaves the normal launcher installation alone. The raw plugin JAR requires a RuneLite host.

Run `gradlew.bat clean check jar` on Windows or `./gradlew clean check jar` elsewhere. The tests use the RuneLite event bus, icon manager and sprite conversion with a simulated game client. They also render all seven visible setting combinations in `build/screens/`.
