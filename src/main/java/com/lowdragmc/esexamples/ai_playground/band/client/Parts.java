package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.band.Songs;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Tally;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import it.unimi.dsi.fastutil.floats.FloatObjectPair;
import net.minecraft.network.chat.Component;

/** What the band's interfaces are put together from, and how all of them look: lamps on dark wood, and printed paper. */
final class Parts {

    static final String KEY = BandExample.NS + ".ui.";
    static final int STARS = 5;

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

    static Component number(int number) {
        return Component.literal(Integer.toString(number));
    }

    static Component song(int song) {
        return Component.translatable(BandExample.NS + ".song." + Songs.IDS.get(song));
    }

    static Component level(Level level) {
        return say("level." + level.id());
    }

    static Button button(String key, Runnable does) {
        Button button = new Button();
        button.setText(say(key));
        button.setOnClick(event -> does.run());
        button.setId(key);
        return button;
    }

    static SpriteTexture picture(String name) {
        return SpriteTexture.of(BandExample.NS + ":textures/gui/" + name + ".png");
    }

    static UIElement picture(String name, String classes) {
        UIElement element = box("picture " + classes);
        paint(element, name);
        return element;
    }

    static void paint(UIElement element, String name) {
        element.style(style -> style.backgroundTexture(picture(name)));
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

    /** Grown at once by {@code much}, and back within {@code seconds}. */
    static void pop(UIElement element, float much, float seconds) {
        element.animation(animation -> animation.duration(seconds).ease(Eases.QUAD_OUT)
                .style(PropertyRegistry.TRANSFORM_2D,
                        FloatObjectPair.of(0f, Transform2D.identity().scale(much)),
                        FloatObjectPair.of(1f, Transform2D.identity()))
                .start());
    }

    /** There at once, a little too large, and gone again within {@code seconds}. */
    static void flash(UIElement element, float seconds) {
        element.animation(animation -> animation.duration(seconds).ease(Eases.LINEAR)
                .style(PropertyRegistry.OPACITY,
                        FloatObjectPair.of(0f, 1f), FloatObjectPair.of(0.6f, 1f), FloatObjectPair.of(1f, 0f))
                .style(PropertyRegistry.TRANSFORM_2D,
                        FloatObjectPair.of(0f, Transform2D.identity().scale(1.55f)),
                        FloatObjectPair.of(0.22f, Transform2D.identity()),
                        FloatObjectPair.of(1f, Transform2D.identity()))
                .start());
    }

    /** Minutes and seconds. */
    static Component clock(float seconds) {
        int all = Math.max(0, Math.round(seconds));
        return Component.literal(all / 60 + ":" + (all % 60 < 10 ? "0" : "") + all % 60);
    }

    /** Points with a space between the thousands. */
    static Component points(int points) {
        return Component.literal(points < 1000 ? "" + points : points / 1000 + " " + "%03d".formatted(points % 1000));
    }

    /** Five stars in a row, the first {@code count} of them given. */
    static UIElement stars(String classes, int count) {
        UIElement row = box("stars " + classes);
        for (int i = 0; i < STARS; i++) {
            row.addChild(picture(i < count ? "star" : "star_empty", "star"));
        }
        return row;
    }

    static int stars(int score, int song, Level level) {
        return Tally.stars(score, Tally.most(Songs.of(song).chart(level)));
    }

    static final String LSS = """
            text, label { text-shadow: false; text-color: #f6e8c3; font-size: 8; height: 10; vertical-align: center; }
            .big { font: es_examples_band:sign; }
            .stars { flex-direction: row; gap-all: 1; justify-content: center; align-items: center; }
            .star { width: 11; height: 11; }
            button { base-background: sdf(#e8382a24, 4, 1, #ff8a5a34); hover-background: sdf(#f05a3a2a, 4, 1, #ffffc43d);
                pressed-background: sdf(#f0241a18, 4, 1, #ffffc43d); height: 17; padding-horizontal: 7; }
            button text { font-size: 8; text-color: #f6e8c3; height: 100%; vertical-align: center; }
            .main { base-background: sdf(#ffd63b2c, 4, 1, #ff14121a); hover-background: sdf(#fff05a3c, 4, 1, #ffffc43d);
                pressed-background: sdf(#ffa3201c, 4, 1, #ff14121a); }
            .main text { text-color: #fff3d8; font-size: 9; }
            .off { opacity: 0.45; }
            """;
}
