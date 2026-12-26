package com.lowdragmc.esexamples.ai_playground.band.client;

import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.picture;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.say;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.show;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.toggle;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.esexamples.ai_playground.band.Player;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.rules.Judge.What;
import com.lowdragmc.esexamples.ai_playground.band.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** All that is written over the picture while one plays: the points, the row, the great croak, the crowd's mood and the words at the strings. */
final class ShowHud {

    private static final int PIPS = 10;
    /** For how long before the first beat one counts, in beats. */
    private static final int COUNTS = 4;
    /** From the outer strings to what stands beside them, as a part of the picture's height. */
    private static final double BESIDE = 0.21;

    private final BandStage stage;

    private final Label score = label("score big");
    private final UIElement[] stars = new UIElement[Parts.STARS];
    private final UIElement toStar = box("fill gold");
    private final UIElement corner = box("corner", score);

    private final Label title = label("song_title");
    private final UIElement snail = picture("snail", "marker");
    private final UIElement gone = box("gone");
    private final UIElement track = box("track", gone);
    private final Label part = label("part big");

    private final UIElement face = picture("mood2", "face");
    private final UIElement mood = box("fill");
    private final UIElement others = box("others");

    private final Label times = label("times big");
    private final UIElement[] pips = new UIElement[PIPS];
    private final Label row = label("row_count big");
    private final UIElement leaf = box("leaf", picture("leaf", "leaf_picture"));
    private final UIElement throat = picture("throat", "throat");
    private final Label ready = label("ready big");
    private final UIElement frog = box("frog", throat, picture("frog", "frog_picture"), ready);

    private final UIElement[] caps = new UIElement[Note.LANES];
    private final Label[] words = new Label[Note.LANES];
    private final Label count = label("count big");
    private final Label warns = label("warns");
    private final Label hint = label("hint");
    private final UIElement croaking = edge(0xFF50FF60);
    private final UIElement angry = edge(0xFFE02010);

    private int shownScore = -1;
    private int shownStars = -1;
    private int shownRow = -1;
    private int shownTimes = -1;
    private int shownPips = -1;
    private int shownMood = -1;
    private int shownFace = -1;
    private int shownThroat = -1;
    private int counted;
    private String shownOthers = "";
    private Song of;
    private Song.Section at;
    private BandStage.Said said;
    private double[] placed = new double[0];

    final UIElement root = box("show");

    ShowHud(BandStage stage) {
        this.stage = stage;
        UIElement given = box("stars");
        for (int i = 0; i < stars.length; i++) {
            stars[i] = picture("star_empty", "star");
            given.addChild(stars[i]);
        }
        corner.addChildren(given, box("bar", toStar));
        leaf.addChild(times);
        for (int i = 0; i < PIPS; i++) {
            pips[i] = picture("pip_empty", "pip");
            // half a wreath over the leaf, from the left to the right
            double turn = Math.PI * (1.08 + 0.84 * i / (PIPS - 1.0));
            float x = 25.5f + 28.5f * (float) Math.cos(turn);
            float y = 25.5f + 28.5f * (float) Math.sin(turn);
            pips[i].layout(layout -> layout.left(x).top(y));
            leaf.addChild(pips[i]);
        }
        leaf.addChild(row);
        ready.setValue(MenuCard.cap(BandKeys.CROAK).getChildren().getFirst() instanceof Label name ? name.getValue() : Component.empty());
        root.addChildren(croaking, angry, corner,
                box("middle", title, box("line", track, snail), part),
                box("right", box("mood_row", face, box("bar mood_bar", mood)), others),
                leaf, frog, count, warns, hint);
        for (int lane = 0; lane < Note.LANES; lane++) {
            caps[lane] = MenuCard.cap(BandKeys.LANES.get(lane));
            caps[lane].addClasses("lane_cap", "lane" + lane);
            words[lane] = label("word big");
            root.addChildren(caps[lane], words[lane]);
        }
    }

