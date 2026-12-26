# EntityStudio Examples

Ten things made with [EntityStudio](https://github.com/Low-Drag-MC/EntityStudio), in one NeoForge mod for Minecraft
1.21.1. Play them, read how they are made, and copy what you need.

**The examples:** [The sports car](#the-sports-car) · [The cinderfall fight](#the-cinderfall-fight)

**The AI playground**, eight games an AI made by itself, from the idea to the last sound: [Living chess](#living-chess) ·
[The owl's shop](#the-owls-shop) · [Croak & Roll](#croak--roll) · [This Side Up](#this-side-up) ·
[The Hill That Walks](#the-hill-that-walks) · [The Nursery Floor War](#the-nursery-floor-war) · [Clutch](#clutch) ·
[The Sea in a Bottle](#the-sea-in-a-bottle)

## How to try them

1. **Start the game.** You need Git and [JDK 21](https://adoptium.net/temurin/releases/?version=21).

   ```
   git clone https://github.com/Low-Drag-MC/EntityStudioExamples.git
   cd EntityStudioExamples
   ./gradlew runClient
   ```

   The first start takes a while: it downloads Minecraft, EntityStudio and everything they need. There is nothing to
   install by hand.

2. **Make a world.** Game mode *Creative*, world type *Superflat*, commands allowed.

3. **Pick an example below.** Press **T** and enter its commands, one line at a time.

`/es clear` takes away what you put down with `/es spawn`, all of it at once.

<details>
<summary>In your own game instead</summary>

Run `./gradlew build` and put `build/libs/es_examples-1.21.1-<version>.jar` into your `mods` folder, together with
EntityStudio, LDLib2 and Photon. You need NeoForge 21.1.219 or newer.

</details>

## The examples

### The sports car

<img src="docs/images/vehicle.jpg" width="640" alt="A red sports car sliding through a turn">

A car to drive, with five gears, nitro, headlights and a seat for a friend.

```
/es spawn es_examples_vehicle:sports_car
/es mount @s driver es_examples_vehicle:driver
```

Walk up to the car and press **G**. **W A S D** drives, **Space** is the handbrake, **Ctrl** the nitro, **F5** changes the
view.

What it shows: a movement of the mod's own, seats, an animation node, sound, lights and a HUD.

→ [All keys, and how it is made](docs/vehicle.md)

### The cinderfall fight

<img src="docs/images/cinderfall.jpg" width="640" alt="A black dragon with glowing wings breathing fire in a ruined court">

A dragon in a crater of lava, and a blade and a bow to fight it with.

```
/es scene place es_examples_cinderfall:cinderfall ~-82 ~40 ~-36
/tp @s ~ ~54 ~ 0 0
/spawnpoint
/give @s es_examples_cinderfall:zuijin
/give @s es_examples_cinderfall:xingqi
/gamemode survival
```

You stand at the gate. Put on armour, take a weapon in hand and walk in. The difficulty must not be *Peaceful*.
**Left click** attacks, **right click** guards or aims, **Left Alt** dashes, **R** is the skill.

What it shows: abilities, montages, a boss that thinks with a State Tree, a scene prefab, cutscenes, and music that follows
the fight.

→ [All moves, and how it is made](docs/cinderfall.md)

## The AI playground

### Living chess

<img src="docs/images/chess.jpg" width="640" alt="Statues of knights on a chessboard">

Chess against the computer or a friend. The pieces are statues that walk to their squares and fight for them.

```
/es spawn es_examples_chess:board
```

**Right click** the board and press **Begin**. Then click a piece, and one of the squares that light up.

→ [All controls, and how it is made](docs/chess.md)

### The owl's shop

<img src="docs/images/shop.jpg" width="640" alt="An owl behind the counter of its shop">

You have a shopping list and too little money. Haggle with the owl, or steal when it looks away.

```
/es spawn es_examples_shop:shop
```

The shop is built round you. **Right click** the owl and choose an errand; *Breakfast* is the easy one.

→ [All controls, and how it is made](docs/shop.md)

### Croak & Roll

<img src="docs/images/band.jpg" width="640" alt="A band of monsters on a stage in a swamp, with notes running down four strings">

A rhythm game: keep a band of four monsters in time, alone or with up to three friends.

```
/es spawn es_examples_band:stage
```

**Right click** the snail with the gramophone and choose a song. Press **D F J K** as the buds reach their rings.

→ [All controls, and how it is made](docs/band.md)

### This Side Up

<img src="docs/images/gravity.jpg" width="640" alt="A porcelain general in a room with coloured walls">

A shooter in a crate full of living china. Shoot the sign on a wall, and that wall becomes the floor.

```
/es spawn es_examples_gravity:arena
```

**Right click** the crate from outside to get in. **Left click** shoots, **1 2 3** changes the gun, **X** leaves.

→ [All controls, and how it is made](docs/gravity.md)

### The Hill That Walks

<img src="docs/images/colossus.jpg" width="640" alt="The mossy stone face of a giant, with a tree on its shoulder">

Climb a giant of stone, 25 blocks high, and break the three mirrors on it.

```
/es spawn es_examples_colossus:arena
```

It needs 50 free blocks each way. Stay on foot: who flies only looks on. Walk up to the hill and it wakes. Walk into moss
to climb, and hold **right click** when it shakes itself.

→ [All controls, and how it is made](docs/colossus.md)

### The Nursery Floor War

<img src="docs/images/tabletop.jpg" width="640" alt="A castle of toy bricks on a nursery floor">

A small strategy game on a nursery floor: tin soldiers against mice. A battle takes about ten minutes.

```
/es spawn es_examples_tabletop:board
```

**Right click** the floor and choose a side. **Left click** selects, **right click** gives orders. It looks its best at
night.

→ [All controls, and how it is made](docs/tabletop.md)

### Clutch

<img src="docs/images/claw.jpg" width="640" alt="A claw machine full of plush toys, whose claw has a face">

A claw machine whose claw has feelings. Win one toy of each kind before the coins run out.

```
/es spawn es_examples_claw:arcade
```

**Right click** the machine. **Space** puts in a coin and lets the claw down, **W A S D** steers it. It looks its best at
night.

→ [All controls, and how it is made](docs/claw.md)

### The Sea in a Bottle

<img src="docs/images/fishing.jpg" width="640" alt="A pier at night inside a bottle, with a fishing rod in hand">

Fishing at night in a bottle as large as a church, alone or with up to three friends in two rowing boats.

```
/es spawn es_examples_fishing:bottle
```

It needs 70 by 30 free blocks. **Right click** the glass to get in. Hold **left click** and let go to cast; when the cork
goes under, click to strike, then hold to reel in.

→ [All controls, and how it is made](docs/fishing.md)

## Reading the code

No example uses another's code or files, so each can be read, or copied out, by itself.

| | The examples | The AI playground |
| --- | --- | --- |
| Code | `src/main/java/com/lowdragmc/esexamples/<example>/` | `src/main/java/com/lowdragmc/esexamples/ai_playground/<example>/` |
| Prefabs, models, animations, effects, sounds | `src/main/resources/assets/es_examples_<example>/` | `src/main/resources_ai_playground/assets/es_examples_<example>/` |
| Scripts that made the files | `tools/<example>/` | `tools/ai_playground/<example>/` |

`<example>` is the name in its commands: `vehicle`, `cinderfall`, `chess`, `shop`, `band`, `gravity`, `colossus`,
`tabletop`, `claw` or `fishing`. All its ids start with `es_examples_<example>:`. `ESExamples` starts the first two, and
`AiPlayground` the eight games.

Each example's own page says which class does what, and names who made the models, sounds and fonts it uses.

- [EntityStudio in your own mod](docs/your-own-mod.md): the lines for `build.gradle`, and how to ship what you make in the
  editor
- [Tests, and making the files again](docs/tests.md)
