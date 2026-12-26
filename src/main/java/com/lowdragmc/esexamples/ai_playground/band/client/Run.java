package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.esexamples.ai_playground.band.rules.Grade;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge.Event;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge.What;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** This player's own way through a song: which keys are down, what they hit, and what of it the server has not been told yet. */
final class Run {

    /** Every how many ticks the server is told. */
    private static final int REPORTS = 4;

    static final int OFFS = 13;

    final Song song;
    final Level level;
    final List<Note> notes;
    final Judge judge;
    final Tally tally = new Tally();
    /** The points of a run without a fault. */
    final int most;
    private final boolean[] down = new boolean[Note.LANES];
    /** Since the last report: perfect, good, ok, missed and stray. */
    private final int[] since = new int[5];
    private final Consumer<Event> shows;
    private final Consumer<List<Integer>> tells;
    /** How many hits were how late: by hundredths of a second, those on time in the middle. */
    final int[] offs = new int[2 * OFFS + 1];
    private double late;
    private double last = Double.NaN;
    private int ticks;

    Run(Song song, Level level, Consumer<Event> shows, Consumer<List<Integer>> tells) {
        this.song = song;
        this.level = level;
        this.shows = shows;
        this.tells = tells;
        notes = song.chart(level);
        judge = new Judge(notes);
        most = Tally.most(notes);
    }

    boolean isDown(int lane) {
        return down[lane];
    }

    void press(int lane, double time) {
        if (down[lane]) {
            return;
        }
        down[lane] = true;
        // before the first note and after the last nobody minds what one tries
        if (time < notes.getFirst().at() - 2 || time > notes.getLast().end() + 1) {
            shows.accept(new Event(What.STRAY, lane, -1, null, 0f));
            return;
        }
        came(judge.press(lane, (float) time));
    }

    void release(int lane, double time) {
        if (!down[lane]) {
            return;
        }
        down[lane] = false;
        Event event = judge.release(lane, (float) time);
        if (event != null) {
            came(event);
        }
    }

    /** Lets out the great croak, if it is ready. */
    boolean croak() {
        return tally.croak();
    }

    void frame(double time) {
        if (!Double.isNaN(last) && time > last) {
            int holds = 0;
            for (int lane = 0; lane < Note.LANES; lane++) {
                holds += judge.held(lane) >= 0 ? 1 : 0;
            }
            tally.advance((float) (time - last), holds);
        }
        last = time;
        judge.advance((float) time).forEach(this::came);
    }

    void tick() {
        if (++ticks % REPORTS == 0) {
            report();
        }
    }

    void report() {
        tells.accept(List.of(since[0], since[1], since[2], since[3], since[4], tally.score(), tally.row(), tally.longest()));
        Arrays.fill(since, 0);
    }

    private void came(Event event) {
        switch (event.what()) {
            case HIT -> {
                Grade grade = event.grade();
                tally.hit(grade);
                since[grade.ordinal()]++;
                late += event.off();
                offs[OFFS + Math.clamp(Math.round(event.off() * 100), -OFFS, OFFS)]++;
            }
            case MISSED -> {
                tally.miss();
                since[3]++;
            }
            case STRAY -> {
                tally.stray(level.stray > 0f);
                since[4]++;
            }
            case DROPPED -> tally.drop();
            case KEPT -> {}
        }
        shows.accept(event);
    }

    /** By how many milliseconds this player is late on the whole, or early below 0. */
    int late() {
        return tally.hits() == 0 ? 0 : (int) Math.round(1000 * late / tally.hits());
    }

    /** The first note not over yet, or the last. */
    Note next() {
        return notes.get(Math.min(judge.first(), notes.size() - 1));
    }
}