    /** Light of one colour about the picture's edge. */
    private static UIElement edge(int colour) {
        UIElement edge = box("edge");
        edge.style(style -> style.backgroundTexture(Parts.picture("edge").setColor(colour)));
        return edge;
    }

    /** @param leaves whether the player has asked once to go */
    void refresh(boolean shown, boolean leaves) {
        Run run = stage.run();
        if (!shown) {
            return;
        }
        boolean plays = run != null;
        for (UIElement each : new UIElement[] {corner, leaf, frog}) {
            show(each, plays);
        }
        show(hint, plays && stage.time() < -1.5);
        show(warns, leaves || plays && run.level.boos && stage.mood() < Mood.GRUMBLES && stage.stage().phase() == Phase.PLAYING);
        warns.setValue(say(leaves ? "leaves" : "grumbles"));
        toggle(warns, "asks", leaves);
        boolean croaks = plays && run.tally.isCroaking();
        toggle(croaking, "lit", croaks);
        toggle(angry, "lit", !croaks && plays && run.level.boos && stage.mood() < Mood.GRUMBLES);
        places(plays);
        along();
        moods();
        if (!plays) {
            count.setValue(Component.empty());
            return;
        }
        counts(run);
        points(run);
        says();
    }

    /** What belongs to the strings goes where the camera shows them. */
    private void places(boolean plays) {
        boolean seen = plays && stage.camera().shot() == BandCamera.Shot.PLAYS;
        double[] to = new double[2 * Note.LANES];
        for (int lane = 0; lane < Note.LANES && seen; lane++) {
            double[] at = GameSelection.toPicture(stage.target(lane));
            if (at == null) {
                seen = false;
            } else {
                to[2 * lane] = at[0];
                to[2 * lane + 1] = at[1];
            }
        }
        for (int lane = 0; lane < Note.LANES; lane++) {
            show(caps[lane], seen);
            show(words[lane], seen);
        }
        toggle(leaf, "away", !seen);
        toggle(frog, "away", !seen);
        if (!seen) {
            return;
        }
        double wide = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        double high = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        double moved = placed.length == 0 ? high : 0;
        for (int i = 0; i < placed.length; i++) {
            moved = Math.max(moved, Math.abs(placed[i] - to[i]) * high);
        }
        // the camera breathes: that is not followed
        if (moved < 2.5) {
            return;
        }
        placed = to;
        for (int lane = 0; lane < Note.LANES; lane++) {
            put(caps[lane], to[2 * lane] * wide - 14, to[2 * lane + 1] * high + 0.062 * high);
            put(words[lane], to[2 * lane] * wide - 40, to[2 * lane + 1] * high + 0.026 * high);
        }
        put(leaf, to[0] * wide - BESIDE * high - 30, to[1] * high - 48);
        put(frog, to[2 * Note.LANES - 2] * wide + BESIDE * high - 32, to[1] * high - 40);
    }

    private static void put(UIElement element, double left, double top) {
        element.layout(layout -> layout.left((float) left).top((float) top));
    }

    /** Where in the song one is. */
    private void along() {
        Song song = stage.stage().song();
        if (song != of) {
            of = song;
            at = null;
            title.setValue(Parts.song(stage.stage().songNumber()));
            track.clearAllChildren();
            track.addChild(gone);
            for (Song.Section each : song.parts()) {
                UIElement mark = box("mark" + (each.energy() > 0.8f ? " loud" : ""));
                mark.layout(layout -> layout.leftPercent(100 * each.at() / song.length()));
                track.addChild(mark);
            }
        }
        float time = (float) Math.clamp(stage.time(), 0, song.length());
        float share = 100 * time / song.length();
        snail.layout(layout -> layout.leftPercent(share));
        gone.layout(layout -> layout.widthPercent(share));
        Song.Section now = stage.time() < 0 || stage.stage().phase() != Phase.PLAYING ? null : song.partAt(time);
        if (now != at) {
            // two parts of one name in a row are one to who listens
            boolean new_ = now != null && (at == null || !at.name().equals(now.name()));
            at = now;
            if (new_) {
                part.setValue(say("part." + now.name()));
                Parts.flash(part, 1.6f);
            }
        }
    }

