package com.lowdragmc.esexamples.ai_playground.chess.rules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/**
 * The first moves of the common openings, so games start differently and like people's do. Kept by position: a game
 * that reaches one by another order of moves goes on from it all the same.
 */
final class OpeningBook {

    private static final String LINES = """
            Ruy Lopez, Closed: e4 e5 Nf3 Nc6 Bb5 a6 Ba4 Nf6 O-O Be7 Re1 b5 Bb3 d6 c3 O-O
            Ruy Lopez, Berlin: e4 e5 Nf3 Nc6 Bb5 Nf6 O-O Nxe4 d4 Nd6 Bxc6 dxc6 dxe5 Nf5
            Ruy Lopez, Exchange: e4 e5 Nf3 Nc6 Bb5 a6 Bxc6 dxc6 O-O f6 d4 exd4 Nxd4 c5
            Italian, Quiet: e4 e5 Nf3 Nc6 Bc4 Bc5 c3 Nf6 d3 d6 O-O O-O
            Italian, Two Knights: e4 e5 Nf3 Nc6 Bc4 Nf6 d3 Be7 O-O O-O Re1 d6
            Evans Gambit: e4 e5 Nf3 Nc6 Bc4 Bc5 b4 Bxb4 c3 Ba5 d4 exd4 O-O Nge7
            Scotch: e4 e5 Nf3 Nc6 d4 exd4 Nxd4 Nf6 Nxc6 bxc6 e5 Qe7 Qe2 Nd5
            Four Knights: e4 e5 Nf3 Nc6 Nc3 Nf6 Bb5 Bb4 O-O O-O d3 d6
            Petrov: e4 e5 Nf3 Nf6 Nxe5 d6 Nf3 Nxe4 d4 d5 Bd3 Nc6 O-O Be7
            Vienna: e4 e5 Nc3 Nf6 f4 d5 fxe5 Nxe4 Nf3 Be7
            King's Gambit: e4 e5 f4 exf4 Nf3 g5 h4 g4 Ne5 Nf6
            Philidor: e4 e5 Nf3 d6 d4 Nf6 Nc3 Nbd7 Bc4 Be7 O-O O-O
            Sicilian, Najdorf: e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6 Be3 e5 Nb3 Be6 f3 Be7
            Sicilian, Dragon: e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 g6 Be3 Bg7 f3 O-O Qd2 Nc6
            Sicilian, Classical: e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 Nc6 Bg5 e6 Qd2 a6 O-O-O Bd7
            Sicilian, Sveshnikov: e4 c5 Nf3 Nc6 d4 cxd4 Nxd4 Nf6 Nc3 e5 Ndb5 d6 Bg5 a6 Na3 b5
            Sicilian, Taimanov: e4 c5 Nf3 e6 d4 cxd4 Nxd4 Nc6 Nc3 Qc7 Be3 a6
            Sicilian, Alapin: e4 c5 c3 Nf6 e5 Nd5 d4 cxd4 Nf3 Nc6
            Sicilian, Closed: e4 c5 Nc3 Nc6 g3 g6 Bg2 Bg7 d3 d6
            French, Winawer: e4 e6 d4 d5 Nc3 Bb4 e5 c5 a3 Bxc3+ bxc3 Ne7
            French, Classical: e4 e6 d4 d5 Nc3 Nf6 Bg5 Be7 e5 Nfd7 Bxe7 Qxe7
            French, Advance: e4 e6 d4 d5 e5 c5 c3 Nc6 Nf3 Qb6
            French, Tarrasch: e4 e6 d4 d5 Nd2 Nf6 e5 Nfd7 Bd3 c5 c3 Nc6
            Caro-Kann, Classical: e4 c6 d4 d5 Nc3 dxe4 Nxe4 Bf5 Ng3 Bg6 h4 h6
            Caro-Kann, Advance: e4 c6 d4 d5 e5 Bf5 Nf3 e6 Be2 c5
            Caro-Kann, Panov: e4 c6 d4 d5 exd5 cxd5 c4 Nf6 Nc3 e6
            Scandinavian: e4 d5 exd5 Qxd5 Nc3 Qa5 d4 Nf6 Nf3 c6
            Pirc: e4 d6 d4 Nf6 Nc3 g6 Nf3 Bg7 Be2 O-O O-O
            Alekhine: e4 Nf6 e5 Nd5 d4 d6 Nf3 Bg4 Be2 e6
            Queen's Gambit Declined: d4 d5 c4 e6 Nc3 Nf6 Bg5 Be7 e3 O-O Nf3 h6 Bh4
            Queen's Gambit Accepted: d4 d5 c4 dxc4 Nf3 Nf6 e3 e6 Bxc4 c5 O-O a6
            Slav: d4 d5 c4 c6 Nf3 Nf6 Nc3 dxc4 a4 Bf5 e3 e6
            Semi-Slav: d4 d5 c4 c6 Nf3 Nf6 Nc3 e6 e3 Nbd7 Bd3 dxc4 Bxc4 b5
            London: d4 d5 Nf3 Nf6 Bf4 e6 e3 Bd6 Bg3 O-O
            King's Indian: d4 Nf6 c4 g6 Nc3 Bg7 e4 d6 Nf3 O-O Be2 e5 O-O Nc6
            Gruenfeld: d4 Nf6 c4 g6 Nc3 d5 cxd5 Nxd5 e4 Nxc3 bxc3 Bg7
            Nimzo-Indian, Rubinstein: d4 Nf6 c4 e6 Nc3 Bb4 e3 O-O Bd3 d5 Nf3 c5 O-O
            Nimzo-Indian, Classical: d4 Nf6 c4 e6 Nc3 Bb4 Qc2 O-O a3 Bxc3+ Qxc3 b6
            Queen's Indian: d4 Nf6 c4 e6 Nf3 b6 g3 Bb7 Bg2 Be7 O-O O-O
            Catalan: d4 Nf6 c4 e6 g3 d5 Bg2 Be7 Nf3 O-O O-O dxc4
            Benoni: d4 Nf6 c4 c5 d5 e6 Nc3 exd5 cxd5 d6 e4 g6
            Dutch: d4 f5 g3 Nf6 Bg2 e6 Nf3 Be7 O-O O-O c4 d6
            English, Four Knights: c4 e5 Nc3 Nf6 Nf3 Nc6 g3 d5 cxd5 Nxd5
            English, Symmetrical: c4 c5 Nf3 Nf6 Nc3 Nc6 g3 g6 Bg2 Bg7
            Reti: Nf3 d5 c4 e6 g3 Nf6 Bg2 Be7
            King's Indian Attack: Nf3 d5 g3 Nf6 Bg2 c6 O-O Bf5 d3 e6
            """;

    static final OpeningBook STANDARD = new OpeningBook(LINES);

    private final int lines;
    /** The moves played on from a position, by its key; a move several lines share is in there as often. */
    private final Map<Long, List<Move>> moves = new HashMap<>();

    /** @param text a line for each opening: its name, a colon and its moves */
    OpeningBook(String text) {
        List<String> openings = text.lines().toList();
        lines = openings.size();
        for (String opening : openings) {
            Position position = Position.START;
            for (String san : opening.substring(opening.indexOf(':') + 1).strip().split(" ")) {
                Move move = position.parseMove(san);
                moves.computeIfAbsent(position.board.key, key -> new ArrayList<>()).add(move);
                position = position.play(move);
            }
        }
    }

    /** A move from this position, the commoner ones more often, or none if no opening passes through it. */
    Optional<Move> pick(Position position, RandomGenerator random) {
        List<Move> known = moves.getOrDefault(position.board.key, List.of());
        return known.isEmpty() ? Optional.empty() : Optional.of(known.get(random.nextInt(known.size())));
    }

    int lines() {
        return lines;
    }
}
