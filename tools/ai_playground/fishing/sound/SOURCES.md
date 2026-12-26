# Where the sounds of The Sea in a Bottle come from

The music and every sound are original and made by the scripts in this folder. Drops, bubbles, the little bells, the pearls, the spring of the
scales, the hum of the light, the glass of the bottle and the folds of the Old One's throat are worked out from nothing; the rest is put
together from recordings that their makers gave to the public domain. Only audio rendered from them is part of the mod; the recordings
themselves are not in this repository. `fetch.py` gets them, pinned to the commits given here, into `tmp/showcase/fishing/sound/downloads/`.
Everything is under CC0 1.0 or in the public domain, so nobody has to be named; we do it here with thanks.

## The music

`music`, `music_storm` and `music_dawn` are one tune in three keepings, written for this game; they stand as notes in `score.py`, and what the
band says in between in `calls.py`. No tune, bass line or arrangement of anybody else is used.

## Libraries

| folder | what it is | source | used for |
| --- | --- | --- | --- |
| `accordion` | FreePats Button Accordion HN: a Hohner played by Jeff Stauffer, made into an instrument by michael02022 | https://github.com/freepats/button-accordion-HN/tree/d70d16456fd99305d1c24c612b205ab38846eb0f | the concertina: `music`, `music_storm`, `music_dawn`, `dawn`, `catch`, `new_kind`, `record`, `broke`, `won` |
| `spanish` | FreePats Spanish Classical Guitar, by roberto at zenvoid.org | https://github.com/freepats/spanish-classical-guitar/tree/6f4eb1b092acc88f5448cea1a0001bd07b971af8 | the guitar: `music`, `music_dawn`, `new_kind`, `broke`, `won`, `hooked` |
| `doublebass` | a double bass of Otto Rubner from 1958, by D. Smolken | https://github.com/sfzinstruments/dsmolken.double-bass/tree/c2985eb647109d2a8f30a70071e3e163339d7396 | the plucked bass: `music`, `music_dawn`, `new_kind`, `won` |
| `vcsl` | Versilian Community Sample Library | https://github.com/sgossner/VCSL/tree/c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e | the folk harp (`music`, `music_dawn`, `dawn`, `new_kind`, `record`, `won`), the wine glasses (`music`, `music_dawn`, `dawn`, `new_kind`, `broke`, `won`), the glockenspiel (`music_dawn`, `new_kind`, `record`, `won`), the frame drum (`music_storm`) |
| `vsco` | Versilian Studios Chamber Orchestra 2, Community Edition | https://github.com/sgossner/VSCO-2-CE/tree/440300901dfe9275fd84e0b7763af1f8443ae62e | strings and horn: `music`, `music_storm`, `music_dawn`, `dawn`, `broke`, `won` |

Licence of each: CC0 1.0, as the file `LICENSE` (`LICENSE.txt` for the accordion) at the top of each repository says.

## Single recordings of Freesound

They were taken out of the data set FSD50K (Fonseca and others, Universitat Pompeu Fabra), from the copy at
https://huggingface.co/datasets/Fhrozen/FSD50k/tree/ccf1acaff12f3f4a4c10052dddafbb6d22152c9b (folders `clips/dev` and `clips/eval`).
The data set as a collection is under CC BY 4.0, and its licence adds that nobody has to comply with it for material in the public
domain. Every clip has its own licence, which stands in the data set's `dev_clips_info_FSD50K.json` and `eval_clips_info_FSD50K.json`;
only clips given there as http://creativecommons.org/publicdomain/zero/1.0/ are used. A clip's page is
`https://freesound.org/s/<number>`. `fetch.py` reads this table.

