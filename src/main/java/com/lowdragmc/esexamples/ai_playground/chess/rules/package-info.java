/**
 * Chess without the game around it: the rules, a record of a game being played, and a computer opponent. Nothing here
 * knows of Minecraft, so all of it can be tested on its own and run on any thread.
 *
 * <p>{@link com.lowdragmc.esexamples.ai_playground.chess.rules.Game} is where to start. It is played on with a
 * {@link com.lowdragmc.esexamples.ai_playground.chess.rules.Move} of its current
 * {@link com.lowdragmc.esexamples.ai_playground.chess.rules.Position}, or with the one an
 * {@link com.lowdragmc.esexamples.ai_playground.chess.rules.Opponent} chooses, says how it stands, and is saved as one line of text.
 *
 * <p>The rules are those of FIDE. Draws a player has to ask for, by threefold repetition and after fifty moves, are
 * offered and not made; those that come by themselves end the game.
 */
package com.lowdragmc.esexamples.ai_playground.chess.rules;
