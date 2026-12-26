# Where the sounds of This Side Up come from

The music and every sound are original and made by the scripts in this folder: partly computed (`china.py` has the models of cups,
plates, jars and shards), partly put together from recordings that their makers gave to the public domain. Only audio rendered from
them is part of the mod; the recordings themselves are not in this repository. `fetch.py` gets them, pinned to the commits given here,
into `tmp/showcase/gravity/downloads/`. Everything is under CC0 1.0, so nobody has to be named; we do it here with thanks.

## Libraries

| folder | what it is | source | used for |
| --- | --- | --- | --- |
| `vcsl` | Versilian Community Sample Library | https://github.com/sgossner/VCSL/tree/c1ea7bcc3c7309650ab0da9d15c9cd1fbc4a4c7e | the zither (dan tranh) of the music, the jingles and the tether; gong, slit drum, bass drum, cymbals, hand bells, brake drum (`panel`), wine glasses (`heal`, `orb_burst`) |
| `vsco` | VSCO 2 Community Edition by Versilian Studios | https://github.com/sgossner/VSCO-2-CE/tree/440300901dfe9275fd84e0b7763af1f8443ae62e | pizzicato and bowed strings, double bass, low brass, big drums; a rubbed drum in `turn`, a scraped brick in `urn_step` |
| `rusty` | Big Rusty Drums by Karoryfer Samples | https://github.com/sfzinstruments/karoryfer.big-rusty-drums/tree/f07ce00df34a46b6b08375be56fe116cf15782bc | the drum kit of `music_fight` |
| `bass` | Growlybass by Karoryfer Lecolds (readme: "Royalty-free for all commercial and non-commercial use.") | https://github.com/sfzinstruments/karoryfer.growlybass/tree/4f483268fc66b5a6d5781d421c0d11b8d08d3fc6 | the electric bass of `music_fight` |
| `jazz` | Virtuosity Drums by Versilian Studios | https://github.com/sfzinstruments/virtuosity_drums/tree/9f04cf9a734527edfbb0a4eee1f674e45bbf71bc | wood blocks and shaker of the music, the jingles and the ticks |
| `body` | Body Percussion | https://github.com/sfzinstruments/body_percussion/tree/4ac9d8966679c648b62fa10a188179e186b97f24 | finger snaps of the music; stomps in `hurt`, `down`, `jump`, `land` |

Licence file of each: `LICENSE` at the top of the repository, the text below (`vsco` carries it without the first paragraph of
notices). Each was read in the copy that came with the download.

## Single recordings of Freesound

They were taken out of the data set FSD50K (Fonseca and others, Universitat Pompeu Fabra), from the copy at
https://huggingface.co/datasets/Fhrozen/FSD50k/tree/ccf1acaff12f3f4a4c10052dddafbb6d22152c9b (folders `clips/dev` and `clips/eval`).
The data set as a collection is under CC BY 4.0, and its licence adds that nobody has to comply with it for material in the public
domain. Every clip has its own licence, which stands in the data set's `dev_clips_info_FSD50K.json` and `eval_clips_info_FSD50K.json`;
only clips given there as http://creativecommons.org/publicdomain/zero/1.0/ are used. A clip's page is
`https://freesound.org/s/<number>`. `fetch.py` reads this table.

