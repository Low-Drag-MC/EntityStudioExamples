package com.lowdragmc.esexamples.ai_playground.claw.rules;

import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import java.util.List;

/** One round of the arcade: the coins, the shelf, and how it stands. */
public final class Round {
    public static final int COINS = 8;
    public static final int MOST_COINS = 99;
    /** What the change machine gives for a double, on top of what it paid as it was won. */
    public static final int DOUBLE_PAYS = 2;

    public enum State { PLAYING, WON, BROKE }

    private int coins = COINS;
    private int tries;
    private int wins;
    /** A bit for each kind that stands on the shelf. */
    private int shelf;
    /** The most coins one try brought. */
    private int best;
    private State state = State.PLAYING;

    public int coins() {
        return coins;
    }

    public int tries() {
        return tries;
    }

    public int wins() {
        return wins;
    }

    public int shelf() {
        return shelf;
    }

    public int best() {
        return best;
    }

    public State state() {
        return state;
    }

    public void load(int coins, int tries, int wins, int shelf, int best, State state) {
        this.coins = coins;
        this.tries = tries;
        this.wins = wins;
        this.shelf = shelf;
        this.best = best;
        this.state = state;
    }

    public boolean stands(ToyKind kind) {
        return (shelf >> kind.index() & 1) != 0;
    }

    public int standing() {
        return Integer.bitCount(shelf);
    }

    /** All the others stand there: only the Big One is missing. */
    public boolean bigIsDue() {
        return standing() == ToyTable.ON_SHELF - 1 && !stands(ToyTable.big());
    }

    /** Pays for a try. */
    public boolean insert() {
        if (state != State.PLAYING || coins == 0) {
            return false;
        }
        coins--;
        tries++;
        return true;
    }

    /**
     * Something fell through the chute.
     *
     * @param pays the coins that come out for it
     * @param haul all that this try has brought so far
     */
    public void won(int pays, List<ToyKind> haul) {
        wins++;
        best = Math.max(best, haul.stream().mapToInt(ToyKind::value).sum() * (haul.size() > 1 ? 2 : 1));
        pay(pays);
    }

    public void pay(int more) {
        coins = Math.min(MOST_COINS, coins + more);
    }

    /** Puts a prize on its place; false when one stands there or it has none. */
    public boolean place(ToyKind kind) {
        if (kind.special() || stands(kind) || state != State.PLAYING) {
            return false;
        }
        shelf |= 1 << kind.index();
        if (standing() == ToyTable.ON_SHELF) {
            state = State.WON;
        }
        return true;
    }

    /** Feeds a prize to the change machine: only one that stands on the shelf already. Returns what it gives. */
    public int sell(ToyKind kind) {
        if (!stands(kind) || state != State.PLAYING) {
            return 0;
        }
        pay(DOUBLE_PAYS);
        return DOUBLE_PAYS;
    }

    /** The try is over. {@code more}: a prize still lies about that brings coins or fills the shelf. */
    public boolean checkBroke(boolean more) {
        if (state == State.PLAYING && coins == 0 && !more) {
            state = State.BROKE;
            return true;
        }
        return false;
    }
}
