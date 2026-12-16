# Dungeon RPG

A real-time, tile-based dungeon crawler built in Java 21 with JavaFX, made as a
3-month university project. You fight through three dungeon levels of rats, orcs
and dart traps, buy weapon upgrades from a merchant, and face a knight boss.

The project practises core programming skills: 2D arrays, loops, methods, classes,
inheritance (an abstract `Entity` class), enums, file handling (levels are read from
text files), a game loop and JUnit unit tests.

## Getting started

### What you need to install

| Install | Where to get it | Notes |
| --- | --- | --- |
| **Java 21 JDK** | [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21) | Any JDK 21 or newer works |
| **VS Code** *or* **IntelliJ IDEA Community Edition** | [code.visualstudio.com](https://code.visualstudio.com) / [jetbrains.com/idea](https://www.jetbrains.com/idea/download) | Either editor works |
| **Extension Pack for Java** (VS Code only) | VS Code Extensions panel, by Microsoft | Includes Java language support, the debugger, Maven support and the test runner |

Nothing else needs installing by hand. JavaFX 21 and JUnit 5 are listed in `pom.xml`
and download automatically the first time the project is opened (this needs internet).

### Running in VS Code

1. **Open the project folder**: File → Open Folder → `Uni-Digital-Artifact`
   (the folder that contains `pom.xml`, not a folder above it).
2. **Wait for the Maven import** to finish in the status bar. This downloads JavaFX and JUnit.
3. **Run the game**: open `src/main/java/com/lewis/rpg/Launcher.java` and click **Run**
   above `main`. Always start from `Launcher` - running `App` directly gives a
   "JavaFX runtime components are missing" error.
4. **Run the tests**: open the **Testing** panel (flask icon) and press ▶ Run Tests.

If VS Code reports a Java version error, open the Command Palette (Cmd/Ctrl + Shift + P)
→ *Java: Configure Java Runtime* and choose JDK 21.

### Running in IntelliJ IDEA

1. **Open this folder** in IntelliJ (File → Open → `Uni-Digital-Artifact`).
   It detects `pom.xml` as a Maven project and downloads JavaFX and JUnit.
   If it asks, click *Load Maven Project* / *Trust Project*.
2. **Set the JDK to Java 21**: File → Project Structure → Project → SDK.
   If you don't have one, choose *Add SDK → Download JDK* → version 21, vendor
   *Eclipse Temurin*.
3. **Run the game**: open `src/main/java/com/lewis/rpg/Launcher.java` and click the
   green ▶ next to `main`. Alternatively, in the Maven panel run
   *Plugins → javafx → javafx:run*.
4. **Run the tests**: right-click `src/test/java` → *Run 'All Tests'*.

## Controls

| Key | Action |
| --- | --- |
| Arrow keys / WASD | Move (hold to keep walking) |
| Mouse | Aim |
| J | Swing the sword towards the cursor |
| K | Shoot an arrow at the cursor |
| Walk into the merchant (`$`) | Open the shop |
| 1 / 2 (in the shop) | Buy a sword / bow upgrade |
| Esc (in the shop) | Leave the shop |

## How the game works

- **Moving:** the player steps one square at a time and glides smoothly between squares.
- **Chests** give 10 gold. **Keys** open locked **doors**.
- **Checkpoints** (`R`): step on one and that level remembers it. At 0 HP you go
  straight back to the level's last checkpoint with full health.
- **Stairs:** `+` goes on to the next level, `-` goes back. Each level keeps its
  state when you leave it.
- **Combat:** the sword hits everything in its arc once per swing (3-5 damage);
  arrows fly to the cursor (2-3 damage). Each upgrade adds +5 to the sword or +3 to the bow.
- **Enemies** wake up when you come near, chase you, flash a red `!` as a warning,
  then attack. Each one runs a small state machine: IDLE → CHASE → WINDUP → BITE → COOLDOWN.

| Enemy | HP | Damage | Gold |
| --- | --- | --- | --- |
| Rat (`r`) | 6 | 1-3 | 5 |
| Orc (`O`) | 50 | 10-15 | 20 |
| Knight boss (`B`) | 120 | 12-18 | 100 |

- **Dart traps** (`> < ^ v`) are built into walls and fire a dart (12 damage) every
  few seconds, glowing just before they fire.
- **Rat nests** (`N`) release a rat every 3 seconds while you are within 15 squares,
  with at most 3 of their rats alive at once.
- **The merchant's shop** pauses the game. Sword upgrades cost 15 / 30 / 60 gold,
  bow upgrades 20 / 40 / 80.
- The knight plays a death animation when defeated.

## Level files

Levels live in `src/main/resources/levels/` as text files, one character per square.
Every line must be the same length, and every level the same size as level 1
(the window is sized from it). The level order is set in `LEVEL_FILES` in `App.java`.

| Symbol | Meaning | Symbol | Meaning |
| --- | --- | --- | --- |
| `#` | Wall | `.` | Floor |
| `P` | Player start | `R` | Checkpoint |
| `C` | Chest (10 gold) | `K` | Key |
| `D` | Locked door | `T` | Wall torch |
| `+` | Stairs to the next level | `-` | Stairs back to the previous level |
| `r` | Rat | `O` | Orc |
| `B` | Knight boss | `N` | Rat nest |
| `$` | Merchant | `> < ^ v` | Dart trap, firing that way |

A level with no `P` starts the player on its stairs. An unknown symbol stops the
game with a message giving its line and column.

## Project structure

```
src/main/java/com/lewis/rpg/
├── Launcher.java             Run this from IntelliJ
├── App.java                  JavaFX window, keys, mouse and the game loop
├── model/                    Game rules - no JavaFX code here, so they can be unit tested
│   ├── GameState.java          Every rule: movement, combat, levels, the shop, respawning
│   ├── Shop.java               Upgrade prices and buying rules
│   ├── world/                  The dungeon itself
│   │   ├── Level.java            One floor: its map, enemies, traps, nests and checkpoint
│   │   ├── GameMap.java          The 2D int array of tiles + helper methods
│   │   ├── Tile.java             Tile numbers stored in the map array
│   │   └── Direction.java        UP / DOWN / LEFT / RIGHT
│   ├── entity/                 Things with HP that move around
│   │   ├── Entity.java           Abstract base class: name, HP, position, gliding, hurtbox
│   │   ├── Player.java           Extends Entity: gold, keys, weapon levels
│   │   └── Enemy.java            Extends Entity: rat / orc / knight stats and state machine
│   ├── combat/                 Attacks and damage
│   │   ├── Combat.java           Random damage rolls
│   │   ├── Hitbox.java           Rectangles for hit checks
│   │   ├── MeleeSwing.java       The sword's hitbox while it swings
│   │   ├── Arrow.java            An arrow in flight
│   │   └── DamagePopup.java      Floating damage numbers
│   └── hazard/                 Things in a level that hurt or spawn
│       ├── DartTrap.java         A wall trap's firing timer
│       ├── Dart.java             A dart in flight
│       └── RatNest.java          Spawns rats when the player is near
├── view/
│   └── GameRenderer.java       Loads the images and draws every frame on a Canvas
└── util/
    └── LevelLoader.java        Reads the level text files into Levels

src/main/resources/
├── images/
│   ├── tiles/        floor, walls, doors, wall torch
│   ├── items/        key, chest
│   ├── characters/   player, bow animation, merchant, rat, orc, knight
│   ├── traps/        dart trap, dart, rat nest
│   └── effects/      arrow, sword swing
└── levels/           level1.txt, level2.txt, level3.txt

src/test/java/com/lewis/rpg/model/   JUnit tests: GameStateTest, CombatTest,
                                     DartTrapTest, RatNestTest, ShopTest
src/test/resources/levels/           test_small.txt (a small level used only by the tests)

art/                  Source art: Piskel project and single knight frames (not loaded by the game)
```
