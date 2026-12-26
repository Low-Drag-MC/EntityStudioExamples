[All examples](../README.md)

# The Sea in a Bottle

![](images/fishing.jpg)

Someone has put a sea into a bottle: a bottle as large as a church, with a night, a pier and two rowing boats in it. Everything that was
ever lost at sea lives in there, as fish: a teacup with legs, an umbrella that swims, a key with a bite. The keeper wants them for his
album. When enough of them are in it, the largest one wakes, and it wears a lighthouse. A voyage takes about a quarter of an hour, less in
company.

## Try it

1. Go to a flat, open place: the bottle is 70 blocks long and 30 wide. Put it down.

   ```
   /es spawn es_examples_fishing:bottle
   ```
2. **Right click** the glass, and you stand on the pier inside.

| With the rod | |
| --- | --- |
| **Left button** | Hold it and let go to cast: the longer, the farther. When the cork goes under, strike with it. Then hold it to reel in |
| **Right button** | Twitch the lure; with a fish on the hook, give line |
| **Wheel** (or **R** and **G**) | How deep the lure hangs |
| **1 2 3** | The bead that glows, the spoon that glitters, the crumb that smells |

| On the way | |
| --- | --- |
| **Right button** | Step into a boat, weigh the catch and buy at the counter, read the album |
| **W A S D** | Row. **Sneak** steps ashore |
| **B** | The album: what is still missing, and a hint where it lives |
| **X**, held | Out of the bottle |

Up to four sail together, in two boats: one rows, one casts from the bow. They share the album and the pearls.

A line breaks when it is wound in against a fish that pulls, and loses the fish when it hangs loose. No two kinds fight alike: one runs for
its wreck, one leaps, one drags by the beat of its clock, one sprays ink. At eight kinds the storm comes. Row out of the Old One's way when
it aims, for a boat has three planks, and hold it when it tires.

Things to try: look at the bottle from outside while others are in it; let the boat lie still with the oars in; row round the palm island;
stay until the morning.

## How it is made

- There is one entity, the bottle, and whoever is inside rides it. Boats, fish, rods and lines are pictures each client draws by itself.
  Sixty fish cost half a kilobyte a second.
- Fish are not sent about. Server and clients work out the same paths from the same numbers, and only a change of mind is told: it is
  scared, it follows a lure, it bites. The waves are worked out alike as well, in the rules and in the shader, so a boat rides on the
  very water one sees.
- Whoever rows sees their boat answer at once. Their strokes are numbered, and the server's word is set right by those it has not seen yet.
- The rules are plain Java. Bots of three skills, in crews of one, two and four, played hundreds of voyages to set strengths, prices and
  how many kinds wake the Old One.
- The night is there only for who is inside, whatever the hour is outside: the sky is painted on the inside of a shell, with the
  constellations of the lost things, and the fog, the clouds and the clock follow.
- All light is baked, in a channel each for the moon, the lanterns and the sky, and mixed in the shaders by a small picture of numbers:
  how rough it is, where the lamps are, when the lightning was. The water knows where the boats and the corks are and makes their rings
  and wakes by itself.
- A fish's clips move only its fins. A control rig bends its spine to where it swims, how fast it is and how hard it pulls.
- Hands go to the oars' grips and to the reel by an animation layer in a prefab of its own, which the bottle puts on whoever sails.
- The plates of the album are photographs of the models, painted over by a script: washes, ink lines, paper.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.fishing`, the files in `assets/es_examples_fishing/`.

| | |
| --- | --- |
| `FishingExample` | What the example registers, and where it starts |
| `BottleComponent`, `Game`, `SeaNews`, `KitComponent` | The bottle and who sits in it, the voyage it runs, what clients are told of it, and what a sailor wears |
| `Chart`, `Report`, `Hands`, `FishingAct` | What changes seldom, what moves, what a player's hands do, and what a player asks for |
| `rules/` | The sea as plain Java: the waves, the boats, the fish and what they like, the line, the Old One, the voyage. `Balance` has the numbers |
| `Place`, `Parts`, `SeaLook` | Where the bottle lies, what its parts are called, and what the shaders are told |
| `client/SeaView`, `BoatLook`, `FishLook`, `LineLook`, `RodLook`, `OldLook` | The voyage as it is shown, a moment late, and all that is drawn of it |
| `client/Angling`, `Oars`, `Arms`, `LeapEye` | The rod and the oars in one's own hands, how the hands reach them, and the eye when the Old One leaps |
| `client/Night`, `Clock`, `Air`, `Mips` | The night inside, its hours, haze and fireflies, and pictures that stay calm from afar |
| `client/Hud`, `AlbumScreen`, `CounterScreen`, `ResultScreen`, `Lessons`, `Cards` | The interface, and what it teaches until one has done it |
| `client/Effects`, `Sounds` | One list of all that happens, with its sound and its effect; and the music and all that goes on for longer |
| `dev/` | The code that made the files: the import, the shader graphs, the effects, the prefabs; its scenarios, the bot that plays, and a film. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/fishing/` | The Blender scripts that model and paint the fish, the boats, the pier and the sea floor and bake their light, the scripts that draw the sky, the effects, the plates and the interface, and in `sound/` those that make the sounds and the music |

## Credits

The models, textures, effects, music and sounds are all made by those scripts. The recordings the sounds are put together from are
CC0, and [`tools/ai_playground/fishing/sound/SOURCES.md`](../tools/ai_playground/fishing/sound/SOURCES.md) names each. The lettering is *IM Fell English* by Igino Marini,
*Caveat* by the Caveat project and, for Chinese, a part of *LXGW WenKai* by LXGW, all under the SIL Open Font License (texts in
[`font/`](../src/main/resources_ai_playground/assets/es_examples_fishing/font)).