| number | part | title | by | used for |
| --- | --- | --- | --- | --- |
| 16584 | dev | violentBoilingLoop.aif | tedthetrumpet | teapot_loop |
| 24800 | dev | timp_superball_mallet_3.flac | spt3125 | turn |
| 35835 | eval | bekersdraai03 copy.aif | anysounds | turn, smash |
| 104000 | dev | Wood_Knocks_3.aif | RutgerMuller | rise, barrel |
| 104001 | dev | Wood_Knocks_4.aif | RutgerMuller | crate |
| 171248 | dev | KettleBoiling | Oddworld | teapot_loop |
| 172000 | eval | glass2.wav | drewkelly | pulse_hit, landed, crack, smash, teapot_smash, urn_step, urn_slam, urn_crack, urn_smash, shards |
| 174637 | eval | Spilling Water On The Floor | altfuture | teapot_smash |
| 194682 | dev | BreakingVase04.wav | kingsrow | pulse_hit, crack, smash, teapot_smash, urn_crack, urn_smash |
| 194683 | dev | BreakingVase03.wav | kingsrow | pulse_hit, smash, teapot_smash, urn_smash |
| 194684 | dev | BreakingVase02.wav | kingsrow | pulse_hit, strike, crack, smash, teapot_smash, urn_crack, urn_smash |
| 194685 | dev | BreakingVase01.wav | kingsrow | crack, smash, urn_crack, urn_smash |
| 195955 | eval | bucket_splash.mp3 | minian89 | teapot_smash |
| 203379 | dev | glass_shard_bounce.ogg | C_Rogers | pulse_hit, crack, smash, teapot_smash, urn_smash, shards |
| 203380 | dev | glass_shard_bounce_3.ogg | C_Rogers | smash, urn_smash |
| 204185 | eval | breaking_glass1.wav | reg7783 | pulse_hit, orb_burst, smash, teapot_smash, urn_smash, shards |
| 206171 | eval | TeaCup44.wav | ahill86 | turn, landed, room_loop, crate, music |
| 209576 | dev | Baste Gurgle | Zott820 | spit |
| 233606 | dev | Breaking Glass #2.wav | Agaxly | urn_smash |
| 233607 | dev | Breaking Glass #1.wav | Agaxly | smash, teapot_smash |
| 265017 | dev | Tea kettle boiling whistling.wav | sethlind | whistle |
| 268586 | dev | BlownBottle.mp3 | xspackets | tumble |
| 273466 | dev | Big door creak.wav | jemburyturner | turn |
| 275293 | dev | Didg Howl 1.wav | dylanbigdaddy | urn_roar |
| 275295 | dev | Didg Howl 3.wav | dylanbigdaddy | urn_roar |
| 316682 | dev | sparkler_fuse_nm.wav | theneedle.tv | fuse_loop |
| 319206 | dev | Dry Grass Crunch.wav | worthahep88 | rise |
| 322405 | dev | Stacking Plates 02.wav | Glitchedtones | turn, landed, strike, urn_step, urn_roar, urn_slam, urn_smash, crate |
| 325253 | dev | Ding 3 | Adam_N | orb, charged, room_loop |
| 325254 | dev | Ding 2 | Adam_N | pulse_hit, draw, teapot_smash |
| 325255 | dev | Ding 1 | Adam_N | pulse, orb_ready, turn |
| 325666 | dev | Sammy's Best - Single Shot 1 | sloppyjoe24 | firework |
| 334674 | dev | Intense Sizzling 2 | Yoyodaman234 | scald |
| 336011 | dev | Sharp Explosion 4 (of 5) | Rudmer_Rotteveel | firework |
| 339675 | eval | casserole plate down x3.wav | jeremjuru | urn_step |
| 344433 | dev | Wrapping Paper Rustle | Eipeiknip | rise |
| 349264 | dev | Clatter wood_03.wav | Adam_N | crate |
| 349266 | dev | Clatter wood_01.wav | Adam_N | crate |
| 349270 | dev | Clatter wood_05.wav | Adam_N | landed |
| 349272 | dev | Clatter wood_09.wav | Adam_N | crate |
| 349797 | dev | Fireworks27.wav | kingsrow | firework |
| 349804 | dev | Fireworks06.wav | kingsrow | firework |
| 361030 | dev | splat2.ogg | gprosser | orb_burst, scald |
| 377044 | dev | Placing plate on plates | 13GPanska_Kovanda_Milan | turn, room_loop, urn_step, urn_slam, urn_smash |
| 378867 | dev | 20170101 Big Wine Bottle on Ceramic Floor 14 | kijjaz | landed |
| 389170 | eval | Fabric Flap.wav | akennedybrewer | draw, down, jump, land |
| 389690 | dev | Small Knife Whoosh.wav | meggiepie | strike |
| 390340 | eval | Teapot Lid Large 170428_1477.wav | megashroom | turn, room_loop, step, rise, teapot_smash, urn_roar, urn_smash, won, music |
| 390342 | eval | Teapot Lid Small 170428_1476.wav | megashroom | orb, orb_ready, draw, turn, landed, step, windup, tumble, smash, teapot_loop, whistle, teapot_smash, urn_smash, won, music |
| 391496 | eval | Two Saucers 170504_1507.wav | megashroom | pulse_hit, turn, landed, room_loop, step, strike, tumble, crack, smash, urn_slam, urn_crack, urn_smash, crate, shards, down, land, lost, music |
| 395265 | dev | Sword Movement Single 2 | deleted_user_6479820 | tether_throw, strike |
| 398396 | dev | Knife scrape | Caitlin_100 | windup |
| 402402 | dev | splatter.wav | MattLeschuck | orb_burst, scald |
| 405753 | dev | sizzle4-water-into-hot-pan.wav | davidh4976 | scald, teapot_smash |
| 405754 | dev | sizzle3-water-into-hot-pan.wav | davidh4976 | teapot_smash |

## Computed, not recorded

The resonances of all china, air, whistles, bubbles, thuds, the gold thread, the synthetic bass and the running sixteenths, bells, rooms
and echoes: `china.py`, `foes.py`, `guns.py`, `players.py`, `things.py`, `sound.py`.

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
