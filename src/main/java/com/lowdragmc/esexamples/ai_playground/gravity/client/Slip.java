package com.lowdragmc.esexamples.ai_playground.gravity.client;

import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.box;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.label;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.say;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.show;

import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The delivery slip at the end of a game: what was broken, for how much, and a stamp for how it went. */
final class Slip {

    /** Ticks from the end of the game to the slip, from one of its lines to the next, and to the stamp. */
    private static final int AFTER = 34;
    private static final int LINE = 4;
    private static final int STAMP = AFTER + 9 * LINE;

    private static final String[] LINES = {"points", "kills", "fallen", "longest", "turns", "time", "best"};

    private final UIElement[] rows = new UIElement[LINES.length];
    private final Label[] values = new Label[LINES.length];
    private final Label stamped = label("stamped big");
    private final UIElement stamp = box("stamp", stamped);
    private final Label record = label("record big", say("slip.record"));
    private final UIElement paper = box("slip");
    private final UIElement keys = box("slip_keys", key("R", "again"), key("X", "leave"));

    final UIElement root = box("whole centred", paper, keys);

    private int age = -1;
    @Nullable
    private Match.Phase shown;

    Slip() {
        paper.addChildren(
                box("slip_head", label("slip_title big", say("slip.title")), label("slip_number big", say("slip.number"))), box("rule"));
        for (int i = 0; i < LINES.length; i++) {
            values[i] = label("value big");
            rows[i] = box("row row_" + LINES[i], label("what big", say("slip." + LINES[i])), values[i]);
            paper.addChild(rows[i]);
        }
        paper.addChildren(record, stamp);
        show(root, false);
    }

    private static UIElement key(String cap, String does) {
        return box("slip_key", box("key", label("key_text", Component.literal(cap))), label("key_does big", say("slip." + does)));
    }

    /** @param over the room whose game is over, null while none is */
    void refresh(@Nullable ArenaComponent over) {
        Match.Phase now = over == null ? null : over.phase();
        if (now != shown) {
            shown = now;
            age = -1;
        }
        if (over == null) {
            show(root, false);
            return;
        }
        age++;
        if (age == 0) {
            fill(over);
        }
        if (!show(root, age >= AFTER)) {
            return;
        }
        for (int i = 0; i < rows.length; i++) {
            boolean before = !rows[i].hasClass("hidden");
            if (show(rows[i], age >= AFTER + (i + 1) * LINE) && !before) {
                Effects.tell("count", 0.3f, 1.5f);
            }
        }
        if (age == STAMP) {
            show(stamp, true);
            Paper.stamp(stamp, -11f, 0.2f);
        }
        if (age == STAMP + 4) {
            Effects.tell("land", 1f);
            Paper.pop(paper, 1.02f, 0.18f);
        }
        if (age == STAMP + 12 && over.points() > 0 && over.points() >= over.best()) {
            show(record, true);
            Paper.pop(record, 1.6f, 0.3f);
        }
    }

    private void fill(ArenaComponent over) {
        boolean won = over.phase() == Match.Phase.WON;
        String[] texts = {
            Paper.points(over.points()), "" + over.kills(), "" + over.fallen(), "" + over.longest(), "" + over.turns(),
            Paper.clock(over.seconds()), Paper.points(over.best())
        };
        for (int i = 0; i < rows.length; i++) {
            values[i].setValue(Component.literal(texts[i]));
            show(rows[i], false);
        }
        stamped.setValue(say(won ? "slip.won" : "slip.lost"));
        String ink = won ? "#e01e7a4a" : "#e0c8301e";
        stamped.lss("text-color", ink);
        Paper.paint(stamp, "stamp", won ? 0xE01E7A4A : 0xE0C8301E);
        show(stamp, false);
        show(record, false);
    }

    static final String STYLE = """
            .slip { width: 190; height: 198; padding-horizontal: 18; padding-top: 14;
                background: sprite(es_examples_gravity:textures/gui/slip.png, 0,0,128,128, 24,24,24,24, #ffffff); }
            .slip label, .slip text { text-color: #3a2a20; }
            .slip_head { width: 100%; flex-direction: row; align-items: flex-end; justify-content: space-between; }
            .slip .slip_title { adaptive-width: true; height: 18; font-size: 15; text-color: #c8301e; }
            .slip_number { adaptive-width: true; height: 11; font-size: 9; }
            .rule { width: 100%; height: 1; margin-vertical: 3; background: rect(#a0c8301e); }
            .row { width: 100%; height: 13; flex-direction: row; justify-content: space-between; align-items: center; }
            .what { adaptive-width: true; font-size: 9; }
            .value { width: 70; font-size: 10; horizontal-align: right; }
            .row_points { height: 19; }
            .row_points .value { font-size: 16; height: 18; }
            .row_fallen .what { font-size: 8; padding-left: 8; }
            .row_best { margin-top: 2; }
            .stamp { position: absolute; right: 9; bottom: 12; width: 104; height: 45; align-items: center; justify-content: center; }
            .stamped { width: 100%; height: 24; horizontal-align: center; font-size: 16; }
            .slip .record { position: absolute; left: 18; bottom: 27; width: 60; height: 14; horizontal-align: left; font-size: 11; text-color: #c8301e; }
            .slip_keys { flex-direction: row; gap-all: 16; margin-top: 6; padding-horizontal: 10; height: 17; align-items: center;
                background: sdf(#c00d1430, 5); }
            .slip_key { flex-direction: row; align-items: center; gap-all: 4; }
            .key_does { adaptive-width: true; font-size: 9; }
            """;
}
