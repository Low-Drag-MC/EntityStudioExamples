# Where the sounds of The Nursery Floor War come from

The sounds and the way the music is set are original and made by the scripts in this folder. Most of it is put together from recordings
that their makers gave to the public domain: cut, played faster or slower, filtered, laid over each other. Computed are the tin (a few
short tones close together), the springs, the bells of clockwork, the teeth of the music box and the plates of the celesta, puffs of air
and the rooms. The tunes are Tchaikovsky's, who died in 1893. Only audio rendered from the recordings is part of the mod; the recordings
themselves are not in this repository. `fetch.py` gets them, pinned to the commits given here, into
`tmp/showcase/tabletop/sound/downloads/`. Everything is under CC0 1.0 or in the public domain, so nobody has to be named; we do it here
with thanks.

| script | what it makes |
| --- | --- |
| `fight.py` | hits, muskets, slings, cannons, who falls |
| `work.py` | gathering, building, training, a camp taken, fire |
| `replies.py` | what each kind of unit answers (`voices.py` is how mice and the robot speak) |
| `calls.py` | what is heard by who commands, from the touch of a token to the end of a match |
| `place.py` | marching feet, the room at night, the cat, the toy train |
| `things.py` | the things in the nursery all of it is made of: tin, wood, springs, a comb, a small drum |
| `score.py`, `players.py`, `music.py` | the notes, who plays them, the mix |
| `sound.py` | the tool box |
| `events.py`, `build.py`, `check.py`, `mix.py` | the list of events, making the files, measuring them, two mixes to listen to |

## The notes

| what | who | source | licence |
| --- | --- | --- | --- |
| March of The Nutcracker, op. 71 (1892), as a piano score in MusicXML: the notes of `music_peace_loop`, `music_war_loop`, `begin`, `hero_toys`, `hero_mice`, `won`, `lost` | P. I. Tchaikovsky; typeset by the MuseScore user Hinci | https://musescore.com/user/29637645/scores/6135431, fetched from https://vivace-music.org/library/march-the-nutcracker-tchaikovsky-piano/musicxml/march-the-nutcracker-tchaikovsky.mxl | CC0 1.0, as Vivace's page of it states ("Score by Hinci, CC0 1.0, shared via PDMX", a collection of free scores from MuseScore) |
| the same march for four hands, held against it bar by bar (two bars were set right by it) | G. Schirmer, New York 1918, plate 27696 | https://archive.org/details/suiteforfullorch00tcha, pages 21 to 28 of the scan | public domain by age |
| Old French Song, Album for the Young, op. 39 no. 16 (1878): the notes of `music_menu_loop` | P. I. Tchaikovsky; typeset by David McNamara for the Mutopia Project after Schirmer's print of 1904 | https://github.com/MutopiaProject/MutopiaProject/blob/6cf8b654c687601ac4d1142184ace165f72d8cb8/ftp/TchaikovskyPI/O39/16OldFrenchSong/16OldFrenchSong.ly | CC0 1.0, stated in the file (`CC0-1.0`) |

The parts for the band and the slower setting for the music box were written for this example (`score.py`). No recording of either piece
was used. `fetch.py scores` gets the sheets; the sounds are made without them.

## Libraries

| folder | what it is | source | used for |
| --- | --- | --- | --- |
| `vcsl` | Versilian Community Sample Library, by Versilian Studios and contributors | https://github.com/sgossner/VCSL/tree/c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e, the folders `Glockenspiel` and `Xylophone/Hard Mallets` of `Idiophones/Struck Idiophones` and `Aerophones/Edge-blown Aerophones/Train Whistle, Toy` | xylophone and glockenspiel of `music_war_loop`; glockenspiel in `hero_toys` and `won`; `train_whistle` |
| `vsco` | VSCO 2 Community Edition, by Versilian Studios | https://github.com/sgossner/VSCO-2-CE/tree/440300901dfe9275fd84e0b7763af1f8443ae62e, the folders `Brass/Trumpet/stac`, `Brass/Trumpet/straightM-sus`, `Brass/F Horn/stac`, `Brass/F Horn/sus`, `Brass/Tenor Trombone/stac`, `Strings/Violin Section/Spic`, `Strings/Viola Section/pizz`, `spic` and `susvib`, `Strings/Cello Section/pizzT`, `Strings/Solo Contrabass/Pizz`, `Woodwinds/Piccolo/Stac`, `Woodwinds/Bassoon/stac` and `vib`, `Woodwinds/Clarinet/stac`, `Woodwinds/Flute/stac` and `susNV`, `Woodwinds/Oboe/Stacc`, and of `VSCO 1 Percussion` the marching snare, the bass drum, a triangle and the clash cymbals | the band of `music_war_loop`, the plucked strings, flute and bassoon of `music_peace_loop`; `begin`, `alarm`, `hero_toys`, `hero_mice`, `won`; the snare in the answers of the tin soldier |