| number | part | title | by | what is heard | used for |
| --- | --- | --- | --- | --- | --- |
| 9508 | dev | SPLASH.wav | petenice | a rock falls into water | `crash`, `rams`, `splash`, `waves_loop` |
| 50623 | dev | water_splash_10shots.wav | vibe_crc | small stones dropped into a bucket of water | `bite`, `plop` |
| 59992 | dev | Swosh Sword Swing | qubodup | a bamboo stick cuts the air | `cast` |
| 59995 | dev | swosh-08.flac - "stick cutting air" | qubodup | a bamboo stick cuts the air | `cast` |
| 60002 | dev | Swoosh 15 Windy | qubodup | a bamboo stick cuts the air | `cast` |
| 82801 | dev | snapping ruler vibration.aif | payattention | a ruler snapped on a table | `snaps` |
| 99630 | dev | foghorn.wav | tec studios | a foghorn in San Francisco | `aims`, `breach`, `crash`, `dives`, `gives`, `misses`, `rams`, `roars`, `storm_comes` |
| 103998 | dev | Wood_Knocks.aif | RutgerMuller | knocks on wood | `bite`, `bump`, `cast`, `catch`, `hooked`, `stroke` |
| 107121 | dev | CrDr_006.wav | tec studios | a squeaking door | `waves_loop` |
| 112579 | eval | Old Heavy Parchment.wav | Dredile | an old heavy sheet of paper | `page`, `plucked` |
| 148972 | dev | Squelch_4.wav | Adam_N | fruit squashed | `inks` |
| 162252 | dev | High Seas Wind Ambient Noise | qubodup | wind on a boat at sea | `wind_loop` |
| 166963 | dev | Small_Slap_001.wav | jamesabels | a small slap | `catch`, `flops`, `weighed` |
| 166971 | dev | Slap_003.wav | jamesabels | a slap | `catch`, `flops`, `weighed` |
| 166972 | dev | Slap_002.wav | jamesabels | a slap | `catch`, `flops` |
| 166975 | dev | Slap_007.wav | jamesabels | a slap | `catch`, `flops` |
| 166985 | dev | Two_Slaps_001.wav | jamesabels | two slaps | `flops` |
| 173048 | dev | toy_guitar_elastic_08.wav | sergeeo | an elastic band on a toy guitar | `hooked` |
| 173052 | dev | toy_guitar_elastic_12.wav | sergeeo | an elastic band on a toy guitar | `snaps` |
| 183453 | dev | Wood Crack 1 | corkscr3w | wood cracks | `rams` |
| 195877 | dev | 130723_Brela_HarborJump_F_4824.wav | blaukreuz | somebody jumps off a jetty into a harbour | `breach`, `crash`, `splash`, `waves_loop` |
| 212143 | dev | SPLASH (by blaukreuz) | qubodup | the same jump, cleaned (made from 195877 by blaukreuz, CC0 as well) | `breach`, `crash`, `dives`, `rams`, `sinks`, `splash`, `waves_loop` |
| 221515 | dev | service bell ring | AlaskaRobotics | a brass service bell | `bought` |
| 237519 | dev | Thunder | Vurca | one thunder | `thunder` |
| 242013 | dev | Thunder Powerful (mono) | Samulis | a thunderclap from an open window | `thunder` |
| 249911 | dev | footsteps in a water puddle | hintringer | steps through a puddle | `wade` |
| 264154 | dev | creak8.wav | Reitanna | an old chair creaks | `strain_loop`, `stroke` |
| 264156 | dev | creak6.wav | Reitanna | an old chair creaks | `lamp_loop`, `strain_loop`, `stroke` |
| 264163 | dev | distant creak3.wav | Reitanna | an old chair creaks, further away | `lamp_loop`, `sinks`, `strain_loop`, `stroke` |
| 273466 | dev | Big door creak.wav | jemburyturner | a big wooden door creaks | `sinks`, `waves_loop` |
| 275252 | dev | footsteps wooden dock low boomy.wav | lwdickens | steps on a wooden dock | `wade` |
| 316571 | dev | Water_Paddle_med_000.wav | EpicWizard | a paddle in water | `scared` |
| 316572 | dev | Water_Paddle_impact_001.wav | EpicWizard | a paddle hits the water | `scared` |
| 316580 | dev | Water_Paddle_med_018.wav | EpicWizard | a paddle in water | `stroke` |
| 316582 | dev | Water_Paddle_med_016.wav | EpicWizard | a paddle in water | `stroke` |
| 316589 | dev | Water_Paddle_med_004.wav | EpicWizard | a paddle in water | `stroke` |
| 316593 | dev | Water_Paddle_med_010.wav | EpicWizard | a paddle in water | `stroke` |
| 316596 | dev | Water_Paddle_med_013.wav | EpicWizard | a paddle in water | `stroke` |
| 322391 | dev | Bathtub Submerge.wav | Glitchedtones | something is sunk in a bathtub | `sinks` |
| 326954 | dev | Various Slaps.wav | BuddyGuyTrask | slaps on bare skin | `flops` |
| 336487 | dev | Boom_01.wav | Faulkin | a soft hollow thud | `bump`, `crash`, `rams`, `waves_loop` |
| 349267 | dev | Clatter wood_08.wav | Adam_N | wood dropped indoors | `rams` |
| 349268 | dev | Clatter wood_07.wav | Adam_N | wood dropped indoors | `bump`, `rams` |
| 353108 | eval | Analog Stopwatch Winding | Kinoton | a stopwatch is wound up | `lure`, `reel_loop`, `run_loop` |
| 361030 | dev | splat2.ogg | gprosser | a splat | `breach`, `crash`, `dives`, `falls`, `rams`, `splash` |
| 369638 | dev | 01-30 Footsteps, Wood, Barefoot, Running 2.wav | SpliceSound | bare feet on a wooden floor | `catch`, `flops` |
| 371290 | dev | foghorn.mp3 | mlppeace | a foghorn | `aims`, `breach`, `crash`, `dives`, `gives`, `misses`, `rams`, `roars`, `storm_comes` |
| 372020 | dev | 20161230 Kijjaz - Pattaya Beach - Far 02 | kijjaz | waves at Pattaya, from far | `waves_loop` |
| 386427 | dev | Water + glass bottle , sloshing 1 | giddster | water sloshes in a glass bottle | `lap_loop` |
| 386440 | dev | Water splash & drops 2 | giddster | drops into a glass of water | `breach`, `nibble`, `plucked` |
| 389621 | dev | Bathtub_Wave_1.wav | SilentStrikeZ | waves in a bathtub | `misses` |
| 389665 | dev | Thump; close.wav | TylerAM | somebody hits the ground | `rams` |
| 391969 | dev | splashes on pool | ssierra1202 | splashes in a pool | `breach`, `crash`, `falls`, `hooked`, `splash` |
| 392647 | dev | Ambience EXT day beach medium waves splash (estoril portugal).flac | corkob | waves at Estoril | `waves_loop` |
| 392980 | dev | Short Rain Loop | dmk67 | rain under a wooden deck | `rain_loop` |
| 394070 | dev | thunder2.aif | sophoclesarvanitis | thunder | `thunder` |
| 394071 | dev | thunder1.aif | sophoclesarvanitis | thunder | `storm_comes` |
| 394178 | eval | Longbow Release 1.wav | saturdaysoundguy | a longbow is loosed | `snaps` |
| 394185 | eval | Arrow  Loose.wav | saturdaysoundguy | a longbow is loosed | `snaps` |
| 394878 | dev | High Pitched Bamboo Swish | deleted_user_6479820 | a bamboo stick swished | `hooked` |
| 399012 | dev | wrench 01.wav | Anthousai | the ratchet of a socket wrench | `clicks`, `nibble`, `reel_loop`, `run_loop` |
| 400653 | dev | Wood panel small snap crack prise | LampEight | a rotten fence cracks | `bump` |
| 402402 | dev | splatter.wav | MattLeschuck | a splatter | `inks` |
| 402464 | dev | Door Open Close Heavy Wooden Medium Creak Seal Theatre | LampEight | a heavy theatre door opens and closes | `lamp_loop`, `waves_loop` |
| 402465 | dev | Door Open Close Heavy Wooden Hard Loud Creak Seal Theatre | LampEight | a heavy theatre door slams | `sinks` |
| 406664 | dev | Head dunk into bathtub_deeper water splash.wav | tlcolbe | a ball dunked into a bathtub | `bump` |
| 406665 | dev | Head dunk into bathtub_big water splash.wav | tlcolbe | a ball dunked into a bathtub | `catch`, `leaps` |
| 406667 | dev | Head dunk into bathtub_water splashes up at end.wav | tlcolbe | a ball dunked into a bathtub | `leaps` |
| 406668 | dev | Head dunk into bathtub_medium water splash.wav | tlcolbe | a ball dunked into a bathtub | `catch`, `leaps` |
| 410861 | dev | Fernanda_1.wav | fecastro_ | water moves in a small vessel | `lap_loop` |
| 414064 | dev | Distant Thunder isolated.wav | dr19 | far thunder | `storm_comes` |
| 415236 | dev | rain_tin_roof.flac | Cheeseness | rain on a tin roof | `rain_loop` |
| 425072 | dev | sea 03.wav | hmilleo | the sea at Superagui | `waves_loop` |
| 425073 | dev | sea 02.wav | hmilleo | the sea at Superagui | `waves_loop` |
| 425074 | dev | sea 01.wav | hmilleo | the sea at Superagui | `waves_loop` |
| 431627 | dev | Water, Gentle Movement.wav | Daen23 | a hand moves gently in water | `lap_loop` |
| 434143 | dev | Cork pop.wav | mfearnley | corks are pulled | `plucked` |
| 434352 | dev | 2 distant thunder claps.wav | mattoad | two far thunderclaps | `thunder` |

