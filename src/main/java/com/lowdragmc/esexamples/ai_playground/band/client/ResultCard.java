package com.lowdragmc.esexamples.ai_playground.band.client;

import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.button;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.picture;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.say;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.show;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.toggle;

import com.lowdragmc.esexamples.ai_playground.band.Player;
import com.lowdragmc.esexamples.ai_playground.band.Songs;
import com.lowdragmc.esexamples.ai_playground.band.rules.Grade;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** How it went: the stars one after another, what was hit and how well in time, and what one may do next. */
final class ResultCard {

    /** When the first star is given after the paper has come, and how long it is to the next, in ticks. */
    private static final int FIRST = 14;
    private static final int NEXT = 8;
    /** For how long the points are counted up. */
    private static final int COUNTING = 50;
    /** One is told of a mean delay from so many milliseconds and so many hits on. */
    private static final int WORTH = 12;
    private static final int ENOUGH = 20;

    private final BandStage stage;
    private final Label verdict = label("verdict big");
    private final Label song = label("result_song");
    private final UIElement stars = box("stars result_stars");
    private final Label score = label("result_score big");
    private final Label best = label("result_best");
    private final UIElement counts = box("counts");
    private final UIElement bars = box("bars");
    private final Label timing = label("timing");
    private final Button corrects = button("corrects", this::correct);
    private final UIElement others = box("result_others");
    private final Button again = button("again", this::again);
    @Nullable
    private Run run;
    private int given;
    private int earned;

    final UIElement root = box("results");

    ResultCard(BandStage stage, Runnable closes) {
        this.stage = stage;
        again.addClass("main");
        root.addChild(box("result_card",
                verdict, song, stars, score, best, counts,
                box("timings", box("scale", bars, box("zero")), timing, corrects),
                others,
                box("choice", again, button("songs", stage::forget), button("leave", closes))));
    }

    private void again() {
        Run now = run;
        if (now != null && stage.stage().canStart()) {
            stage.forget();
            stage.start(Songs.IDS.indexOf(now.song.id()), now.level);
        }
    }

    private void correct() {
        if (run != null) {
            Settings.late(Settings.late() + run.late());
            show(corrects, false);
            timing.setValue(say("corrected", (Settings.late() > 0 ? "+" : "") + Settings.late()));
            stage.effects().tell("ui_pick", 0.6f);
        }
    }

    void refresh(boolean shown) {
        Run now = stage.done();
        if (!shown || now == null) {
            run = null;
            return;
        }
        if (now != run) {
            run = now;
            write(now);
            given = 0;
            root.getChildren().getFirst().animation(animation -> animation.duration(0.35f)
                    .ease(com.lowdragmc.lowdraglib2.math.interpolate.Eases.QUAD_OUT)
                    .style(com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry.OPACITY,
                            it.unimi.dsi.fastutil.floats.FloatObjectPair.of(0f, 0f), it.unimi.dsi.fastutil.floats.FloatObjectPair.of(1f, 1f))
                    .start());
        }
        toggle(again, "off", !stage.stage().canStart());
        given++;
        if (given <= COUNTING) {
            float t = given / (float) COUNTING;
            score.setValue(Parts.points(Math.round(now.tally.score() * t * (2 - t))));
        }
        int star = given - FIRST;
        if (star >= 0 && star % NEXT == 0 && star / NEXT < earned) {
            UIElement next = stars.getChildren().get(star / NEXT);
            Parts.paint(next, "star");
            Parts.pop(next, 2.4f, 0.5f);
            stage.effects().tell("star", 0.9f, 0.85f + 0.09f * star / NEXT);
        }
        if (given == FIRST + NEXT * Math.max(earned, 1) + 4) {
            verdict.setValue(say(stage.isBooed() ? "verdict.booed" : "verdict." + earned));
            Parts.pop(verdict, 1.7f, 0.4f);
            show(best, best.hasClass("news"));
            if (best.hasClass("news")) {
                Parts.pop(best, 1.6f, 0.4f);
            }
            stage.effects().tell(earned >= 3 && !stage.isBooed() ? "combo" : "miss", 0.6f, earned >= 3 ? 1.2f : 0.8f);
        }
    }

