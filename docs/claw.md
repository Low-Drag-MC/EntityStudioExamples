[All examples](../README.md)

# Clutch

![](images/claw.jpg)

It is late, it rains, and one arcade still has its lights on. In the machine under the pink sign hangs Clutch, a claw with two
large eyes who wants nothing more than to hold somebody, and is not very good at it. Below lie the heroes of the other examples,
sewn of plush. Put one of each kind on the shelf before the coins run out. A round takes about eight minutes.

## Try it

1. Go to a flat, open place, 5 blocks free to each side and in front, and put the arcade down. It looks its best at night.

   ```
   /es spawn es_examples_claw:arcade
   ```
2. Walk up to the machine and press **right click**.

| | |
| --- | --- |
| **Space**, or left click | Put in a coin; let the claw down; close it early on the way; clap |
| **W A S D**, arrows | Steer the claw, 20 seconds a try |
| Mouse | Lean aside and look past the glass |
| **F**, or right click | Shove the machine, the way you steer. Three quick ones and it tilts, and Clutch sulks |
| **E**, **Esc** | Step back |

What is won falls out of the flap. Right click takes it into your arms, and once more hugs it; left click throws it. Take it to the
shelf, and with a kind that stands there already to the pig, who gives coins for it: more for what is hard to win. Two in one try pay double.

Only friction holds a toy, so where you take it matters: an owl by its belly, a soldier by his chest, never by his boots. Every other try
something is different, and the sign says what: all is wet, the claw is a magnet, the heap goes round, or a golden capsule lies
in it. For the last place on the shelf comes the Big One. It is too heavy for Clutch alone: cheer it on, a clap to every beat.

Anybody can stand beside you and watch, shove, clap along and wait for a turn. Whoever is at the levers gives them on after a try.

Things to try: throw a toy to a friend; shove a toy that hangs on the edge of the chute; leave Clutch alone for a minute; look at
the cabinets.

## How it is made

- The heap is a physics world of its own on the server, ten times as large as it looks, for small things are the hardest to hold. The
  fingers are three motors of limited force, and nothing is ever tied to the claw: what is won was really held.
- The rules, that world and Clutch's feelings are plain Java. Tests play it without a game, and the odds of each toy were measured in
  hundreds of tries.
- Clients are sent only what moves, about 3 KB a second while somebody plays and nothing while all is still. Whoever has the levers
  sees their own carriage answer at once, and the server's goes the very same way a moment later.
- A toy is one skinned mesh with a bone for each part of its body in that world. Once it is won it becomes an entity with one body, and
  its limbs dangle on each client by themselves.
- Clutch plays no clips. Its eyes, lids, brows and fingers are posed in code, by what it feels and what it looks at.
- Whoever carries a toy wears a prefab that holds nothing but one animation layer: over all their own moves it bends both arms to two
  points about the toy. Taking the prefab off frees them.
- All light is baked, but in four parts with a channel each: the sign, the machine, the shelf and the lamps outside. A small
  picture with one row of numbers says each frame how bright each is and in what colour, so the sign can tint the whole room; what moves
  takes the same light out of a grid of places. A picture of how high the heap lies gives the toys their shade.
- The words on the machine's brow are an interface in the level, set in a font of dots.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.claw`, the files in `assets/es_examples_claw/`.

| | |
| --- | --- |
| `ClawExample` | What the example registers, and where it starts |
| `ClawComponent`, `PrizeComponent`, `ClawMessages` | The arcade and who is at its levers, a prize in the level, and what server and clients tell each other |
| `sim/` | The machine as plain Java: the crane, the toys' bodies, the heap, and the packed picture a client gets |
| `rules/` | The round, the happenings, the cheering, and what Clutch feels |
| `ClawRoom`, `ClawLook` | Where things stand and what they are called; what the shaders are told |
| `client/ClawStage`, `Playback`, `Driver` | The arcade as it is shown, a moment late, and the carriage of whoever steers |
| `client/ClawBody`, `ToyModel`, `Floppy`, `PrizeStage`, `Arms` | Clutch, the toys, their limbs, and how one holds them |
| `client/ClawScreen`, `ClawHud`, `ClawCamera`, `Ticker` | The interface at the machine and away from it, the view, and the words that run |
| `client/Lamps`, `Heap`, `Slate`, `Mips` | The light, the heights of the heap, and the pictures the shaders read them from |
| `dev/` | The code that made the files: the import, the shader graphs, the effects, the prefabs; its scenarios and a film. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `claw/toys.json` | Each toy's parts, weight, worth and where it is best held |
| `tools/ai_playground/claw/` | The Blender scripts that model, sew and paint the toys and the arcade and bake its light, the scripts that draw the prints and the interface, and in `sound/` those that make the sounds and the music |

## Credits

The models, textures, effects, music and sounds are all made by those scripts. The recordings the sounds are put together from are
CC0, and [`tools/ai_playground/claw/sound/SOURCES.md`](../tools/ai_playground/claw/sound/SOURCES.md) names each. The lettering is *Righteous* by Astigmatic,
*Bungee* by David Jonathan Ross, *ZCOOL QingKe HuangYou* by the ZCOOL project and *Fusion Pixel* by TakWolf, all under the SIL Open
Font License (texts in [`font/`](../src/main/resources_ai_playground/assets/es_examples_claw/font)).
