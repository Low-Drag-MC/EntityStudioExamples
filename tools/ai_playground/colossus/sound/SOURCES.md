# Where the sounds of The Hill That Walks come from

The music and every sound are original and made by the scripts in this folder. Nearly all of it is put together from recordings that
their makers gave to the public domain: played slower, cut, filtered, laid over each other. Computed are only the lowest part of the
great blows, some air and breath noise, and the rooms and the valley around it all. Only audio rendered from the recordings is part of
the mod; the recordings themselves are not in this repository. `fetch.py` gets them, pinned to the commits given here, into
`tmp/showcase/colossus/sound/downloads/`. Everything is under CC0 1.0 or in the public domain, so nobody has to be named; we do it here
with thanks.

| script | what it makes |
| --- | --- |
| `giant.py` | the giant: feet, fists, boulders, voice, breath (`earth.py` is the stone, soil and wood it is made of) |
| `climber.py` | hands and feet in moss, the sword, the mirrors, the wind on the giant's back |
| `place.py` | the valley, the blossoms, the tune at the end |
| `score.py`, `players.py`, `music.py` | the notes, who plays them, the mix |
| `sound.py` | the tool box |
| `events.py`, `build.py`, `check.py`, `mix.py` | the list of events, making the files, measuring them, two mixes to listen to |

## Libraries

| folder | what it is | source | used for |
| --- | --- | --- | --- |
| `vcsl` | Versilian Community Sample Library, by Versilian Studios and contributors | https://github.com/sgossner/VCSL/tree/c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e | the zither (dan tranh) and the low flutes (tenor and bass recorder) of the music and of `won`; hand chimes in `music_rest`; wine glasses in `seal_hum_loop` and `seal_breaks`; hand bells, bell tree and mark tree in `bloom` and `won` |
| `vsco` | VSCO 2 Community Edition, by Versilian Studios | https://github.com/sgossner/VSCO-2-CE/tree/440300901dfe9275fd84e0b7763af1f8443ae62e | strings, brass, flute, big drums, gong and cymbals of the music; a rubbed drum in `heave` and `wake`; a scraped brick wherever stone grinds on stone |

Licence file of each: `LICENSE` at the top of the repository, the text of CC0 1.0 (`vsco` carries it without the first paragraph of
notices). Each was read in the copy that came with the download.

## The National Park Service of the United States

Recordings made in the parks. The page of the Yellowstone sound library says: "The files available here were recorded in the park and are
in the public domain. They may be downloaded and used without limitation; however, please credit the 'National Park Service' where
appropriate." (https://www.nps.gov/yell/learn/photosmultimedia/soundlibrary.htm). The page of the sound gallery says: "The files are in the
public domain and may be downloaded. Enjoy, and please give the appropriate credit." (https://www.nps.gov/subjects/sound/gallery.htm).
Credit for all of them: National Park Service. `fetch.py` reads this table; the paths are below https://www.nps.gov/.

| file | what is heard | page | used for |
| --- | --- | --- | --- |
| `nps-audiovideo/legacy/mp3/nri/avElement/nri-AlligatorEVER1.mp3` | an alligator, Everglades | subjects/sound/sounds-alligator.htm | roar |
| `nps-audiovideo/legacy/mp3/nri/avElement/nri-AvalancheDENA.mp3` | an avalanche, Denali | subjects/sound/avalanche.htm | stomp |
| `nps-audiovideo/legacy/mp3/nri/avElement/nri-HermitThrushYOSE.mp3` | a hermit thrush, Yosemite | subjects/sound/sounds-hermit-thrush.htm | bloom, valley_loop |
| `nps-audiovideo/legacy/mp3/nri/avElement/nri-RockslideYOSE.mp3` | a rock slide, Yosemite | subjects/sound/rockfall.htm | shake, wake, fall, lies_down |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-040201LowerGeyserBasinWindInTreesBinaural01011.mp3` | wind in trees, Yellowstone | yell/learn/photosmultimedia/sounds-soundscapes.htm | wind_high_loop, bloom, valley_loop |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-DragonsMouth.mp3` | Dragon's Mouth Spring, water and steam in a cave | yell/learn/photosmultimedia/sounds-dragonsmouth.htm | roar, groan, breath, lies_down |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-ElkBugle1.mp3` | an elk | yell/learn/photosmultimedia/sounds-elk.htm | roar |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-YELLBlackSandPool20150323T11ms01.mp3` | bubbles that burst underground, Black Sand Pool | yell/learn/photosmultimedia/sounds-blacksandpool.htm | pull_free |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-YELLMM8K2005918Bison.mp3` | bison | yell/learn/photosmultimedia/sounds-bison.htm | roar, groan |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-YELLWEME20150425ms.mp3` | a western meadowlark | yell/learn/photosmultimedia/sounds-westernmeadowlark.htm | bloom, valley_loop |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-YELLWarblingVireoMammoth20150614T29ms.mp3` | a warbling vireo | yell/learn/photosmultimedia/sounds-warblingvireo.htm | bloom, valley_loop |
| `nps-audiovideo/legacy/mp3/imr/avElement/yell-YELLgrizzlyC20160626SM303143.mp3` | a grizzly bear | yell/learn/photosmultimedia/grizzlysounds.htm | roar, groan |