Licence file of each: `LICENSE` at the top of the repository, the text of CC0 1.0 (`vsco` carries it without the first paragraph of
notices). Each was read in the copy that came with the download.

## Single recordings of Freesound

They were taken out of the data set FSD50K (Fonseca and others, Universitat Pompeu Fabra), from the copy at
https://huggingface.co/datasets/Fhrozen/FSD50k/tree/ccf1acaff12f3f4a4c10052dddafbb6d22152c9b (folders `clips/dev` and `clips/eval`).
The data set as a collection is under CC BY 4.0, and its licence adds that nobody has to comply with it for material in the public
domain. Every clip has its own licence, which stands in the data set's `dev_clips_info_FSD50K.json` and `eval_clips_info_FSD50K.json`;
only clips given there as http://creativecommons.org/publicdomain/zero/1.0/ are used. A clip's page is
`https://freesound.org/s/<number>`. `fetch.py` reads this table.

| number | part | title | by | what is heard | used for |
| --- | --- | --- | --- | --- | --- |
| 14060 | dev | 7.wav | adcbicycle | a small metal thing hit and bouncing | `hammer` |
| 23499 | dev | Throat 3.wav | Schulze | somebody who squeaks with his throat | `hit_mouse`, `fall_mouse`, `hero_mice`, answers of gatherer, slinger, ram, mouse king |
| 82801 | dev | snapping ruler vibration.aif | payattention | a ruler snapped at the edge of a table | `tower` |
| 86756 | eval | purring cat.wav | skyn production | a cat that purrs in its sleep | `cat_purr_loop` |
| 103999 | dev | Wood_Knocks_2.aif | RutgerMuller | knocking on wood | `laid`, `built`, `crumble`, `hero_toys`, `order`, `night_loop`, answers of musketeer, nutcracker |
| 104000 | dev | Wood_Knocks_3.aif | RutgerMuller | knocking on wood | `hit_building`, `crumble`, `night_loop`, answers of musketeer |
| 104001 | dev | Wood_Knocks_4.aif | RutgerMuller | knocking on wood | `refused` |
| 104002 | dev | Wood_Knocks_Muffled_1.aif | RutgerMuller | muffled knocking on wood | `burst` |
| 126481 | dev | pbr_can 12 woodblock.wav | Ayavaron | a beer can, struck | `hit_toy`, `cannon`, `fall_toy` |
| 137081 | dev | Wood Pat 02 | chaosportal | a hand pats a desk | `hit_mouse`, `fall_mouse`, `gather`, `march_mice_loop` |
| 137084 | dev | Wood Pat 07 | chaosportal | a hand pats a desk | `burst` |
| 137085 | dev | Wood Pat 06 | chaosportal | a hand pats a desk | `cannon` |
| 143125 | dev | ratSqueak.wav | Zabuhailo | a tame rat squeaks | `hit_mouse`, `fall_mouse`, `hero_mice`, answers of slinger, mouse king |
| 157150 | eval | Deckel_Med_1.wav | muaB | a pot lid struck with a wooden spoon | answers of cannon |
| 173047 | dev | toy_guitar_elastic_09.wav | sergeeo | the rubber band of an old toy guitar | `tower` |
| 173048 | dev | toy_guitar_elastic_08.wav | sergeeo | the rubber band of an old toy guitar | `tower` |
| 173054 | dev | toy_guitar_elastic_11.wav | sergeeo | the rubber band of an old toy guitar | `sling`, `tower` |
| 181610 | eval | Pills Handling Open Shake.wav | CapsLok | a box of pills shaken | `burst`, `gather`, `bring` |
| 184742 | dev | CoinDrop4.wav | NickMorris | a coin dropped into a tin | `fall_toy` |
| 190632 | dev | Squeaky Toy Wheels 1.wav | Shredster7 | the squeaky wheel of a toy car | answers of ram |
| 198965 | dev | mantelclock.wav | photog123 | a mantel clock of the 1940s | `night_loop` |
| 200336 | dev | Cat trilling | jsbarrett | a cat trills | `cat_stirs` |
| 215472 | dev | CardboardBoxes_04.wav | JoeNovice | a cardboard box falls | `crumble` |
| 215473 | dev | CardboardBoxes_03.wav | JoeNovice | a cardboard box falls | `hit_building` |
| 262312 | dev | Cat Meow1.wav | steffcaffrey | a tom cat says hello | answers of swordmouse |
| 262313 | dev | Cat Meow2.wav | steffcaffrey | a tom cat says hello | answers of swordmouse |
| 262314 | dev | Cat Meow3.wav | steffcaffrey | a tom cat says hello | answers of swordmouse, ram |
| 336606 | dev | music box - wind up 03.wav | Anthousai | a music box is wound up | `trained`, `camp`, `lost`, `train_loop`, `music_peace_loop`, `music_war_loop`, answers of robot |
| 336607 | dev | music box - wind up 02.wav | Anthousai | a music box is wound up | `trained`, `camp`, `lost`, `train_loop`, answers of robot |
| 348608 | eval | Coffee Can A - Bottom with Rubber 2.wav | crashoverride61088 | a coffee can struck with a small rubber mallet | `hit_toy`, `cannon`, `fall_toy` |
| 348609 | eval | Coffee Can A - Bottom with Rubber 1.wav | crashoverride61088 | a coffee can struck with a small rubber mallet | `hit_toy`, `cannon`, `fall_toy` |
| 349266 | dev | Clatter wood_01.wav | Adam_N | wood dropped indoors | `crumble` |
| 349272 | dev | Clatter wood_09.wav | Adam_N | wood dropped indoors | `crumble` |
| 349894 | eval | skin pat 3.wav | martian | a hand pats skin | `hit_mouse`, `fall_mouse`, `march_mice_loop` |
| 349895 | eval | skin pat 2.wav | martian | a hand pats skin | `hit_mouse`, `fall_mouse`, `march_mice_loop` |
| 349896 | eval | skin pat 1.wav | martian | a hand pats skin | `hit_mouse`, `sling`, `fall_mouse`, `march_mice_loop` |
| 378633 | dev | fire_match.wav | 13FPanska_Kolar_Jan | a match burns | `burns` |
| 378639 | dev | fire_short.wav | 13FPanska_Kolar_Jan | a fireplace | `burns` |
| 379010 | dev | Shelling_walnut.wav | 13FPanska_Cerny_Jan | a walnut is cracked | answers of nutcracker |
| 386173 | dev | Chain pulley 750kg - Pulled down 1 short | ldezem | a chain pulley runs down a little | `camp` |
| 389170 | eval | Fabric Flap.wav | akennedybrewer | cotton cloth swings through the air | `fall_mouse`, `camp` |
| 398502 | dev | lego - shakes 06.wav | Anthousai | bricks of Lego in a bowl | `burst`, `gather`, `bring` |
| 398507 | dev | lego 02.wav | Anthousai | bricks of Lego in a bowl | `burst`, `gather` |
| 398509 | dev | lego 01.wav | Anthousai | bricks of Lego in a bowl | `burst`, `gather`, `bring` |
| 398515 | dev | lego 04.wav | Anthousai | bricks of Lego in a bowl | `burst`, `gather`, `bring` |
| 406270 | dev | hit - wooden 04.wav | Anthousai | a hit on wood | `cannon`, `laid`, `crumble`, `march_toys_loop`, `train_loop`, answers of soldier, cannon, nutcracker |
| 406271 | dev | hit - wooden 03.wav | Anthousai | a hit on wood | `tower`, `cannon`, `crumble`, `march_toys_loop`, `train_loop`, answers of soldier, cannon, nutcracker |
| 406272 | dev | hit - wooden 02.wav | Anthousai | a hit on wood | `tower`, `cannon`, `fall_toy`, `crumble`, `march_toys_loop`, `train_loop`, answers of soldier, cannon, nutcracker |
| 406273 | dev | hit - wooden 01.wav | Anthousai | a hit on wood | `hit_building`, `tower`, `fall_toy`, `gather`, `hammer`, `crumble`, `hero_toys`, `march_toys_loop`, `train_loop`, answers of soldier, nutcracker |
| 406274 | dev | hit - wooden 08.wav | Anthousai | a hit on wood | `hit_building`, `fall_toy`, `gather`, `bring`, `hammer`, `laid`, `built`, `crumble`, `select`, `order`, `march_toys_loop`, `train_loop`, answers of nutcracker, soldier |
| 406275 | dev | hit - wooden 07.wav | Anthousai | a hit on wood | `hit_building`, `burst`, `fall_toy`, `bring`, `crumble`, `march_toys_loop`, `train_loop`, answers of nutcracker, soldier |
| 406276 | dev | hit - wooden 06.wav | Anthousai | a hit on wood | `burst`, `fall_toy`, `laid`, `crumble`, `march_toys_loop`, `train_loop`, answers of soldier |
| 406277 | dev | hit - wooden 05.wav | Anthousai | a hit on wood | `hit_building`, `musket`, `burst`, `fall_toy`, `hammer`, `crumble`, `order`, `march_toys_loop`, `train_loop` |
| 406278 | dev | hit - wooden 09.wav | Anthousai | a hit on wood | `hit_building`, `fall_toy`, `bring`, `hammer`, `laid`, `built`, `crumble`, `select`, `refused`, `lost`, `march_toys_loop` |
| 406427 | dev | Cutlery-004.wav | kretopi | cutlery | `hit_toy` |
| 406430 | dev | Cutlery-001.wav | kretopi | cutlery | `hit_toy` |
| 406433 | dev | Cutlery-006.wav | kretopi | cutlery | `hit_toy` |
| 406436 | dev | Cutlery-009.wav | kretopi | cutlery | `hit_toy` |
| 406444 | dev | Cutlery-016.wav | kretopi | cutlery | `hit_toy` |
| 406661 | dev | Tapping nails off table_louder.wav | tlcolbe | fingernails tap on a table | `march_mice_loop` |
| 412191 | eval | shower box.wav | jimmyfisher | a cardboard box is hit | `hit_building` |
| 415107 | dev | catwhirr.wav | steffcaffrey | a cat trills | `cat_stirs` |
| 418274 | dev | Fire_Wood_Crackle_Dry.WAV | 29chaza | a wood fire, dry | `burns` |
| 422742 | dev | Fire_Crackle_1.wav | KieranKeegan | a fire crackles | `burns` |
| 423809 | dev | Match strike 01 | scalywhale | a match is struck | `gather` |
| 423811 | dev | Match strike 03 | scalywhale | a match is struck | `gather` |
| 427393 | dev | Tap on Wooden Table | zembacraftworks | a tap on a table top of wood | `crumble` |
| 434143 | dev | Cork pop.wav | mfearnley | a cork is drawn from a bottle | `musket`, `cannon` |
| 434333 | dev | Rattling drawer box | draftcraft | screw nuts shaken in a wooden box | `burst`, `gather` |

