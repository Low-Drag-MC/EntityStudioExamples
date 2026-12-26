package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;

/** What the arcade's interfaces are put together from, and how all of them look: neon on the dark ({@code tools/ai_playground/claw/gui.py}). */
final class Parts {

    static final String KEY = ClawExample.NS + ".ui.";

    private Parts() {}

    static UIElement box(String classes, UIElement... inside) {
        UIElement element = new UIElement();
        element.addClasses(classes.split(" "));
        element.addChildren(inside);
        return element;
    }

    static Label label(String classes) {
        Label label = new Label();
        label.addClasses(classes.split(" "));
        label.setValue(Component.empty());
        return label;
    }

    static Label label(String classes, Component text) {
        return label(classes).setValue(text);
    }

    /** Text that goes on in the next line, in a box as high as it needs. */
    static Label text(String classes) {
        Label label = label(classes);
        label.textStyle(style -> style.textWrap(TextWrap.WRAP).adaptiveHeight(true));
        return label;
    }

    static Component say(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    /**
     * Puts a text into {@code row}, and in it each key as a button of its own. The keys stand in the text where its arguments
     * are; an argument that is no key is written.
     */
    static void line(UIElement row, String key, Object... args) {
        row.clearAllChildren();
        Object[] marks = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            marks[i] = args[i] instanceof Key ? String.valueOf((char) (MARK + i)) : args[i];
        }
        StringBuilder text = new StringBuilder();
        for (char c : say(key, marks).getString().toCharArray()) {
            int number = c - MARK;
            if (number >= 0 && number < args.length) {
                word(row, text);
                Component name = Component.keybind(((Key) args[number]).name());
                row.addChild(box("key", label("key_name", name)));
            } else {
                text.append(c);
            }
        }
        word(row, text);
    }

    private static void word(UIElement row, StringBuilder text) {
        // what is only a colon after a button says nothing there
        String shown = text.toString().replaceFirst("^[:：]\\s*", "").strip();
        if (!shown.isEmpty()) {
            row.addChild(label("word", Component.literal(shown)));
        }
        text.setLength(0);
    }

    /** One of the player's keys, by the name of its binding. */
    record Key(String name) {}

    /** Signs nobody writes with: they keep a place in a text. */
    private static final char MARK = '\uE000';

    static Component number(int number) {
        return Component.literal(Integer.toString(number));
    }

    static Component name(ToyKind kind) {
        return Component.translatable(ClawExample.NS + ".toy." + kind.id());
    }

    static Button button(String key, Runnable does) {
        Button button = new Button();
        button.setText(say(key));
        button.setOnClick(event -> does.run());
        button.setId(key);
        return button;
    }

    static SpriteTexture picture(String name) {
        return SpriteTexture.of(ClawExample.NS + ":textures/gui/" + name + ".png");
    }

    static UIElement picture(String name, String classes) {
        UIElement element = box("picture " + classes);
        element.style(style -> style.backgroundTexture(picture(name)));
        return element;
    }

    static void toggle(UIElement element, String name, boolean on) {
        if (element.hasClass(name) != on) {
            if (on) {
                element.addClass(name);
            } else {
                element.removeClass(name);
            }
        }
    }

    /** Shows {@code element} or takes it away, and returns which. An element does not say itself what was asked of it last. */
    static boolean show(UIElement element, boolean on) {
        if (isShown(element) != on) {
            toggle(element, "hidden", !on);
            element.setDisplay(on);
        }
        return on;
    }

    static boolean isShown(UIElement element) {
        return !element.hasClass("hidden");
    }

    /** The coins one has and the eight places of the shelf: on both interfaces the same. */
    static final class Purse {
        final UIElement card = box("purse");
        private final Label coins = label("coins");
        private final Map<ToyKind, UIElement> places = new HashMap<>();
        private int had = -1;

        Purse() {
            card.addChildren(picture("coin", "coin"), coins);
            for (ToyKind kind : ToyTable.kinds()) {
                if (!kind.special()) {
                    UIElement place = box("place", picture("toy_" + kind.id(), "toy"));
                    float left = 74.5f + 19.5f * places.size();
                    place.layout(layout -> layout.left(left));
                    places.put(kind, place);
                    card.addChild(place);
                }
            }
        }

        void show(Round round) {
            if (round.coins() != had) {
                had = round.coins();
                coins.setValue(number(had));
                toggle(card, "poor", had <= 2);
            }
            places.forEach((kind, place) -> toggle(place, "had", round.stands(kind)));
        }
    }

    static final String LSS = """
            text, label { font: es_examples_claw:arcade; text-shadow: false; text-color: #ffeaf6; font-size: 9; height: 11; vertical-align: center; }
            .purse { width: 244; height: 42; background: sprite(es_examples_claw:textures/gui/purse.png); }
            .coin { position: absolute; left: 12; top: 9; width: 24; height: 24; }
            .coins { position: absolute; left: 38; top: 12; font-size: 16; height: 18; width: 28; text-color: #ffdc6e; }
            .poor .coins { text-color: #ff6f5a; }
            .place { position: absolute; top: 11; width: 20; height: 20; }
            .place.had { background: sprite(es_examples_claw:textures/gui/had.png); }
            .toy { position: absolute; left: 1; top: 0.5; width: 18; height: 18; opacity: 0.20; }
            .place.had .toy { opacity: 1; }
            .says_box { width: 340; height: 34; align-items: center; justify-content: center; background: sprite(es_examples_claw:textures/gui/says.png); }
            .says { font-size: 13; height: 16; width: 300; horizontal-align: center; text-color: #ffeeb0; }
            .keys { flex-direction: row; gap-all: 4; align-items: center; justify-content: center; width: 400; height: 26;
                background: sprite(es_examples_claw:textures/gui/under.png); }
            .key { height: 13; padding-horizontal: 4; min-width: 13; align-items: center; justify-content: center; background: sdf(#ff3b2359, 3.5, 0.7, #ffc7aaff); }
            .key_name { adaptive-width: true; font-size: 8; height: 10; text-color: #fff6d8; }
            .word { adaptive-width: true; margin-right: 5; }
            """;
}