    private void write(Run now) {
        Tally tally = now.tally;
        int number = Songs.IDS.indexOf(now.song.id());
        earned = Tally.stars(tally.score(), now.most);
        verdict.setValue(Component.empty());
        song.setValue(say("result_song", Parts.song(number), Parts.level(now.level)));
        stars.clearAllChildren();
        for (int i = 0; i < Parts.STARS; i++) {
            stars.addChild(picture("star_empty", "star"));
        }
        score.setValue(Parts.number(0));
        best.setValue(say("new_best"));
        toggle(best, "news", tally.score() > stage.before() && tally.score() > 0);
        show(best, false);
        counts.clearAllChildren();
        for (Grade grade : Grade.values()) {
            counts.addChild(count("is_" + grade.id(), say("grade." + grade.id()), tally.count(grade)));
        }
        counts.addChildren(count("is_missed", say("grade.missed"), tally.missed()), count("", say("longest"), tally.longest()));
        bars.clearAllChildren();
        int most = 1;
        for (int many : now.offs) {
            most = Math.max(most, many);
        }
        for (int i = 0; i < now.offs.length; i++) {
            float off = Math.abs(i - Run.OFFS) / 100f;
            UIElement bar = box("bar_ " + (Grade.of(off) == null ? "is_ok" : "in_" + Grade.of(off).id()));
            float high = now.offs[i] == 0 ? 3 : 8 + 92f * now.offs[i] / most;
            bar.layout(layout -> layout.heightPercent(high));
            bars.addChild(bar);
        }
        int late = now.late();
        boolean tells = tally.hits() >= ENOUGH && Math.abs(late) >= WORTH;
        timing.setValue(tally.hits() == 0 ? Component.empty() : !tells ? say("in_time") : say(late > 0 ? "late_by" : "early_by", Math.abs(late)));
        show(corrects, tells);
        others.clearAllChildren();
        List<Player> all = stage.stage().players().stream().sorted(Comparator.comparingInt(Player::score).reversed()).toList();
        toggle(root, "many", all.size() > 1);
        if (all.size() > 1) {
            int place = 1;
            for (Player each : all) {
                boolean me = each.id().equals(BandStage.self().getUUID());
                UIElement line = box("other_row", label("place big", Parts.number(place++)), label("other_name", Component.literal(each.name())),
                        Parts.stars("tiny", Parts.stars(each.score(), number, each.level())),
                        label("other_score big", Parts.points(me ? tally.score() : each.score())));
                toggle(line, "me", me);
                others.addChild(line);
            }
        }
    }

    private static UIElement count(String classes, Component what, int many) {
        Label value = label("count_value big", Parts.number(many));
        if (!classes.isEmpty()) {
            value.addClass(classes);
        }
        return box("count_box", value, label("count_name", what));
    }

    static final String LSS = """
            .results { position: absolute; right: 0; top: 0; height: 100%; padding-right: 14; justify-content: center; }
            .result_card { width: 218; background: sdf(#e81c1420, 8, 1.5, #ff8a5a34); padding-all: 9; gap-all: 3; align-items: center; }
            .verdict { width: 100%; height: 18; font-size: 16; horizontal-align: center; text-color: #ffc43d; text-shadow: true; }
            .result_song { width: 100%; horizontal-align: center; }
            .result_stars { height: 26; gap-all: 3; }
            .result_stars .star { width: 26; height: 26; }
            .result_score { width: 100%; font-size: 20; height: 21; horizontal-align: center; }
            .result_best { width: 100%; font-size: 8; height: 9; horizontal-align: center; text-color: #9fe86a; }
            .counts { flex-direction: row; justify-content: center; gap-all: 2; width: 100%; }
            .count_box { width: 38; align-items: center; background: sdf(#6014121a, 3); padding-all: 2; }
            .count_value { width: 100%; font-size: 11; height: 12; horizontal-align: center; }
            .count_name { width: 100%; font-size: 6; height: 7; horizontal-align: center; }
            .timings { width: 100%; align-items: center; gap-all: 2; }
            .scale { width: 164; height: 22; background: sdf(#6014121a, 3); padding-all: 1; }
            .bars { flex-direction: row; align-items: flex-end; width: 100%; height: 100%; gap-all: 1; }
            .bar_ { flex: 1; background: rect(#ff6a88a0); }
            .bar_.in_perfect { background: rect(#ffffe27a); }
            .bar_.in_good { background: rect(#ff9fe86a); }
            .bar_.in_ok { background: rect(#ffa8d0e8); }
            .zero { position: absolute; left: 81.5; top: 0; width: 1; height: 100%; background: rect(#a0f6e8c3); }
            .timing { width: 100%; font-size: 7; height: 9; horizontal-align: center; }
            #corrects { height: 13; }
            #corrects text { font-size: 7; }
            .many .result_stars { height: 18; } .many .result_stars .star { width: 18; height: 18; } .many .scale { height: 14; }
            .tight .result_card { gap-all: 1; padding-all: 6; }
            .result_others { width: 100%; gap-all: 1; }
            .place { width: 10; font-size: 7; height: 11; }
            .tiny { margin-right: 4; }
            .tiny .star { width: 7; height: 7; }
            .other_row.me { background: sdf(#80b06a1c, 3); }
            """;
}