## Single recordings of Freesound

They were taken out of the data set FSD50K (Fonseca and others, Universitat Pompeu Fabra), from the copy at
https://huggingface.co/datasets/Fhrozen/FSD50k/tree/ccf1acaff12f3f4a4c10052dddafbb6d22152c9b (folders `clips/dev` and `clips/eval`).
The data set as a collection is under CC BY 4.0, and its licence adds that nobody has to comply with it for material in the public
domain. Every clip has its own licence, which stands in the data set's `dev_clips_info_FSD50K.json` and `eval_clips_info_FSD50K.json`;
only clips given there as http://creativecommons.org/publicdomain/zero/1.0/ are used. A clip's page is
`https://freesound.org/s/<number>`. `fetch.py` reads this table.

| number | part | title | by | used for |
| --- | --- | --- | --- | --- |
| 14186 | dev | 38.wav | adcbicycle | hurt |
| 30934 | dev | mud of jungle footsteps by paul.wav | aust_paul | pull_free, rock_pick |
| 48248 | dev | footstepswetgrass.WAV | stomachache | pull_free, grab, hop, slip, roll, land, struck_down, climb |
| 76887 | eval | Medium bowl.wav | airtaxi | struck_down |
| 97167 | dev | Skinnjacka.wav | Ryding | grab, hop, slip, roll, land, hurt, struck_down, climb |
| 107121 | dev | CrDr_006.wav | tec studios | heave, rock_pick, creak_loop |
| 109359 | dev | wood breaking.aiff | SoundCollectah | stomp, heave, slam, pull_free, rock_pick, rock_land |
| 131348 | eval | Bell at Daitokuji temple,kyoto.wav | kaonaya | bloom |
| 132929 | dev | Explosion and Rubble/Debris | CkSned | step, stomp, heave, slam, pull_free, sweep, swat, rock_pick, rock_land |
| 147584 | dev | Far_Off_Boom.wav | CaCtUs2003 | stomp, knee, lies_down |
| 155460 | eval | low gong bash | hiddenpersuader | seal_breaks |
| 159645 | dev | CHAIR,_WOODEN_SQUEAKS2.wav | rightpurdy | heave, wake, lies_down, creak_loop |
| 164472 | dev | Crack of branch 3.wav | Adam_N | stomp, heave, slam, pull_free, rock_pick, rock_land |
| 164747 | eval | stonecrushing | rucisko | step, stomp, heave, slam, pull_free, sweep, swat, rock_pick |
| 172000 | eval | glass2.wav | drewkelly | plunge, seal_breaks |
| 186951 | dev | cannon_boom7.wav | ReadeOnly | stomp, slam |
| 188204 | dev | Wooden chair, slide scrape on wood floor.wav | SpliceSound | heave, pull_free, sweep, rock_pick, rock_throw, shake, groan, wake, lies_down, breath, creak_loop |
| 194684 | dev | BreakingVase02.wav | kingsrow | seal_breaks |
| 194685 | dev | BreakingVase01.wav | kingsrow | plunge |
| 203379 | dev | glass_shard_bounce.ogg | C_Rogers | plunge, seal_breaks |
| 203380 | dev | glass_shard_bounce_3.ogg | C_Rogers | plunge |
| 204185 | eval | breaking_glass1.wav | reg7783 | seal_breaks |
| 213392 | dev | LargeWoodDoorCloseScrape.wav | chewiesmissus | heave, pull_free, sweep, rock_pick, rock_throw, shake, groan, wake, lies_down, breath, creak_loop |
| 233130 | dev | Cow - Moo 1 - 96kHz.wav | JarredGibb | roar, groan |
| 233137 | dev | Cow - Breath Multiple 1 - 96kHz.wav | JarredGibb | groan, lies_down, breath |
| 233146 | dev | Cow - Moan 2 - 96kHz.wav | JarredGibb | roar, groan |
| 240934 | eval | NEPTUN-Solo-07 Tibetan Singing Bowl | the_very_Real_Horst | raise, seal_breaks, won, bloom, music_still, music_rest |
| 241333 | dev | Whitethroat.wav | scoffo | valley_loop |
| 256862 | dev | Howling Wind | Kodack | wind_high_loop |
| 269251 | eval | splash water | blukotek | swat |
| 273466 | dev | Big door creak.wav | jemburyturner | heave, pull_free, wake, lies_down, creak_loop |
| 275293 | dev | Didg Howl 1.wav | dylanbigdaddy | roar, groan |
| 275295 | dev | Didg Howl 3.wav | dylanbigdaddy | groan |
| 275296 | dev | Didg Howl 2.wav | dylanbigdaddy | roar, groan |
| 276938 | dev | breaking_glass_mirror_Rode_NTG3.wav | gladkiy | plunge |
| 276939 | dev | breaking_glass_mirror_Audio_Technica_MB2K.wav | gladkiy | plunge, seal_breaks |
| 278930 | dev | soil_17c_boots_run.wav | sturmankin | step, stomp, slam, pull_free, rock_pick, rock_throw, rock_land, shake |
| 278931 | dev | soil_18c_trekkingboots_run.wav | sturmankin | step, stomp, slam, pull_free, rock_pick, rock_throw, rock_land, shake |
| 319206 | dev | Dry Grass Crunch.wav | worthahep88 | grab, hop, slip, roll, land, struck_down, climb |
| 321143 | dev | Concrete and Glass breaking in dumpster | rodincoil | slam, swat, rock_land |
| 326782 | dev | Sword_Clash (12).wav | JohnBuhr | clang |
| 326795 | dev | Sword_Clash (46).wav | JohnBuhr | clang |
| 326800 | dev | Sword_Clash (50).wav | JohnBuhr | plunge |
| 326838 | dev | Sword_Clash (22).wav | JohnBuhr | plunge |
| 326848 | dev | Sword_Clash (40).wav | JohnBuhr | plunge, seal_breaks |
| 330964 | dev | Bird Flap B 03.wav | Adam_N | sweep |
| 330966 | dev | Bird Flap B 01.wav | Adam_N | sweep |
| 336487 | dev | Boom_01.wav | Faulkin | step, stomp, slam, swat, rock_land, knee, wake, fall, lies_down, hurt, plunge, tired, struck_down |
| 351416 | dev | SWITCH SWISH(FS).mp3 | tubbers | sweep, rock_throw |
| 351422 | dev | Wood crack | Diramus | stomp, heave, slam, pull_free, rock_pick, rock_land |
| 354098 | dev | rip of a rotten bough slowly, close up, cracking, H6.wav | Bini_trns | stomp, heave, slam, pull_free, rock_pick, rock_land |
| 354103 | dev | few small branches snapping, close up, high frequency,H6.wav | Bini_trns | stomp, heave, slam, pull_free, rock_pick, rock_land |
| 354104 | dev | splitting an old tree trunk, close up, one single crack, H6.wav | Bini_trns | stomp, heave, slam, pull_free, rock_pick, rock_land |
| 362249 | dev | grass footsteps fast.mp3 | DSOADigital | step |
| 368258 | eval | ground texture.WAV | snoezel | step, stomp, heave, slam, pull_free, swat, rock_pick, rock_throw, slip |
| 368453 | dev | LeavesRustling.mp3 | SierraHWills | bloom, valley_loop |
| 369075 | dev | VSH-02-fist-slam-concrete wall-long.wav | newagesoup | step, stomp, knee, wake, fall, lies_down |
| 369079 | dev | VSH-06-fist-slam-concrete wall-dry.wav | newagesoup | step, slam, rock_land |
| 369095 | dev | VSH-21-fist-slam-concrete wall-long.wav | newagesoup | step, slam, swat, rock_land, knee, wake, fall |
| 369117 | dev | VSH-15-hand-slap-concrete wall-short.wav | newagesoup | swat |
| 369981 | eval | Stone dropping to ground_northern87 | northern87 | step, stomp, heave, slam, pull_free, swat, rock_pick, rock_throw |
| 371717 | dev | F4_clothes in the wind.mp3 | Iamgiorgio | wind_high_loop |
| 380488 | dev | Sword Swipes | Pinball_Wiz | sweep, rock_throw, hop |
| 382654 | dev | Paper Fluttering.wav | bbrocer | shake |
| 386100 | dev | Anvil - Lokomo A 100 kg - Hammer on back 1 time short | ldezem | clang |
| 386102 | dev | Anvil - Lokomo A 100 kg - Hammer on horn 1 time | ldezem | clang |
| 386103 | dev | Anvil - Lokomo A 100 kg - Hammer on horn 1 time short | ldezem | plunge |
| 386105 | dev | Anvil - Lokomo A 100 kg - Hammer on back 1 time and bright | ldezem | plunge |
| 386106 | dev | Anvil - Lokomo A 100 kg - Hammer on back 1 time short and bright | ldezem | plunge, seal_breaks |
| 388733 | dev | Small stream | Inkahootz81 | valley_loop |
| 389170 | eval | Fabric Flap.wav | akennedybrewer | grab, hop, slip, roll, land, hurt, struck_down, climb |
| 389522 | dev | Singing Bowl_23042017 03 [RAW] | cabled_mess | plunge |
| 389523 | dev | Singing Bowl_23042017 02 [RAW] | cabled_mess | clang |
| 389524 | dev | Singing Bowl_23042017 01 [RAW] | cabled_mess | raise, seal_breaks, seal_hum_loop, bloom |
| 389665 | dev | Thump; close.wav | TylerAM | step, stomp, slam, swat, rock_land, knee, wake, fall, lies_down, roll, land, hurt, seal_breaks, tired, struck_down |
| 390858 | dev | RockScrape03.wav | nickyg11p | slip |
| 394732 | dev | inhale | inseedee | wake, breath |
| 398944 | dev | 151920_carroll27_exhale_mono.aif | carroll27 | groan, wake, lies_down, breath |
| 399641 | dev | Sigh #2.MP3 | SoundsForHim | groan, wake, lies_down, breath |
| 400605 | dev | Harmony Bell | newagesoup | raise, seal_hum_loop |
| 402382 | dev | Bells Bong | freemaster2 | plunge, seal_breaks |
| 403047 | dev | water_forest_stream_08_l.wav | teadrinker | valley_loop |
| 403048 | dev | water_forest_stream_03_l.wav | teadrinker | valley_loop |
| 407014 | dev | Wind_Arctic_Storm_Breeze-008.wav | erothebest | wind_high_loop |
| 411070 | dev | Crumpling Leaves | Hjkloom11 | shake |
| 411148 | dev | running in grass | ETM654 | grab, hop, slip, roll, land, struck_down, climb |
| 415136 | dev | singing bowl - single strike 5 | s-light | clang |
| 415137 | dev | singing bowl - single strike 4 | s-light | plunge |
| 415138 | dev | singing bowl - single strike 3 | s-light | raise, seal_breaks, bloom |
| 420716 | dev | ship horn very close | tierrafilm | roar, groan |
| 422633 | eval | Break something (ice/glass/...) | Aurelon | rock_land |
| 424740 | eval | Wind on grass | Joaofmms | wind_high_loop |
| 429802 | dev | Pasos Tierra.wav | Camilo_Vargas13 | grab, hop, slip, roll, land, struck_down, climb |
| 431390 | dev | Short Increasing Rumble | epicdude959 | wake |
| 434339 | dev | Hammer hitting an anvil | draftcraft | plunge, clang |