    private void moods() {
        float now = stage.mood();
        int which = now < Mood.GRUMBLES ? 0 : now < 0.45f ? 1 : now < Mood.RAVES ? 2 : 3;
        if (which != shownFace) {
            if (shownFace >= 0) {
                Parts.pop(face, which > shownFace ? 1.5f : 0.7f, 0.4f);
            }
            shownFace = which;
            Parts.paint(face, "mood" + which);
            for (int i = 0; i < 4; i++) {
                toggle(mood, "mood" + i, i == which);
            }
        }
        int percent = Math.round(100 * now);
        if (percent != shownMood) {
            shownMood = percent;
            mood.layout(layout -> layout.widthPercent(percent));
        }
        Player me = stage.me();
        List<Player> all = new ArrayList<>(stage.stage().players());
        all.removeIf(each -> each == me);
        String text = all.stream().map(each -> each.name() + each.score() / 50 + each.hasLeft()).toList().toString();
        if (!text.equals(shownOthers)) {
            shownOthers = text;
            others.clearAllChildren();
            for (Player each : all) {
                UIElement line = box("other_row", label("other_name", Component.literal(each.name())), label("other_score big", Parts.points(each.score())));
                toggle(line, "off", each.hasLeft());
                others.addChild(line);
            }
        }
    }

    /** One, two, three, four. */
    private void counts(Run run) {
        double left = -stage.time() * run.song.bpm() / 60;
        int now = left > 0 && left <= COUNTS ? (int) Math.ceil(left) : 0;
        if (now != counted) {
            counted = now;
            count.setValue(now == 0 ? say("goes") : Parts.number(now));
            Parts.flash(count, now == 0 ? 0.9f : 60f / run.song.bpm());
            stage.effects().tell("hit" + (now == 0 ? 4 : 1), now == 0 ? 0.4f : 0.55f, now == 0 ? 1.2f : 0.75f);
        }
        if (left > COUNTS) {
            hint.setValue(say("hint." + run.level.id()));
            count.setValue(Component.empty());
        }
    }

    private void points(Run run) {
        Tally tally = run.tally;
        if (tally.score() != shownScore) {
            shownScore = tally.score();
            score.setValue(Parts.points(shownScore));
            int now = Tally.stars(shownScore, run.most);
            for (int i = 0; i < stars.length; i++) {
                if (i < now != i < shownStars || shownStars < 0) {
                    Parts.paint(stars[i], i < now ? "star" : "star_empty");
                    if (i < now) {
                        Parts.pop(stars[i], 2.2f, 0.6f);
                        stage.effects().tell("star", 0.5f, 0.85f + 0.08f * i);
                    }
                }
            }
            shownStars = now;
            float from = now == 0 ? 0 : Tally.needs(now - 1, run.most);
            float to = now == stars.length ? run.most : Tally.needs(now, run.most);
            float share = 100 * Math.clamp((shownScore - from) / Math.max(1f, to - from), 0f, 1f);
            toStar.layout(layout -> layout.widthPercent(share));
        }
        if (tally.times() != shownTimes) {
            boolean more = tally.times() > shownTimes;
            shownTimes = tally.times();
            times.setValue(Component.literal("x" + shownTimes));
            Parts.pop(times, more ? 1.8f : 0.6f, 0.4f);
            for (int i = 1; i <= 8; i++) {
                toggle(times, "times" + i, i == shownTimes);
            }
        }
        int lit = Math.round(tally.toNext() * PIPS);
        if (lit != shownPips) {
            for (int i = 0; i < PIPS; i++) {
                if (i < lit != i < shownPips || shownPips < 0) {
                    Parts.paint(pips[i], i < lit ? "pip" : "pip_empty");
                }
            }
            shownPips = lit;
        }
        if (tally.row() != shownRow) {
            shownRow = tally.row();
            row.setValue(shownRow < 5 ? Component.empty() : say("row", shownRow));
            if (shownRow >= 50 && shownRow % 50 == 0) {
                Parts.pop(row, 2f, 0.5f);
                stage.effects().tell("combo", 0.5f, 1.3f);
            }
        }
        boolean isReady = tally.isReady();
        // it trembles when it is full
        double trembles = isReady ? 4 * Math.sin(stage.beat() * 2 * Math.PI) : tally.isCroaking() ? 6 * Math.sin(stage.beat() * 4 * Math.PI) : 0;
        int full = Math.round(100 * (0.25f + 0.75f * tally.charge()) + (float) trembles);
        if (full != shownThroat) {
            shownThroat = full;
            throat.lss("transform", "scale(" + full / 100f + ")");
        }
        if (isReady && !frog.hasClass("full")) {
            Parts.pop(frog, 1.35f, 0.5f);
            stage.effects().tell("combo", 0.7f, 0.7f);
        }
        toggle(frog, "full", isReady);
        show(ready, isReady);
    }

