# EntityStudio Examples

Examples of building on [EntityStudio](https://github.com/Low-Drag-MC/EntityStudio): a NeoForge mod to read, run and
copy from.

| Example | What it shows |
| --- | --- |
| [The sports car](#the-sports-car) | A body the player gets into and drives: its own movement with two backends, seats, a prefab the player wears, an animation node of the mod's own, sound, lights, effects and a HUD |
| [The cinderfall fight](#the-cinderfall-fight) | A boss and two weapons: abilities and montages predicted over the network, a State Tree, a scene prefab, cutscenes, effects, stamina and bars, music that follows the fight |

Then there is [the AI playground](#the-ai-playground), eight games an AI made by itself, from the idea to the last sound:

| Game | What it shows |
| --- | --- |
| [Living chess](#living-chess) | A whole game of chess, against the computer or a friend, whose pieces are statues that walk to their squares and fight for them: 12 animated figures performed by each client from one line of game state, a camera that films every duel, effects, sound, and an interface over the world |
| [The owl's shop](#the-owls-shop) | A shop in a hollow stump, kept by an owl that thinks for itself: it fetches what it is asked for, haggles face to face, listens and looks about, and flies after thieves; a face driven bone by bone, a camera and an interface at the counter, and an entity that carries players off |
| [Croak & Roll](#croak--roll) | A concert in a swamp that one plays along with, by oneself or with three friends: notes judged by the clock of the sound card, four monsters whose clips are laid to the beat of any song, a crowd of dozens, a light show in the shaders of the stage, and an interface with posters and a results paper |
| [This Side Up](#this-side-up) | A shooter in first person in a crate full of living china, where shooting a sign on a wall makes that wall the floor for everybody: gravity in six directions for players, foes and loose things, three guns, five waves and a boss, china that breaks into real pieces, a room with a light and mirrors of its own, and a delivery slip at the end |
| [The Hill That Walks](#the-hill-that-walks) | An old mountain god of stone, 25 blocks high, in a valley of its own: moss and ledges on a body that walks, shakes and strikes while players climb it, stand on it and are carried by it; a giant whose every move is worked out alike by the server and each client, a ground, grass and sky with a light of their own, and a hill that blossoms at the end |
| [The Nursery Floor War](#the-nursery-floor-war) | A strategy game in small on the floor of a nursery, on Christmas Eve: tin soldiers against mice, against the computer, a friend or side by side; dozens of animated units and burning toy castles, drawn in a handful of calls, a room with a lamp, a moon and shadows of its own, a computer that never cheats, and an interface made like the lid of a toy box |
| [Clutch](#clutch) | A claw machine in an arcade at night, whose claw has a face and feelings of its own: a heap of plush toys in a physics world of its own, held by nothing but friction and three motors, an interface and a camera at the levers, two players in one queue, prizes one carries, hugs, throws and puts on a shelf, and a room lit by its own neon |
| [The Sea in a Bottle](#the-sea-in-a-bottle) | Fishing at night in a bottle as large as a church, alone or with friends in two rowing boats: twelve fish made of lost things, each with a way of its own to fight, on waves the server and every client work out alike; a storm and an old giant at the end, a sky, water and fog that are there only for who is inside, hands that hold oars and rods, and an album painted in water colour |

Each example stands alone and shares nothing with another, so one can be read, or copied out, by itself:

| | |
| --- | --- |
| Code | `src/main/java/com/lowdragmc/esexamples/<example>/`, its tests and the code that made its files included |
| Files | `src/main/resources/assets/es_examples_<example>/`: its prefabs, models, animations, effects, sounds and lang files |
| Ids | `es_examples_<example>:…` for its prefabs, components, sounds and the rest; its text keys start `es_examples_<example>.` |
| Tools | `tools/<example>/` |

The playground's games are kept the same way, one folder further down:

| | |
| --- | --- |
| Code | `src/main/java/com/lowdragmc/esexamples/ai_playground/<example>/` |
| Files | `src/main/resources_ai_playground/assets/es_examples_<example>/` |
| Tools | `tools/ai_playground/<example>/` |

`ESExamples` only starts each example, and `AiPlayground` each of the playground's.

## The sports car

A rear-wheel-drive car with five gears, made the way a mod would make one on EntityStudio: everything car-shaped is in
this mod, and EntityStudio is used only through what any mod can reach.

### Try it

1. Put a car down in front of you, either of the two:

   ```
   /es spawn es_examples_vehicle:sports_car
   /es spawn es_examples_vehicle:sports_car_physics
   ```

2. Wear the driver, the player's half of driving: the key to get in and out, the hands on the wheel and the dashboard.

   ```
   /es mount @s driver es_examples_vehicle:driver
   ```

   The hands need the built-in player on your body, which a new player wears already; otherwise
   `/es mount @s body es:player` first.

3. Walk up to the car and press **G**.

| Key | |
| --- | --- |
| W / S | Throttle / brake, and reverse from a stop |
| A / D | Steer |
| Space | Handbrake: pulled in a turn at speed, the rear slides, smokes and leaves marks |
| Ctrl | Nitro while the throttle is down, for two and a half seconds; it fills up again by itself, the bar on the dashboard shows how far |
| H | Headlights |
| R | Back on its wheels, facing the same way; a car left on its roof or side is put back by itself after a few seconds |
| G | Get in (the driver's seat if it is free, else the next free one) or out; sneaking gets out too |
| F5 | Behind the car, or inside it with your hands on the wheel |

Things to try: drive up half a block (a whole block is a wall); run into a pig fast, and at a crawl; drive at night
with the lights on; burn the nitro down a long straight; scrape along a stone wall and along a wooden one; sit a second
player in the passenger seat.

### The two prefabs

They differ in one setting, the movement's backend. Both are the same car on the same springs and tyres, and both lean
into turns and under braking; what differs is what moves the body:

Its body's shape is three box colliders under a rigid body at the prefab's root, which you can see and change in the
editor; both cars collide with them and are weighed by them.

- `sports_car` works its body out in the movement and sweeps those boxes against the blocks itself, as a mob does. Its
  rigid body goes along with it in the physics world, so physics objects bump off it and players cannot walk into it.
- `sports_car_physics` hands its rigid body to the physics world, pushed by its wheels: it also pushes and is pushed by
  physics objects.

### Where things are

The code is in `com.lowdragmc.esexamples.vehicle`, the files in `assets/es_examples_vehicle/`.

| | |
| --- | --- |
| `VehicleExample` | What the car registers, and where it starts |
| `VehicleMovementComponent` | The car's movement: engine, gearbox, differential, steering, wheels, suspension and tyres, run by the server and predicted by the driver |
| `sim/` | The car itself as plain Java, tested without a game |
| `VehiclePhysicsTarget`, `VehicleBody`, `VehicleSweep` | The physics backend's hold on the car's rigid body, how the car is weighed by it, and the other car's sweep of its boxes |
| `anim/WheelControllerNode` | An animation node of the mod's own: each wheel turned, steered and dropped as the movement has it |
| `riding/` | Seats (who sits where, who drives, where they get out), the doors, and the driver the player wears |
| `*Component` | Input, lights, engine sound, tyre smoke and marks, the nitro's flames, sound and speed blur, sparks along walls, hitting creatures, getting back on its wheels |
| `client/` | The walk up to a door, and the wheel node's look in the editor |
| `dev/` | The code that made the car's files: the import, the blueprints, the effects, the prefabs. Not in the jar |
| `test/` | Its GameTests, and the tests with a server and two clients |
| `tools/vehicle/` | The Blender script that made the model, and the scripts that made the sounds |

### Credits

The car is made from [CarConcept](https://github.com/KhronosGroup/glTF-Sample-Assets/tree/main/Models/CarConcept)
by Eric Chadwick, © 2024 Darmstadt Graphics Group GmbH, licensed under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Changed: rigged, fewer triangles, logos removed, materials
made plain PBR, door, hood and trunk animations added. The engine sound is synthesised by
`tools/vehicle/engine_sound.sh`, the nitro's sounds and the body's against a wall by `tools/vehicle/nitro_sounds.py`.

## The cinderfall fight

A dragon in a crater of lava, and two weapons to fight it with: its entrance, two phases, its fire and the stones of its
court to take cover behind, and a finish played as a cutscene, another for each weapon.

### Try it

1. In a flat world, in creative mode, put the crater down over your head and go to its gate:

   ```
   /es scene place es_examples_cinderfall:cinderfall ~-82 ~40 ~-36
   /tp @s ~ ~54 ~ 0 0
   /spawnpoint
   ```

2. Take the two weapons out of the Combat tab, or:

   ```
   /give @s es_examples_cinderfall:zuijin
   /give @s es_examples_cinderfall:xingqi
   ```

3. `/gamemode survival`, not on Peaceful, and walk in. The dragon's blows take a third of a full health and more, so wear
   armour, and the lake round the floor burns like lava. `/gamerule keepInventory true` keeps the weapons if you die.

The weapons work anywhere, on anything. They need the built-in player on your body, which a new player wears already;
otherwise `/es mount @s body es:player`.

| Key | ZuiJin, the blade | Xingqi, the bow |
| --- | --- | --- |
| Left button | A string of four blows, turned to who is near; another while running, dashing or in the air | A string of three quick arrows |
| Held | Charge: a cleave, and charged in full it splits the ground | Draw: harder the longer, and perfect let go just as it is full |
| Right button | Guard; raised just as a blow lands it is a parry, and the left button strikes back | The view closer, for as long as it is held |
| Left Alt | Dash | Dodge any way, the string still drawn; just as a blow lands, the left button is a counter |
| R | Two crescents: the first holds on to what you look at and cuts on, the second bursts on it | Arrows that follow what you look at |
| V | | A circle where you look: the left button has it rain arrows there, the right button lets it be |

Running, dashing and dodging cost stamina. Run out of it and you have to get your breath back.

### Where things are

The code is in `com.lowdragmc.esexamples.cinderfall`, the files in `assets/es_examples_cinderfall/`.

| | |
| --- | --- |
| `CinderfallExample` | What the example registers, and where it starts |
| `HeldWeapons`, `Fighters`, `Stamina` | The prefab a weapon in the hand puts on, and what both weapons share: stamina and the bars |
| `WeaponAim`, `AimedOrder`, `Projectiles` | Aiming of both weapons, how what a client aimed at gets to the server, and what flies |
| `BladeMoves`, `BladeAim`, `BladeEclipse`, `GroundRiftComponent` | The blade's moves, each an ability with a montage; how a blow turns to who is near; its skill; the split ground |
| `BowMoves`, `BowSkills`, `Star*Component` | The bow's; an arrow drawn on the shooter's screen at once and struck with on the server; its skills |
| `DragonMoves`, `DragonLeaps`, `DragonSignatures`, `DragonBrain` | What the dragon does, on the ground, in the air and in its second phase, and the parts of the State Tree that chooses |
| `LairComponent`, `CourtComponent`, `RetinueComponent` | Its ground: waking, going home, the stones that come up, the dead it calls |
| `DragonEntrance`, `DragonFinish` | When its cutscenes are played and where everybody stands in them |
| `BattleMusicComponent`, `CinderfallSounds` | Music that follows the fight, and every sound by its id |
| `client/` | The bars, the crosshair, the skills' slots, the camera's part in a blow |
| `dev/` | The code that made the files: the imports, montages, effects, prefabs and sequences. Not in the jar |
| `test/` | Its GameTests, scenarios played by a real client, and those with a server and two clients |
| `tools/cinderfall/` | The scripts that made the dragon's and the weapons' takes, the icons and the sounds |

### Credits

The sounds and music are made from recordings by many people. Who made each, under which licence, and where it is found
is in [credits.md](src/main/resources/assets/es_examples_cinderfall/credits.md), which ships with the mod;
`tools/cinderfall/build_sounds.py` makes the files from those recordings.

# The AI playground

An AI was given this repository and a free hand, and these eight games are what it made of it: ideas, code, models, pictures,
animations, effects, music, sounds and tests. They share nothing with the examples above, nor with one another.

## Living chess

A stone court under a night sky, and on it a game of chess with every rule. The pieces are statues of two courts: they
march to their squares, leap, glide and stamp, and a capture is a fight, one kind for each piece. The game is played from
above, or on foot between the pieces.

### Try it

1. Go to a flat place, at night for the best of it, with about 30 blocks free each way, and put the board down:

   ```
   /es spawn es_examples_chess:board
   ```

2. Look at the board and press the **using key** (right click). Choose whom to play, your side and how strong the
   computer is, and press **Begin**.

3. Click a piece: the squares it can go to are lit, the ones where it would take something in red. Click one of them.

| From above | |
| --- | --- |
| Left button | Pick a piece, then its square; what the piece is and does is told below |
| Right button, dragged | Look round the board |
| Wheel | Nearer and farther |
| Take back | Your last move, and the computer's answer; playing both sides, one move at a time. Against a friend nothing is taken back |
| Offer draw, claim draw | A friend may accept; the computer does when it is losing. After three repetitions or fifty quiet moves it can be claimed |
| Duels: close / far | Whether the camera goes to each fight, or stays where it is |
| Walk, Esc | Down onto the board |

| On foot | |
| --- | --- |
| Using key | Pick the piece under the crosshair, then its square, from anywhere on the board |
| Sneak + using key | Back to the view from above |

Things to try: let every kind of piece take one; bring a pawn to the last row; castle; take en passant; choose *Watch* and
let two computers play while you walk among them; choose *A friend* and let a second player press the using key on the
board.

### How it is made

- The server knows a chess position and nothing else. The table component keeps the game, checks each move, lets the
  computer think on a thread of its own, saves the game with the prefab, and sends it to clients as one line of text.
- Each client puts the statues up by itself, as prefabs only it has, and *performs* what was played: a `Performance` is a
  timeline of walking, montages, effects, sounds and camera shots written for the move. A client that comes late sees the
  position as it stands.
- The six pieces have one prefab each, dressed for its court by material parameters: the glow in the seams, how far a
  statue is built up as it rises, and how it burns away when it is beaten are one shader graph.
- A broken statue is real: the model is cut into pieces beforehand, and they are thrown as rigid bodies.

### Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.chess`, the files in `assets/es_examples_chess/`.

| | |
| --- | --- |
| `ChessExample` | What the example registers, and where it starts |
| `ChessTableComponent` | The game on the server: seats, moves, the computer, draws, taking back; and what clients are told |
| `ChessAct` | What a player asks of the server |
| `rules/` | Chess as plain Java, tested without a game: moves, notation, draws, and the computer that plays |
| `client/Stage`, `Performance`, `Timeline` | The statues on the board, and how each move is performed |
| `client/TableCamera` | The view from above, and the shots of the duels, which look for an angle no other piece stands in |
| `client/TableScreen` | The interface, in LDLib2's UI |
| `client/ChessClient`, `Hand` | Playing on foot, and picking pieces |
| `dev/` | The code that made the files: the import, the shader graph, the effects, the prefabs; and the films. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/chess/` | The Blender scripts that model, rig, animate and break the pieces and build the court, and the script that makes the sounds |

The models, textures, animations, effects and sounds are all made by those scripts, from nothing.

## The owl's shop

Hoot & Co. sells twelve things out of a hollow stump, and its keeper is an owl. You are sent there with a list, a purse that
is too small for it, and as much time as a candle takes to burn down. What the purse does not pay for you have to talk down,
or take while the owl looks elsewhere; it hears well, and it flies faster than you run.

### Try it

1. Go to a flat place with about 12 blocks free each way and put the shop down. It is built round you: you stand on its
   carpet, before the counter.

   ```
   /es spawn es_examples_shop:shop
   ```

2. Press the **using key** (right click) on the owl, or on the bell on its counter. Choose an errand:
   *Breakfast* is the kind one, *The Festival* is not.

3. Ask for something, at the counter or by the using key on the shelf. The owl fetches it, lays it on the counter and names
   its price.

| At the counter | |
| --- | --- |
| The slider | Think of a sum. Watch the owl's eyes meanwhile: they go wide at a sum it would take |
| Offer, Pay | Say the sum, or pay what is asked. Each offer wears its patience, and too low a one offends it |
| Praise | Its feathers, its shop or its wisdom: it is proud of one of them that day, and what it does when nobody asks for anything shows which |
| Look it over | Take the good in your hands: drag to turn it, and click on what is wrong with it. Not everything has something |
| Walk away | With a fair offer on the table it calls you back, once |

| In the shop | |
| --- | --- |
| Using key on a shelf | Ask for what stands there |
| Sneak, and hold the using key on it | Steal it. The eye on your screen says how much of it the owl has seen |
| Using key on its empty place | Put it back |

Out of the shop and away with it, it is yours. If the owl sees you with it, it comes after you and dives: leap aside three times
and it gives up. If you do not, you end in the trough before the door, ten coins poorer, and the third time you are thrown out.
An errand earns up to three stars: for the whole list, for never having been caught, and for money left in the purse.

Things to try: offer one coin; ring the bell on and on; creep in without touching the door's chime; stay away for a while and come
back quietly, for it naps when nobody is there; ask for something from the top shelf and use the time; let a second player keep it
busy while you help yourself.

### How it is made

- One entity with one component is the whole shop. The server knows the rules, where each good is and what the owl does, thinks
  and says; each client puts the owl and the goods up by itself, as prefabs only it has, and moves them smoothly from what it is
  told.
- The owl's mind is plain Java: a script of steps for what its body is at, and beside it senses that go on all the time. It
  looks at what it is busy with, so what it cannot see is what a player would think it cannot see.
- Its body is animated by clips and montages in an animation blueprint, and its face by the same blueprint bone by bone: lids,
  pupils, brows, tufts and beak follow its mood each frame. That it blows itself up in anger and goes thin in fright are morphs.
- It carries a player off by seating them on the shop, which is `Rideable`, at the place of its talons.
- The counter is a camera of its own with an interface over it: the goods are turned over in the world, not in the interface.
- The light in the shop is baked into the corners of the model, daylight and lamplight apart, and the shader graph weighs them by
  the time of day.

### Where things are

The code is in `com.lowdragmc.esexamples.ai_playground.shop`, the files in `assets/es_examples_shop/`.

| | |
| --- | --- |
| `ShopExample` | What the example registers, and where it starts |
| `ShopComponent` | The shop on the server and what clients are told of it: customers, goods, the candle, who is near and who is carried |
| `KeeperMind`, `Keeper`, `Script` | What the owl decides, its body, and what it does one thing after the other |
| `ShopRoom` | Every place in the shop |
| `ShopAct` | What a player asks of the server |
| `rules/` | Haggling, errands, suspicion and what an owl sees and hears, as plain Java, tested without a game |
| `client/ShopStage`, `Owl`, `Ware` | What is seen of it: the owl with its face, and the goods |
| `client/CounterScreen`, `ShopCamera` | The counter: interface and camera |
| `client/ShopHud`, `Bubble`, `ShopClient` | The list and the eye on the screen, what the owl says, and the keys |
| `dev/` | The code that made the files: the import, the shader graph, the effects, the prefabs. Not in the jar |
| `test/` | Its GameTests, and the test with a server and two clients |
| `tools/ai_playground/shop/` | The Blender scripts that model and light the shop and make the goods and the owl with its clips, and the scripts that make the pictures and sounds |

The models, textures, animations, effects, music and sounds are all made by those scripts, from nothing.

## Croak & Roll

Four monsters give a concert in a shell in the swamp: Jack on the guitar, Snap on the bass, Boom at the drums, and Miss Croak
sings. You keep them together. Light runs down four strings to where you stand, with buds on it, and a bud that you strike in time
opens; one that you miss makes the one who should have played it fumble, and you hear it. Play well and the swamp dances. Play
badly and it throws tomatoes.

### Try it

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

### How it is made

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

### Where things are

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

### Credits

The models, textures, animations, effects, songs and note charts are all made by those scripts. The instruments and the voice are
recordings from free libraries, nearly all of them CC0, and FluidR3 GM (MIT):
[`tools/ai_playground/band/music/SOURCES.md`](tools/ai_playground/band/music/SOURCES.md) names each. The lettering is *Bungee* by David Jonathan Ross, and on
the posters *Rye*, *Creepster*, *Monoton* and *Metal Mania*, all under the SIL Open Font License
([text](src/main/resources_ai_playground/assets/es_examples_band/font/bungee_license.txt)).

## This Side Up

You are packed into a crate the size of a house with a shipment of living china, and it does not mean to arrive whole. Six sides,
six colours, and on each the sign *This side down*: shoot one, and that is where down is. Everything in the crate falls there, the
vases with their cleavers, the teapots, the barrels of fireworks, and you, who land on your feet. China does not.

### Try it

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

### How it is made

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

### Where things are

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

### Credits

The models, textures, animations, effects, music and sounds are all made by those scripts; the recordings some of the sounds are
put together from are CC0, and [`tools/ai_playground/gravity/sound/SOURCES.md`](tools/ai_playground/gravity/sound/SOURCES.md) names each. The lettering is
*Saira Stencil One* by Hector Gatti and Omnibus-Type, and *ZCOOL QingKe HuangYou* by the ZCOOL team, both under the SIL Open Font
License ([text](src/main/resources_ai_playground/assets/es_examples_gravity/font/stencil_license.txt)).

## The Hill That Walks

There is a valley with one gate, and a hill in it that breathes. Long ago somebody nailed three bronze mirrors to it to keep it
from going where it liked, and it has not slept well since. Climb it, break the mirrors, and it may rest. It does not know that you
mean well.

### Try it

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

### How it is made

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

### Where things are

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

### Credits

The models, textures, animations, effects, music and sounds are all made by those scripts; the recordings the sounds are put together
from are CC0 or in the public domain, and [`tools/ai_playground/colossus/sound/SOURCES.md`](tools/ai_playground/colossus/sound/SOURCES.md) names each. The
lettering is *Ma Shan Zheng* by ZhongQi and *Alegreya* by Juan Pablo del Peral and Huerta Tipografica, both under the SIL Open Font License
([text](src/main/resources_ai_playground/assets/es_examples_colossus/font/latin_license.txt)).

## The Nursery Floor War

It is Christmas Eve, the lamp is still on, and nobody is looking. The tin soldiers have a castle of bricks, the mice a fort of
cheese, and there is one floor for both. Gather buttons and matchsticks, build beds and toy boxes, and send your troops across the
rug until the others have no keep left. A battle takes about ten minutes.

### Try it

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

### How it is made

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

### Where things are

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

### Credits

The models, textures, animations, effects, music and sounds are all made by those scripts. The tunes are Tchaikovsky's; the recordings
the sounds are put together from are CC0 or in the public domain, and
[`tools/ai_playground/tabletop/sound/SOURCES.md`](tools/ai_playground/tabletop/sound/SOURCES.md) names each. The lettering is *Grandstander* by Etcetera Type Co
and *ZCOOL KuaiLe* by the ZCOOL KuaiLe project, both under the SIL Open Font License
([text](src/main/resources_ai_playground/assets/es_examples_tabletop/font/latin_license.txt)).

## Clutch

It is late, it rains, and one arcade still has its lights on. In the machine under the pink sign hangs Clutch, a claw with two
large eyes who wants nothing more than to hold somebody, and is not very good at it. Below lie the heroes of the other examples,
sewn of plush. Put one of each kind on the shelf before the coins run out. A round takes about eight minutes.

### Try it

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

### How it is made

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

### Where things are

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

### Credits

The models, textures, effects, music and sounds are all made by those scripts. The recordings the sounds are put together from are
CC0, and [`tools/ai_playground/claw/sound/SOURCES.md`](tools/ai_playground/claw/sound/SOURCES.md) names each. The lettering is *Righteous* by Astigmatic,
*Bungee* by David Jonathan Ross, *ZCOOL QingKe HuangYou* by the ZCOOL project and *Fusion Pixel* by TakWolf, all under the SIL Open
Font License (texts in [`font/`](src/main/resources_ai_playground/assets/es_examples_claw/font)).

## The Sea in a Bottle

Someone has put a sea into a bottle: a bottle as large as a church, with a night, a pier and two rowing boats in it. Everything that was
ever lost at sea lives in there, as fish: a teacup with legs, an umbrella that swims, a key with a bite. The keeper wants them for his
album. When enough of them are in it, the largest one wakes, and it wears a lighthouse. A voyage takes about a quarter of an hour, less in
company.

### Try it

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

### How it is made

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

### Where things are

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

### Credits

The models, textures, effects, music and sounds are all made by those scripts. The recordings the sounds are put together from are
CC0, and [`tools/ai_playground/fishing/sound/SOURCES.md`](tools/ai_playground/fishing/sound/SOURCES.md) names each. The lettering is *IM Fell English* by Igino Marini,
*Caveat* by the Caveat project and, for Chinese, a part of *LXGW WenKai* by LXGW, all under the SIL Open Font License (texts in
[`font/`](src/main/resources_ai_playground/assets/es_examples_fishing/font)).

# Building and shipping

## Requirements

| | |
| --- | --- |
| Minecraft | 1.21.1 |
| NeoForge | 21.1.219 or newer |
| JDK | 21 |

## Running

```
./gradlew runClient
```

EntityStudio and what it needs (LDLib2, Photon, KilaGraph, MineBox3D) are downloaded from Maven; nothing has to be
installed by hand.

The tests:

| | |
| --- | --- |
| `./gradlew test` | The car's model, the rules of chess, haggling and stealing, judging a song, the crate's waves, points and measures, the giant's moves and clips, the whole war on the nursery floor, whole rounds at the claw machine, and whole voyages in the bottle, as plain Java |
| `./gradlew runGameTestServer` | The car, its seats and the driver, the chess table, the owl's shop, the band's stage, the crate that turns over, the giant, the nursery floor, the claw machine and the bottle, in a server |
| `./gradlew runClient -PldTest=es_examples_vehicle_assets -PldTestHeadless` | Makes the car's files again, then drives the car in a client; the report and screenshots go to `build/ldlib2-uitest/` |
| `./gradlew runClient -PldTest=es_examples_chess_assets -PldTestHeadless` | Makes the chess set's files again from the models; effects are found by the game at its next start |
| `./gradlew runClient -PldTest=es_examples_chess_play -PldTestHeadless` | Plays chess in a client with the mouse: the menu, moves, a promotion, a mate, and a move on foot |
| `./gradlew runClient -PldRecord=es_examples_chess_duels -PldTestHeadless` | Films every kind of duel, to `build/ldlib2-recordings/`; needs `ffmpeg` |
| `./gradlew runClient -PldTest=es_examples_shop_assets -PldTestHeadless` | Makes the shop's files again from the models |
| `./gradlew runClient -PldTest=es_examples_shop_play,es_examples_shop_hunt,es_examples_shop_gone -PldTestHeadless` | Buys a breakfast with the mouse, from the door to the receipt; steals the jam, is caught, and gets away with it later; and is called away, or the shop is, at the counter and in the talons |
| `./gradlew runClient -PldTest=es_examples_gravity_assets -PldTestHeadless` | Makes the files of This Side Up again from the models; effects are found by the game at its next start |
| `./gradlew runClient -PldTest=es_examples_gravity_game,es_examples_gravity_turns,es_examples_gravity_gone -PldTestHeadless` | A bot plays all five waves by keys and mouse, loses once and begins again; the room is turned onto each side and walked on; and one is called away out of it, with the same thing in hand as before, and the music comes back after it was off |
| `./gradlew runClient -PldRecord=es_examples_gravity_fight -PldTestHeadless` | Films that bot from the third wave to the delivery slip; needs `ffmpeg` |
| `./gradlew runClient -PldTest=es_examples_band_assets -PldTestHeadless` | Makes the band's and the stage's files again from the models |
| `./gradlew runClient -PldTest=es_examples_band_play,es_examples_band_booed,es_examples_band_gone -PldTestHeadless` | Plays a song by the keys up to its results; one so badly that tomatoes fly; and leaves, mutes and moves the stage in the middle of others |
| `./gradlew runClient -PldTest=es_examples_colossus_assets -PldTestHeadless` | Makes the files of the giant and its valley again; effects are found by the game at its next start |
| `./gradlew runClient -PldTest=es_examples_colossus_play,es_examples_colossus_blows,es_examples_colossus_ride,es_examples_colossus_gone,es_examples_colossus_neighbours -PldTestHeadless` | Climbs to all three seals by the keys and wins; lets each blow land once; measures how firmly one stands on a giant that walks, on a slow line too; leaves the valley on foot, called away, and as it goes itself; and hears all of its music with the other examples about it |
| `./gradlew runClient -PldRecord=es_examples_colossus_fight -PldTestHeadless` | Films that climb, a part for each seal; needs `ffmpeg` |
| `./gradlew runClient -PldTest=es_examples_tabletop_assets -PldTestHeadless` | Makes the nursery's files again from the models; effects are found by the game at its next start |
| `./gradlew runClient -PldTest=es_examples_tabletop_play,es_examples_tabletop_again -PldTestHeadless` | Gathers, builds, trains, fights and wins with the mouse and the keys; and begins the next battle out of the last |
| `./gradlew runClient -PldRecord=es_examples_tabletop_war -PldTestHeadless` | Films a battle between two computers; needs `ffmpeg` |
| `./gradlew runClient -PldTest=es_examples_claw_assets -PldTestHeadless` | Makes the arcade's files again from the models; effects are found by the game at its next start |
| `./gradlew runClient -PldTest=es_examples_claw_play,es_examples_claw_slow -PldTestHeadless` | A bot plays a whole round by the keys, fills the shelf and hugs a frog; and three tries on a fast, a slow and an uneven line, to measure that nothing jumps |
| `./gradlew runClient -PldRecord=es_examples_claw_night -PldTestHeadless` | Films a toy won and carried to the shelf, a hug, and the Big One; needs `ffmpeg` |
| `./gradlew runClient -PldTest=es_examples_fishing_assets -PldTestHeadless` | Makes the bottle's files again from the models; effects are found by the game at its next start |
| `./gradlew runClient -PldTest=es_examples_fishing_play,es_examples_fishing_ride -PldTestHeadless` | A bot plays a whole voyage by the keys, from the pier to the morning; and measures how firmly one sits in a boat in a storm, on a slow line too |
| `./gradlew runClient -PldRecord=es_examples_fishing_voyage -PldTestHeadless` | Films that voyage; needs `ffmpeg` |
| `./gradlew runMpTest -PldMpTest=group:es_examples -PldTestHeadless` | A dedicated server and two clients: the car with each backend, one driving, the other watching, then riding along; a game of chess between the two; one buying from the owl while the other steals; a show; the two in the crate as it turns; on one giant; at one war; in one queue for a claw; and in one boat |

## Depending on EntityStudio in your own mod

`build.gradle`:

```gradle
repositories {
    maven { url = "https://maven.firstdark.dev/snapshots" }   // EntityStudio, LDLib2, KilaGraph, Photon, MineBox3D
    mavenCentral()                                              // jglTF, Jackson
}

dependencies {
    implementation "com.lowdragmc.entitystudio:entitystudio-1.21.1:${es_version}"
}
```

`neoforge.mods.toml`:

```toml
[[dependencies.${mod_id}]]
modId = "es"
type = "required"
versionRange = "[21.0.0.4.alpha,)"
ordering = "AFTER"
side = "BOTH"
```

Players of your mod install EntityStudio, LDLib2 and Photon.

## Shipping files made in the editor

Prefabs, scenes, montages, imported models and every other file the editor makes go in your mod's
`src/main/resources/assets/<modid>/`, next to its textures and lang files, and ship in the jar. Nothing has to be
declared: whatever a jar holds under `assets/` is read by the same names as the files in the game directory.

One line in `build.gradle` points the dev run at the source folder, so the editor reads and saves there and what you
make is what you commit:

```gradle
neoForge {
    runs {
        configureEach {
            systemProperty "ldlib2.assets.${mod_id}", file("src/main/resources/assets/${mod_id}").absolutePath
        }
    }
}
```

This repository mounts every folder under `assets/` that way, one per example, and those of the AI playground's
`src/main/resources_ai_playground/assets/` as well.

In the dev run the folder shows in the editor's asset browser under your mod id, and saving a prefab or a scene offers
it beside the game's own folder. A model imported into it keeps its copy and its import in
`assets/<modid>/es/`, so it ships too.

When the mod is installed, its files are read straight from the jar, on the client and on a dedicated server alike.
A file is looked for top down, and the first one found is used:

1. the game directory's `ldlib2/assets/<modid>/`;
2. resource packs;
3. the mods' jars.

So a resource pack, or a file of the same path in the game directory, replaces one your mod ships, as a resource pack
replaces a texture. In the editor your mod's files show under `assets/<modid>/` with a lock: they can be opened,
referenced and copied, and "Override With an Editable Copy" saves one into the game directory in its place.

Any file name the editor takes works in the jar too, so an imported model keeps the names its meshes, materials and
animations have in the model. Two things differ from the game directory:

- names in a jar are case-sensitive, and on Windows the dev run's folder is not: refer to a file by its name as it is;
- a resource pack can only replace a file whose name is a valid resource path (lower case, no spaces); a file in the
  game directory replaces any.

Prefab and scene names are ids (`<modid>:<path>`), so they are always lower case.
