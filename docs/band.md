[All examples](../README.md)

# Croak & Roll

![](images/band.jpg)

Four monsters give a concert in a shell in the swamp: Jack on the guitar, Snap on the bass, Boom at the drums, and Miss Croak
sings. You keep them together. Light runs down four strings to where you stand, with buds on it, and a bud that you strike in time
opens; one that you miss makes the one who should have played it fumble, and you hear it. Play well and the swamp dances. Play
badly and it throws tomatoes.

## Try it

1. Go to a flat place with about 15 blocks free each way and put the stage down. It is built before you: you stand on its raft.

   ```
   /es spawn es_examples_band:stage
   ```

2. Press the **using key** (right click) on the snail with the gramophone. Choose a poster, and how hard it shall be, and start.

3. The shell opens, night falls, and after a count of four you play.

| Key | |
| --- | --- |
| **D F J K**, or the arrow keys | The four strings. Press when a bud is over its ring, and hold the key as long as a long one lasts |
| **Space** | The Great Croak, when the frog on the right is full: for eight seconds all points count twice |
| **Esc**, twice | Leave the show |

The keys can be changed in the game's controls. Ten notes in a row and each counts twice, twenty and it counts three times,
thirty and it counts four times. The face on the upper right is the crowd's mood; on *Easy* it never has enough of you.

| Song | |
| --- | --- |
| Swamp Shuffle | 110 beats a minute, and the kindest |
| Crypt Disco | 124, with a ball of mirrors |
| Thunder Parade | 160, and the shell is struck by lightning |

Up to four can play in one show: while the shell opens, others ask the snail and join in, each at a level of their own. Whoever
does not play can watch from anywhere.

If the notes seem to come early or late, as they do with wireless headphones, play one song and press **Make up for it** on the
paper at its end, or move the slider in the menu.

Things to try: play the bass line of a song and leave out the rest; let go of a long note; miss everything on *Normal*; keep the
Great Croak for a chorus; stand among the crowd while a friend plays.

## How it is made

- One entity with one component is the whole stage. The server knows which song goes on since when, who plays, their points and the
  crowd's mood. Notes are far finer than ticks, so each client judges its own player, and tells the server a few times a second.
- A song is five sounds of the same length, one for each part of the band, which start in the same instant. The clock of the game is
  what the sound card says is heard now. A missed note makes its part quiet for a moment.
- The band is not animated to the songs. Each monster has clips of four seconds in an animation blueprint that are laid to the beat
  frame by frame at whatever speed the song has; the hands go by inverse kinematics to the string, the drum or the note that is
  played just then, read from the song's file; mouths, lids and pupils are bones driven each frame.
- Each client puts up the band, the crowd, the strings and the night by itself, as prefabs only it has. The stage needs no light of
  the world: one small texture tells its shader graphs what each lamp does, and they light the boards, the band, the water and the
  smoke by it.
- One shader graph draws nearly everything on the stage, with the light of day, of the moon and of the lanterns baked into the corners
  of the models.

## Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.band`, the files in `assets/es_examples_band/`.

| | |
| --- | --- |
| `BandExample` | What the example registers, and where it starts |
| `StageComponent`, `Player`, `BandAct` | The show on the server, what clients are told of it, and what a player asks for |
| `StageRoom`, `CrowdRoom`, `Monster`, `MusicianRig` | Every place on the stage and before it, and the band: their clips, hands and blueprint |
| `rules/` | Judging a key, points, the crowd's mood and what a song is, as plain Java, tested without a game |
| `Songs`, `songs/` | The songs' files: notes, beats, and what each instrument plays when |
| `client/SongPlayer` | The sounds and the clock |
| `client/BandStage` | All that is seen of a show on one client; `Musician`, `Hands`, `Crowd`, `Strings`, `LightShow`, `BandCamera` are its parts |
| `client/StageScreen` | The interface: `MenuCard`, `ShowHud`, `ResultCard` |
| `dev/` | The code that made the files: the import, the shader graphs, the effects, the prefabs. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/band/` | The Blender scripts that model, light and animate the stage, the band and the crowd, the scripts that make the pictures, and in `music/` those that write and play the songs |

## Credits

The models, textures, animations, effects, songs and note charts are all made by those scripts. The instruments and the voice are
recordings from free libraries, nearly all of them CC0, and FluidR3 GM (MIT):
[`tools/ai_playground/band/music/SOURCES.md`](../tools/ai_playground/band/music/SOURCES.md) names each. The lettering is *Bungee* by David Jonathan Ross, and on
the posters *Rye*, *Creepster*, *Monoton* and *Metal Mania*, all under the SIL Open Font License
([text](../src/main/resources_ai_playground/assets/es_examples_band/font/bungee_license.txt)).
