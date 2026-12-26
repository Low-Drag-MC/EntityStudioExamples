[All examples](../README.md)

# The Nursery Floor War

![](images/tabletop.jpg)

It is Christmas Eve, the lamp is still on, and nobody is looking. The tin soldiers have a castle of bricks, the mice a fort of
cheese, and there is one floor for both. Gather buttons and matchsticks, build beds and toy boxes, and send your troops across the
rug until the others have no keep left. A battle takes about ten minutes.

## Try it

1. Go to a flat, open place, 15 blocks free each way, and put the nursery down. It looks its best at night.

   ```
   /es spawn es_examples_tabletop:board
   ```
2. Look at the floor and press **right click**. Choose whom you play against, which side you lead and how well the computer plays.

| | |
| --- | --- |
| **Left click**, or drag a box | Choose. Twice, or with **Ctrl**: all of a kind; with **Shift**: some more |
| **Right click** | Go there, gather that, build on, attack whom you click; from a building: where those trained there go |
| **A**, then a click | Go there and fight whoever is on the way |
| **S**, **H** | Stop; stay and hold the place |
| **Q E R F G** | What the cards on the right show: train or build |
| **Ctrl** and **1** to **9**, then the number | Give them a number, and call them by it; twice looks at them |
| **I**, **Space**, **Backspace** | The next worker with nothing to do; where the last alarm was; home |
| **W A S D**, arrows, the screen's edge, wheel, **Z C** | Move, near and turn the view |
| **Esc** | Put down what is in hand; then the menu |

Workers bring buttons and matches to the keep. Beds are what an army sleeps in: no bed, no soldier. A toy box trains the
infantry, the workshop makes the heavy one and lets the hero come, and a tower shoots by itself. The three reels on the
rug go to whoever stands at them alone for a while, and give a little to whoever has them. Cannons and rams are for walls; muskets
and slings are for whoever carries a blade; and blades are for cannons.

A friend can sit down at the other side, or beside you to lead the same army with you, and whoever comes by can look on. You can stand
up and walk about while the battle goes on. Whoever is more than 40 blocks away, or gone from the server, for half a minute loses their
seat: the computer leads their side until they sit down again. Once nobody who plays is left the battle is over, and none is kept when
the world is closed.

Things to try: let two computers fight it out and only look, from as near as the wheel goes; set a castle on fire; fire a cannon near the
cat; look at the pictures on the wall, and out of the window.

## How it is made

- The rules are plain Java: a world of a few hundred numbers that goes on 20 times a second on the server and can play a
  whole battle in a test in about a second. The computer gives its orders through the same door as a player, and sees no more.
- What clients are told is only what changed, packed into bits: 200 units on the march are about 4 KB a second. Each client then
  shows all of it a moment late, so that nobody ever jumps.
- No unit is an entity. Each is a prefab of the client's own with its bones, its clips and an animation graph; all of a kind that
  share a mesh are one draw, and what tells one from another, its flash, its dye, how far the fire has eaten it, is data of that mesh.
- The room has a light of its own, in one shader graph: a lamp, the moon through the window, the candles of the tree, and every
  shot and fire. What stands on the floor is drawn from above into a small picture of heights each frame, and going over that picture once
  away from each light says how high every place lies in shade: soft shadows of everything on everything, worked out
  beside the game.
- A building burns, is hammered together and falls apart in the same shader, by three numbers; what is only planned is drawn in chalk.
- The view is a camera component with a lens held close to something small. It opens over the player's own, and the level round the
  nursery goes dark until they stand up again.
- The march is played twice at once, by a music box and by an orchestra: as the fighting gets fierce, one gives way to the other.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.tabletop`, the files in `assets/es_examples_tabletop/`.

| | |
| --- | --- |
| `TabletopExample` | What the example registers, and where it starts |
| `BoardComponent`, `Battle`, `Seat`, `Mode` | The board, one battle on it, and who sits where |
| `BoardNews`, `BoardOrder`, `BoardAct`, `BoardReply` | What server and clients tell each other |
| `rules/` | The whole game as plain Java, tested without a game: the floor and the ways over it, work, fights, the computer, and the packed picture a client gets |
| `FloorPlan`, `NurseryLook`, `UnitLook`, `PropLook` | Where things stand in the room and what they are called |
| `client/Scene`, `Figurine`, `Structure`, `Shots`, `Squares` | A battle as it is shown: units, buildings, what flies, and the marks on the floor |
| `client/Night`, `Relief`, `Shade`, `Slate` | The light, the heights, the shadows, and the pictures the shaders read them from |
| `client/Baton`, `CommandScreen`, `Minimap`, `Crane` | Whom one has chosen and what a click means, the interface, the small floor, and the view |
| `client/Cue`, `Effects`, `Sounds`, `Cat`, `Train` | What is seen and heard at each moment, the music, and those who take no part |
| `dev/` | The code that made the files: the import, the shader graphs, the effects, the prefabs; and a film. Not in the jar |
| `test/` | Its GameTests, a look at it in the editor, and the test with a server and two clients |
| `tools/ai_playground/tabletop/` | The Blender scripts that model, dress and animate the toys, the mice and their room, the scripts that draw the interface, and in `sound/` those that make the sounds and the music |

## Credits

The models, textures, animations, effects, music and sounds are all made by those scripts. The tunes are Tchaikovsky's; the recordings
the sounds are put together from are CC0 or in the public domain, and
[`tools/ai_playground/tabletop/sound/SOURCES.md`](../tools/ai_playground/tabletop/sound/SOURCES.md) names each. The lettering is *Grandstander* by Etcetera Type Co
and *ZCOOL KuaiLe* by the ZCOOL KuaiLe project, both under the SIL Open Font License
([text](../src/main/resources_ai_playground/assets/es_examples_tabletop/font/latin_license.txt)).
