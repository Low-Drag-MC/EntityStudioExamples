# Where the sounds of Clutch come from

The music and every sound are original and made by the scripts in this folder. Clutch's voice is worked out from nothing (`clutch.py`), and
so are its small motors, the lamps, the glass, the bell of the change machine and the soft lead and the string machine of the band; the rest is
put together from recordings that their makers gave to the public domain. Only audio rendered from them is part of the mod; the recordings
themselves are not in this repository. `fetch.py` gets them, pinned to the commits given here, into `tmp/showcase/claw/sound/downloads/`.
Everything is under CC0 1.0, so nobody has to be named; we do it here with thanks.

## The music

`music` and `music_big_loop`, the jingles and `full` were written for this game and stand as notes in `score.py` and `calls.py`. No tune, bass
line or arrangement of anybody else is used.

## Libraries

| folder | what it is | source | used for |
| --- | --- | --- | --- |
| `vcsl` | Versilian Community Sample Library | https://github.com/sgossner/VCSL/tree/c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e | the electric piano (`Electrophones/TX81Z/FM Piano`, sampled from the synthesizer with patches made by its players, as `Origin.txt` there says) and the vibraphone (soft mallets) of the music, the jingles and `full`; the mark tree in `double`, `surprise`, `full`; the timpani in `big` |
| `bass` | Growlybass by Karoryfer Lecolds (readme: "Royalty-free for all commercial and non-commercial use.") | https://github.com/sfzinstruments/karoryfer.growlybass/tree/4f483268fc66b5a6d5781d421c0d11b8d08d3fc6 | the bass of the music, `double`, `full` |
| `jazz` | Virtuosity Drums, played by Austin McMahon, by Versilian Studios | https://github.com/sfzinstruments/virtuosity_drums/tree/9f04cf9a734527edfbb0a4eee1f674e45bbf71bc | the drums, shaker and tambourine of the music and `full`, the skin in `beat` |
| `guitar` | FreePats Electric Guitar FSBS, recorded direct | https://github.com/freepats/electric-guitar-FSBS-direct/tree/4c1d54601836c3e1a262b0bb0f3dea0c0a881ad3 | the guitar of the music, through a small amplifier computed in `players.py` |
| `body` | Body Percussion | https://github.com/sfzinstruments/body_percussion/tree/4ac9d8966679c648b62fa10a188179e186b97f24 | the hands in `clap` and `misclap` |

Licence file of each: `LICENSE` (`LICENSE.txt` in `guitar`) at the top of the repository, the text of CC0 1.0. Each was read in the copy that
came with the download.

## Single recordings of Freesound

They were taken out of the data set FSD50K (Fonseca and others, Universitat Pompeu Fabra), from the copy at
https://huggingface.co/datasets/Fhrozen/FSD50k/tree/ccf1acaff12f3f4a4c10052dddafbb6d22152c9b (folders `clips/dev` and `clips/eval`).
The data set as a collection is under CC BY 4.0, and its licence adds that nobody has to comply with it for material in the public
domain. Every clip has its own licence, which stands in the data set's `dev_clips_info_FSD50K.json` and `eval_clips_info_FSD50K.json`;
only clips given there as http://creativecommons.org/publicdomain/zero/1.0/ are used. A clip's page is
`https://freesound.org/s/<number>`. `fetch.py` reads this table.

