[All examples](../README.md)

# The Hill That Walks

![](images/colossus.jpg)

There is a valley with one gate, and a hill in it that breathes. Long ago somebody nailed three bronze mirrors to it to keep it
from going where it liked, and it has not slept well since. Climb it, break the mirrors, and it may rest. It does not know that you
mean well.

## Try it

1. Go to a flat, open place, 50 blocks free each way, and put the valley down.

   ```
   /es spawn es_examples_colossus:arena
   ```

   Whoever stands in it, or walks in, is brought to the gate with a sword in hand. Those who fly only look on.
2. Go near, and it wakes.

| Key | |
| --- | --- |
| **Walk into moss** | Climb it; the movement keys go up, down and along |
| **Jump** | On the wall: leap to the next hold, wherever you steer. On foot: over the wave of a stomp |
| **Right click**, held | Hang on tight. When it shakes itself, whoever does not is thrown off |
| **Left click**, hold and let go | Raise the sword and strike. The longer it is up, the deeper it goes |
| **Sneak** | Let go; on foot, roll. A roll as you land takes most of a fall away |

The ring beside you is your strength: it goes while you hang and comes back on stone, on ledges and on foot. The first mirror is on
its left calf, the second high on its back, and the third, on the crown of its head, opens once the other two are gone. When a fist
is stuck in the ground there is a way up its arm. When it kneels there is one up its back.

It lies down for good with whoever is on it. Walk out of the valley, wait a little, and it wakes again. Your time stands there at the
end, with the quickest there has been.

Others can come along at any time, and the giant takes notice of them all. Whoever is struck down stands up again at the edge, but the
mirrors that are not broken yet mend.

Things to try: hold on to its hand while it walks; stand on its shoulder under the cherry tree; come at dusk, or by night, when the
lanterns are lit; look for the other one, on the horizon.

## How it is made

- What the giant does is a short list of acts, each a clip, a start and an aim. Server and clients work its pose out from that alone,
  to the tick, so nobody has to be told where its hand is, and a climber is never corrected.
- A climber's place is kept in the space of the bone under them, over a table of rounded boxes. The player's own machine moves them at
  once, says which tick of the giant it saw, and the server checks the step against the same pose.
- Climbing, hopping, standing on a moving back and being thrown off are a movement mode of the mod's own in EntityStudio's
  movement, so prediction, rewinding and other players' views come with it.
- The valley is lit by its own shader graphs, all fed by one picture of a few dozen pixels written anew each frame: the sun, the
  giant's limbs, which throw their shadows on ground, grass and each other, the wind, whoever wades through the grass, the mirrors'
  light and how far the blossom has come.
- The sky, the mountains and the woods round the valley are a model that is only shown to those inside.
- The camera keeps out of the giant by the same table, and swings round it where there is no room behind the climber.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.colossus`, the files in `assets/es_examples_colossus/`.

| | |
| --- | --- |
| `ColossusExample` | What the example registers, and where it starts |
| `ArenaComponent`, `Fight`, `Door` | The valley and the giant's clock, one fight in it, and going in and out |
| `KitComponent`, `KitInput`, `Keys` | What a player wears in it: health, and what the keys do |
| `body/` | The giant as a solid thing and how one climbs it, as plain Java, tested without a game |
| `climb/` | The same as an EntityStudio movement mode, with its networking, and the camera's arm |
| `giant/` | What the giant does: its list of acts, its pose, its aim, whom it strikes, and its mind |
| `rules/` | The mirrors and the players' health |
| `client/Valley`, `Slate` | The light, the wind, the carvings and the blossom, and the picture the shaders read them from |
| `client/Looks`, `Cue`, `Figure`, `Blade`, `Going` | What is seen and heard at each moment, of the giant and of each climber |
| `client/Sounds`, `ColossusHud`, `Eye` | The music and the air, the interface, and the view |
| `colossus/body.json` | The one table of bones, shapes, mirrors and moments that the game and the Blender scripts both read |
| `dev/` | The code that made the files: the import, the shader graphs, the effects, the prefabs; and a bot that plays the game. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/colossus/` | The Blender scripts that lay the giant stone by stone, dress and animate it and build the valley and its horizon, the scripts that make the pictures, and in `sound/` those that make the sounds and the music |

## Credits

The models, textures, animations, effects, music and sounds are all made by those scripts; the recordings the sounds are put together
from are CC0 or in the public domain, and [`tools/ai_playground/colossus/sound/SOURCES.md`](../tools/ai_playground/colossus/sound/SOURCES.md) names each. The
lettering is *Ma Shan Zheng* by ZhongQi and *Alegreya* by Juan Pablo del Peral and Huerta Tipografica, both under the SIL Open Font License
([text](../src/main/resources_ai_playground/assets/es_examples_colossus/font/latin_license.txt)).
