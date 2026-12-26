[All examples](../README.md)

# This Side Up

![](images/gravity.jpg)

You are packed into a crate the size of a house with a shipment of living china, and it does not mean to arrive whole. Six sides,
six colours, and on each the sign *This side down*: shoot one, and that is where down is. Everything in the crate falls there, the
vases with their cleavers, the teapots, the barrels of fireworks, and you, who land on your feet. China does not.

## Try it

1. Go to a flat place with about 15 blocks free each way and put the crate down.

   ```
   /es spawn es_examples_gravity:arena
   ```

2. Press the **using key** (right click) on it from outside. You are in, with three guns, and the first of five waves is on its way.

| Key | |
| --- | --- |
| **Left click** | Shoot |
| **1 2 3**, or the wheel | *Pulse*, quick and exact: the one for the signs. *Glue Orbs*, which fall as everything does, and burst. *Chopsticks*, which take a crate or a barrel by a gold thread, and at the next click throw it |
| **Right click** | Let go of what the chopsticks hold |
| **R** | Again, once it is over |
| **X** | Leave. You are put back where you were |

A gun kills for a hundred points, a fall for two hundred, and each more that breaks in the same turn is worth more still, and mends
you a little. A crate or a barrel that falls on somebody counts as well. It takes two and a half seconds until another sign
answers.

The last wave has the General Urn in it. No gun does more than glance off. It has to fall three times, and after the first it knows
what is coming and holds on to the ground: turn the room while both its hands are busy, or shake it loose with a glue orb. Its
fists send a ring over the ground: jump.

Others can come in at any time, and more foes come for more players. Whoever breaks is put together again at the next wave, if
somebody is still up.

Things to try: break eight with one turn; throw a barrel into a crowd; stand behind one of the lacquered blocks while the crates
rain past; do without the guns altogether.

## How it is made

- The gravity is real. Nothing rotates the room: EntityStudio's movement and MineBox3D's bodies are told another down, and players,
  walkers, crates and shards fall there, walk there and stand upright there. The view comes over by itself, about what it looks at.
- The server has one component for the crate, one for each player's kit and one for each foe. What clients see and hear of it are
  cues, one line each; what is drawn, from the streak of a shot to the last splinter, each client makes by itself.
- What a shot hits is found on the shooter's machine, at once, and the server checks that it can have been.
- All light in the crate comes from its own shader graph: eight lanterns that swing where they are thrown, the six walls lighting
  each other, the signs, every flash and shadow. It is told all that by one picture of 64 pixels, written anew each frame. Glaze
  and gold mirror the room as the box it is, so nothing has to be rendered twice.
- The china really is in pieces: Blender breaks each model into shards once, with clay on the edges, and they fall by a small
  simulation of their own, to whichever side is down.
- The guns in view hang on springs: they lag behind the look, kick, float up in a fall and dip with the landing.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.gravity`, the files in `assets/es_examples_gravity/`.

| | |
| --- | --- |
| `GravityExample` | What the example registers, and where it starts |
| `ArenaComponent`, `Round`, `Door` | The crate, the game that goes on in it, and going in and out |
| `KitComponent`, `KitInput`, `Keys` | What a player wears while they play: health, guns, keys |
| `WalkerComponent`, `DroneComponent`, `GeneralComponent` | The foes, each a `FoeComponent` |
| `LooseComponent`, `BoltComponent` | Crates, barrels and orbs, as rigid bodies; and what the teapots spit |
| `rules/` | The room's measures, waves, points, harm and aiming, as plain Java, tested without a game |
| `client/ArenaLook`, `Show`, `Lanterns`, `Lights`, `Board` | What is seen of the crate, one cue at a time, and the light in it |
| `client/KitLook`, `Hands`, `Eyes`, `Turn` | The guns in view, the camera, and what a turn does to the picture |
| `client/FoeLook`, `GeneralLook`, `Figure`, `Shards` | The foes, and what is left of them |
| `client/Hud`, `Slip`, `Notices` | The interface, and the delivery slip at the end |
| `dev/` | The code that made the files: the import, the shader graphs, the effects, the prefabs; and a bot that plays the game. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/gravity/` | The Blender scripts that model, paint, animate and break the china and build the crate, the scripts that make the pictures, and in `sound/` those that make the sounds and the music |

## Credits

The models, textures, animations, effects, music and sounds are all made by those scripts; the recordings some of the sounds are
put together from are CC0, and [`tools/ai_playground/gravity/sound/SOURCES.md`](../tools/ai_playground/gravity/sound/SOURCES.md) names each. The lettering is
*Saira Stencil One* by Hector Gatti and Omnibus-Type, and *ZCOOL QingKe HuangYou* by the ZCOOL team, both under the SIL Open Font
License ([text](../src/main/resources_ai_playground/assets/es_examples_gravity/font/stencil_license.txt)).