| number | part | title | by | what is heard | used for |
| --- | --- | --- | --- | --- | --- |
| 59328 | dev | electro_toothbrush_without_head_near.wav | vibe_crc | an electric toothbrush without its head | `motor` |
| 104816 | dev | SamsungST60-FocusingSound.wav | qubodup | a small camera focuses | `drop` |
| 167454 | dev | gurgle then slurp.wav | Kneedless | gurgling and slurping from a cup | `slurp` |
| 185045 | eval | Coins.wav | justeluis | coins are put into a vending machine | `coin` |
| 200979 | dev | Refridgerator hum.wav | NHumphrey | a refrigerator hums | `pot_loop` |
| 208032 | dev | Chihuahuas Fight/Growl | Mewsel | a small dog growls | `big` |
| 209683 | dev | Camcorder Sony TG3 Lens Open | maisonsonique | the lens of a video camera opens | `release`, `surprise` |
| 222763 | eval | Beer Fridge | producerdan | bottles stir in a small refrigerator | `nudge` |
| 249931 | dev | pressing a light toggle switch | hintringer | a light switch | `coin`, `drop`, `close`, `release`, `empty`, `sold`, `anew`, `broke`, `ui` |
| 254982 | eval | Trash Can Lid | dauser | the flap lid of a bin swings shut | `won`, `double` |
| 330963 | dev | Bird Flap B 04.wav | Adam_N | a pair of gloves is flapped | `throw` |
| 330965 | dev | Bird Flap B 02.wav | Adam_N | a pair of gloves is flapped | `throw` |
| 330967 | dev | Bird Flap B 05.wav | Adam_N | a tea towel is flapped | `throw` |
| 341609 | dev | Electricity 1 | PureAudioNinja | an electric hum | `happening` |
| 346692 | dev | Body fall_04.wav | Adam_N | somebody lets himself fall | `refill`, `big`, `won`, `double`, `placed`, `catch`, `land`, `close`, `nudge` |
| 346693 | dev | Body fall_03.wav | Adam_N | somebody lets himself fall | `refill`, `big`, `won`, `double`, `placed`, `catch`, `land`, `close`, `nudge` |
| 346694 | dev | Body fall_02.wav | Adam_N | somebody lets himself fall | `refill`, `big`, `won`, `double`, `placed`, `catch`, `land`, `close`, `nudge` |
| 346695 | dev | Body fall_01.wav | Adam_N | somebody lets himself fall | `refill`, `big`, `won`, `double`, `placed`, `catch`, `land`, `close`, `nudge` |
| 349277 | dev | Coin on coins_01.wav | Adam_N | a coin falls on coins | `coin` |
| 362818 | dev | CameraFocusing.wav | Tony01726 | a camera focuses | `close` |
| 379232 | dev | skiffy3.wav | westington | a dog's rubber toy squeaks | `squeak` |
| 379233 | dev | skiffy2.wav | westington | a dog's rubber toy squeaks | `squeak`, `slipped` |
| 379234 | dev | skiffy1.wav | westington | a dog's rubber toy squeaks | `squeak`, `refill` |
| 379235 | dev | skiffy8.wav | westington | a dog's rubber toy squeaks | `squeak`, `slipped` |
| 379237 | dev | skiffy6.wav | westington | a dog's rubber toy squeaks | `squeak`, `slipped` |
| 379239 | dev | skiffy9.wav | westington | a dog's rubber toy squeaks | `squeak` |
| 382665 | dev | Close Cabinet Drawer_medium pitch.wav | bbrocer | the drawer of a cabinet is shut | `nudge`, `tilt`, `sold`, `anew` |
| 392782 | dev | golpealvidrio | lucho0880 | a blow on a pane of glass | `nudge`, `drop` |
| 394934 | dev | Raindrops on window sill 3 (close) | giddster | drops of rain on a window sill | `pot_loop` |
| 394936 | dev | Raindrops on window sill 1 (short) | giddster | drops of rain on a window sill | `pot_loop` |
| 398741 | dev | rain - outside window.wav | Anthousai | rain outside a window | `pot_loop` |
| 400112 | dev | Natural Metal Coin Sound 4.wav | shnur_ | coins are counted out | `pays` |
| 400113 | dev | Natural Metal Coin Sound 3.wav | shnur_ | coins are counted out | `pays` |
| 400115 | dev | Natural Metal Coin Sound 1.wav | shnur_ | coins are counted out | `pays` |
| 400116 | dev | Natural Metal Coin Sound 5.wav | shnur_ | coins are counted out | `pays` |
| 406614 | eval | Camera Flash_Crackle_Near_Mono.wav | _stubb | a camera flash crackles | `happening` |
| 418853 | dev | clean wet gulps.wav | Wizage | gulps | `sold` |
| 434143 | dev | Cork pop.wav | mfearnley | a cork is drawn from a bottle | `surprise` |

Fetched while looking for the right ones, measured and not used in any sound (126 clips of the same data set, all given there as
CC0; `fetch.py` leaves them out): 14240, 31354, 32903, 32904, 51143, 62375, 72674, 83189, 83915, 116608, 118200, 118210, 119558,
125335, 128316, 128317, 128321, 128322, 128326, 128331, 128332, 136469, 153090, 154401, 154795, 155390, 167874, 169143, 176539,
182571, 187136, 190579, 191457, 202636, 203172, 209578, 209684, 222603, 232549, 232551, 232552, 232560, 232562, 233204, 233288,
235495, 235496, 235535, 236812, 243774, 244421, 244688, 250194, 250195, 257541, 270590, 271456, 276577, 320139, 320345, 326743,
328760, 330247, 332675, 333404, 333410, 333420, 336541, 336572, 336573, 336574, 336575, 336576, 336577, 336578, 336579, 336580,
341405, 341612, 344002, 348243, 351304, 365620, 371279, 376308, 378269, 383734, 383742, 389458, 389999, 390388, 391942, 391951,
395352, 395353, 395356, 395357, 395824, 396240, 396467, 400188, 402657, 403057, 407637, 413566, 414819, 422670, 422671, 423331,
423332, 423333, 423334, 423335, 423336, 423337, 423338, 423339, 424809, 426363, 427089, 427389, 427549, 429124, 433860, 433998,
434344. One of them, 209578, is put together from recordings of three other people whose licences could not be checked, and was
left out for that reason.
