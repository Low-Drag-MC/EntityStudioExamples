[All examples](../README.md)

# The cinderfall fight

![](images/cinderfall.jpg)

A dragon in a crater of lava, and two weapons to fight it with: its entrance, two phases, its fire and the stones of its
court to take cover behind, and a finish played as a cutscene, another for each weapon.

## Try it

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

## Where things are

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

## Credits

The sounds and music are made from recordings by many people. Who made each, under which licence, and where it is found
is in [credits.md](../src/main/resources/assets/es_examples_cinderfall/credits.md), which ships with the mod;
`tools/cinderfall/build_sounds.py` makes the files from those recordings.