## Text of CC0 1.0

```
Creative Commons Legal Code

CC0 1.0 Universal

    CREATIVE COMMONS CORPORATION IS NOT A LAW FIRM AND DOES NOT PROVIDE
    LEGAL SERVICES. DISTRIBUTION OF THIS DOCUMENT DOES NOT CREATE AN
    ATTORNEY-CLIENT RELATIONSHIP. CREATIVE COMMONS PROVIDES THIS
    INFORMATION ON AN "AS-IS" BASIS. CREATIVE COMMONS MAKES NO WARRANTIES
    REGARDING THE USE OF THIS DOCUMENT OR THE INFORMATION OR WORKS
    PROVIDED HEREUNDER, AND DISCLAIMS LIABILITY FOR DAMAGES RESULTING FROM
    THE USE OF THIS DOCUMENT OR THE INFORMATION OR WORKS PROVIDED
    HEREUNDER.

Statement of Purpose

The laws of most jurisdictions throughout the world automatically confer
exclusive Copyright and Related Rights (defined below) upon the creator
and subsequent owner(s) (each and all, an "owner") of an original work of
authorship and/or a database (each, a "Work").

Certain owners wish to permanently relinquish those rights to a Work for
the purpose of contributing to a commons of creative, cultural and
scientific works ("Commons") that the public can reliably and without fear
of later claims of infringement build upon, modify, incorporate in other
works, reuse and redistribute as freely as possible in any form whatsoever
and for any purposes, including without limitation commercial purposes.
These owners may contribute to the Commons to promote the ideal of a free
culture and the further production of creative, cultural and scientific
works, or to gain reputation or greater distribution for their Work in
part through the use and efforts of others.

For these and/or other purposes and motivations, and without any
expectation of additional consideration or compensation, the person
associating CC0 with a Work (the "Affirmer"), to the extent that he or she
is an owner of Copyright and Related Rights in the Work, voluntarily
elects to apply CC0 to the Work and publicly distribute the Work under its
terms, with knowledge of his or her Copyright and Related Rights in the
Work and the meaning and intended legal effect of CC0 on those rights.

1. Copyright and Related Rights. A Work made available under CC0 may be
protected by copyright and related or neighboring rights ("Copyright and
Related Rights"). Copyright and Related Rights include, but are not
limited to, the following:

  i. the right to reproduce, adapt, distribute, perform, display,
     communicate, and translate a Work;
 ii. moral rights retained by the original author(s) and/or performer(s);
iii. publicity and privacy rights pertaining to a person's image or
     likeness depicted in a Work;
 iv. rights protecting against unfair competition in regards to a Work,
     subject to the limitations in paragraph 4(a), below;
  v. rights protecting the extraction, dissemination, use and reuse of data
     in a Work;
 vi. database rights (such as those arising under Directive 96/9/EC of the
     European Parliament and of the Council of 11 March 1996 on the legal
     protection of databases, and under any national implementation
     thereof, including any amended or successor version of such
     directive); and
vii. other similar, equivalent or corresponding rights throughout the
     world based on applicable law or treaty, and any national
     implementations thereof.

2. Waiver. To the greatest extent permitted by, but not in contravention
of, applicable law, Affirmer hereby overtly, fully, permanently,
irrevocably and unconditionally waives, abandons, and surrenders all of
Affirmer's Copyright and Related Rights and associated claims and causes
of action, whether now known or unknown (including existing as well as
future claims and causes of action), in the Work (i) in all territories
worldwide, (ii) for the maximum duration provided by applicable law or
treaty (including future time extensions), (iii) in any current or future
medium and for any number of copies, and (iv) for any purpose whatsoever,
including without limitation commercial, advertising or promotional
purposes (the "Waiver"). Affirmer makes the Waiver for the benefit of each
member of the public at large and to the detriment of Affirmer's heirs and
successors, fully intending that such Waiver shall not be subject to
revocation, rescission, cancellation, termination, or any other legal or
equitable action to disrupt the quiet enjoyment of the Work by the public
as contemplated by Affirmer's express Statement of Purpose.

3. Public License Fallback. Should any part of the Waiver for any reason
be judged legally invalid or ineffective under applicable law, then the
Waiver shall be preserved to the maximum extent permitted taking into
account Affirmer's express Statement of Purpose. In addition, to the
extent the Waiver is so judged Affirmer hereby grants to each affected
person a royalty-free, non transferable, non sublicensable, non exclusive,
irrevocable and unconditional license to exercise Affirmer's Copyright and
Related Rights in the Work (i) in all territories worldwide, (ii) for the
maximum duration provided by applicable law or treaty (including future
time extensions), (iii) in any current or future medium and for any number
of copies, and (iv) for any purpose whatsoever, including without
limitation commercial, advertising or promotional purposes (the
"License"). The License shall be deemed effective as of the date CC0 was
applied by Affirmer to the Work. Should any part of the License for any
reason be judged legally invalid or ineffective under applicable law, such
partial invalidity or ineffectiveness shall not invalidate the remainder
of the License, and in such case Affirmer hereby affirms that he or she
will not (i) exercise any of his or her remaining Copyright and Related
Rights in the Work or (ii) assert any associated claims and causes of
action with respect to the Work, in either case contrary to Affirmer's
express Statement of Purpose.

4. Limitations and Disclaimers.

 a. No trademark or patent rights held by Affirmer are waived, abandoned,
    surrendered, licensed or otherwise affected by this document.
 b. Affirmer offers the Work as-is and makes no representations or
    warranties of any kind concerning the Work, express, implied,
    statutory or otherwise, including without limitation warranties of
    title, merchantability, fitness for a particular purpose, non
    infringement, or the absence of latent or other defects, accuracy, or
    the present or absence of errors, whether or not discoverable, all to
    the greatest extent permissible under applicable law.
 c. Affirmer disclaims responsibility for clearing rights of other persons
    that may apply to the Work or any use thereof, including without
    limitation any person's Copyright and Related Rights in the Work.
    Further, Affirmer disclaims responsibility for obtaining any necessary
    consents, permissions or other rights required for any use of the
    Work.
 d. Affirmer understands and acknowledges that Creative Commons is not a
    party to this document and has no duty or obligation with respect to
    this CC0 or use of the Work.
```
