[All examples](../README.md)

# Tests, and making the files again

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