    /** What came of each key, for a moment under its string. */
    private void says() {
        BandStage.Said now = stage.said();
        if (now == said) {
            return;
        }
        said = now;
        if (now == null || now.event().what() == What.KEPT || now.event().what() == What.STRAY) {
            return;
        }
        Label word = words[now.event().lane()];
        String what = now.event().grade() != null ? now.event().grade().id() : now.event().what().name().toLowerCase(java.util.Locale.ROOT);
        for (String each : List.of("perfect", "good", "ok", "missed", "dropped")) {
            toggle(word, "is_" + each, each.equals(what));
        }
        word.setValue(say("grade." + what));
        Parts.flash(word, 0.5f);
    }

    static final String LSS = """
            .show { position: absolute; left: 0; top: 0; width: 100%; height: 100%; }
            .edge { position: absolute; left: 0; top: 0; width: 100%; height: 100%; opacity: 0; transition: opacity 0.4 quad_out; }
            .edge.lit { opacity: 0.5; }
            .corner { position: absolute; left: 10; top: 8; width: 110; align-items: flex-start; gap-all: 2; }
            .score { font-size: 20; height: 20; adaptive-width: true; text-color: #fff3d8; text-shadow: true; }
            .corner .star { width: 14; height: 14; }
            .bar { width: 74; height: 5; background: sdf(#c014121a, 2.5); padding-all: 1; }
            .fill { height: 100%; background: sdf(#ff9fd356, 1.5); }
            .gold { background: sdf(#ffffc43d, 1.5); }

            .middle { position: absolute; left: 50%; top: 6; width: 190; margin-left: -95; align-items: center; gap-all: 1; }
            .song_title { width: 100%; horizontal-align: center; font-size: 8; text-shadow: true; }
            .line { width: 100%; height: 15; }
            .track { position: absolute; left: 0; right: 0; top: 9; height: 3; background: sdf(#c014121a, 1.5); }
            .gone { height: 100%; background: sdf(#fff0812b, 1.5); }
            .mark { position: absolute; top: -1.5; width: 1.5; height: 6; background: rect(#c0f6e8c3); }
            .mark.loud { background: rect(#ffffc43d); top: -2.5; height: 8; }
            .narrow .corner { width: 84; } .narrow .bar { width: 60; }
            .narrow .middle { width: 116; margin-left: -58; } .narrow .right { width: 92; }
            .marker { position: absolute; top: -1; width: 16; height: 12; margin-left: -10; }
            .part { width: 100%; horizontal-align: center; font-size: 16; height: 18; margin-top: 4; text-color: #ffc43d; text-shadow: true; opacity: 0; }

            .right { position: absolute; right: 10; top: 7; width: 118; align-items: flex-end; gap-all: 3; }
            .mood_row { flex-direction: row; align-items: center; gap-all: 3; }
            .mood_row { width: 100%; justify-content: flex-end; }
            .face { width: 26; height: 26; }
            .mood_bar { height: 7; background: sdf(#c014121a, 3.5); padding-all: 1.5; }
            .fill.mood0 { background: sdf(#ffd63b2c, 2); }
            .fill.mood1 { background: sdf(#fff0812b, 2); }
            .fill.mood2 { background: sdf(#ff9fd356, 2); }
            .fill.mood3 { background: sdf(#ffffc43d, 2); }
            .others { width: 100%; gap-all: 1; }
            .other_row { flex-direction: row; height: 11; background: sdf(#9014121a, 3); padding-horizontal: 4; align-items: center; }
            .other_name { flex: 1; font-size: 7; height: 11; }
            .other_score { adaptive-width: true; font-size: 7; height: 11; text-color: #ffc43d; }

            .leaf { position: absolute; width: 60; height: 72; transition: opacity 0.25 quad_out; }
            .leaf_picture { position: absolute; left: 7; top: 7; width: 46; height: 46; }
            .times { position: absolute; left: 0; top: 21; width: 60; height: 18; font-size: 18; horizontal-align: center; text-shadow: true; }
            .times2 { text-color: #ffe27a; } .times3 { text-color: #ffb03a; } .times4 { text-color: #ff7a3a; }
            .times6 { text-color: #b8ff6a; } .times8 { text-color: #7aff8a; }
            .pip { position: absolute; width: 9; height: 9; }
            .row_count { position: absolute; left: -20; right: -20; top: 57; height: 12; font-size: 9; horizontal-align: center; text-shadow: true; }
            .frog { position: absolute; width: 64; height: 64; transition: opacity 0.25 quad_out; }
            .frog_picture { position: absolute; left: 2; top: 0; width: 60; height: 42; }
            .throat { position: absolute; left: 12; top: 22; width: 40; height: 40; }
            .ready { position: absolute; left: -10; right: -10; top: 52; height: 12; font-size: 10; horizontal-align: center; text-color: #b8ff6a; text-shadow: true; }
            .away { opacity: 0; }

            .lane_cap { position: absolute; width: 28; height: 13; }
            .lane_cap .cap_name { width: 100%; height: 13; font-size: 9; }
            .lane0 { background: sdf(#ff6bffcc, 3, 1, #ff14121a); } .lane1 { background: sdf(#ffff8ab8, 3, 1, #ff14121a); }
            .lane2 { background: sdf(#ffffd257, 3, 1, #ff14121a); } .lane3 { background: sdf(#ffb0a6ff, 3, 1, #ff14121a); }
            .word { position: absolute; width: 80; height: 10; font-size: 9; horizontal-align: center; text-shadow: true; opacity: 0; }
            .is_perfect { text-color: #ffe27a; } .is_good { text-color: #9fe86a; } .is_ok { text-color: #a8d0e8; }
            .is_missed { text-color: #ff6a50; } .is_dropped { text-color: #ff9a70; }
            .count { position: absolute; left: 0; right: 0; top: 40%; height: 50; font-size: 46; horizontal-align: center; text-color: #ffc43d; text-shadow: true; opacity: 0; }
            .hint { position: absolute; left: 50%; bottom: 14; width: 290; margin-left: -145; height: 26; padding-all: 3; background: sdf(#c014121a, 5); horizontal-align: center; vertical-align: center; text-wrap: wrap; font-size: 8; }
            .warns { position: absolute; left: 50%; top: 27%; width: 220; margin-left: -110; height: 16; background: sdf(#d0a3201c, 5); horizontal-align: center; font-size: 9; }
            .warns.asks { background: sdf(#e014121a, 5, 1, #ffffc43d); }
            """;
}