## Recordings of the National Park Service of the United States

Works of the federal government, in the public domain (17 U.S.C. 105). The page of Glacier Bay
(https://www.nps.gov/glba/learn/nature/soundclips.htm) says of them: "The recordings below were made by the National Park Service, using a
hydrophone"; and the terms of the service: "material created by the NPS and presented on this website, unless otherwise indicated, is
generally considered in the public domain". Credit for all of them: National Park Service. `fetch.py` reads this table; the paths are below
https://www.nps.gov/.

| path | what is heard | used for |
| --- | --- | --- |
| `glba/learn/nature/upload/Humpback_whale_moo_etc_25Sep01-0840.mp3` | a humpback whale moos, Glacier Bay | `aims`, `breach`, `crash`, `dives`, `gives`, `misses`, `rams`, `roars`, `storm_comes` |
| `glba/learn/nature/upload/HASE_in_quiet_2020Aug07_1631-2.mp3` | a harbour seal roars under water, Glacier Bay | `aims`, `breach`, `crash`, `dives`, `gives`, `misses`, `rams`, `roars`, `storm_comes` |
| `nps-audiovideo/audiovideo/f7af47fb-4601-4fa3-9274-41be41b93276.mp3` | a net of bubbles, heard under water, Glacier Bay | `aims`, `breach`, `crash`, `dives`, `gives`, `misses`, `rams`, `roars`, `sinks`, `storm_comes` |

They are the whale and the seal in the voice of the Old One.
