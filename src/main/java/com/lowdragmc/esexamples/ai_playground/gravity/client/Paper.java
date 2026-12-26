package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.GravityExample;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import it.unimi.dsi.fastutil.floats.FloatObjectPair;
import net.minecraft.network.chat.Component;

/** What the interface is put together from. */
final class Paper {

    private Paper() {}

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

    /** {@code key} of the example's texts. */
    static Component say(String key, Object... args) {
        return Component.translatable(GravityExample.NS + "." + key, args);
    }

    static SpriteTexture picture(String name) {
        return SpriteTexture.of(GravityExample.NS + ":textures/gui/" + name + ".png");
    }

    static UIElement picture(String name, String classes) {
        UIElement element = box("picture " + classes);
        paint(element, name, 0xFFFFFFFF);
        return element;
    }

    static void paint(UIElement element, String name, int dye) {
        element.style(style -> style.backgroundTexture(picture(name).setColor(dye)));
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
        if (element.hasClass("hidden") == on) {
            toggle(element, "hidden", !on);
            element.setDisplay(on);
        }
        return on;
    }

    /** Grown at once by {@code much}, and back within {@code seconds}. */
    static void pop(UIElement element, float much, float seconds) {
        element.animation(animation -> animation.duration(seconds).ease(Eases.QUAD_OUT)
                .style(PropertyRegistry.TRANSFORM_2D,
                        FloatObjectPair.of(0f, Transform2D.identity().scale(much)),
                        FloatObjectPair.of(1f, Transform2D.identity()))
                .start());
    }

    /** Down onto the paper from in front of it, and askew by {@code degrees}. */
    static void stamp(UIElement element, float degrees, float seconds) {
        element.animation(animation -> animation.duration(seconds).ease(Eases.CUBIC_IN)
                .style(PropertyRegistry.OPACITY, FloatObjectPair.of(0f, 0f), FloatObjectPair.of(0.3f, 1f), FloatObjectPair.of(1f, 1f))
                .style(PropertyRegistry.TRANSFORM_2D,
                        FloatObjectPair.of(0f, Transform2D.identity().rotation(degrees - 14f).scale(3.4f)),
                        FloatObjectPair.of(1f, Transform2D.identity().rotation(degrees).scale(1f)))
                .start());
    }

    /** Points with a space between the thousands. */
    static String points(int points) {
        return points < 1000 ? "" + points : points / 1000 + " " + "%03d".formatted(points % 1000);
    }

    static String clock(int seconds) {
        return seconds / 60 + ":" + "%02d".formatted(seconds % 60);
    }
}