Two more of them were only measured, to work out tones of our own after them: 157263 (`spieluhr10.wav` by baujahr66, a tooth of a music
box) and 413761 (`Celesta_C#4.wav` by pjcohen). Both are CC0 as well.

Fetched while looking for the right ones, measured and not used in any sound (163 clips of the same data set, all CC0; `fetch.py`
leaves them out): 18366, 24731, 24734, 26769, 33561, 64004, 64005, 64006, 64008, 64009, 64010, 64013, 64014, 64015, 64018, 66512,
66515, 66517, 66518, 81973, 82802, 94131, 96147, 96148, 96718, 97892, 103998, 119482, 125320, 134791, 137080, 137082, 138044,
139958, 149899, 157152, 157156, 157157, 162807, 170298, 171233, 173034, 173035, 173052, 176964, 181261, 182854, 184735, 184736,
184737, 184738, 184739, 184740, 184741, 184743, 184744, 187143, 187144, 188226, 190945, 196251, 201285, 208031, 210059, 210083,
211393, 213346, 215476, 215842, 215843, 215846, 215847, 222749, 232921, 235667, 235903, 240015, 252015, 253658, 256862, 257938,
259553, 273934, 336608, 340534, 344578, 347353, 347359, 349264, 349270, 349893, 349897, 350592, 353108, 361185, 361186, 361193,
361194, 365517, 369988, 376195, 376392, 378288, 379012, 379232, 379233, 379234, 379235, 379237, 379239, 380642, 380643, 381399,
386172, 387542, 389687, 389692, 392070, 393777, 393908, 393909, 393910, 393911, 397487, 397488, 397651, 397807, 398497, 398498,
398499, 398503, 398508, 398513, 398981, 398984, 406285, 406428, 406429, 406431, 406432, 406437, 406438, 406441, 406443, 406445,
406658, 410404, 414260, 418229, 418515, 418520, 419972, 420402, 420403, 422741, 422850, 422851, 423810, 426267, 429112, 429113,
431783, 432422. The same goes for one sheet, the March of the Wooden Soldiers (op. 39 no. 5) from the Mutopia Project.
