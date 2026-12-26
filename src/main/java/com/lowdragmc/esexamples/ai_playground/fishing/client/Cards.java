package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import it.unimi.dsi.fastutil.floats.FloatObjectPair;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** What the game's interfaces are put together from, and how all of them look: painted boards over the picture, paper for what one reads. */
final class Cards {

    static final String KEY = FishingExample.NS + ".ui.";

    private Cards() {}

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

    static Button button(String id, Component text, Runnable does) {
        Button button = new Button();
        button.setText(text);
        button.setOnClick(event -> {
            Effects.tell(Effects.Cue.CLICKS, 0.4f, 1f);
            does.run();
        });
        button.addEventListener(UIEvents.MOUSE_ENTER, event -> Effects.tell(Effects.Cue.CLICK, 0.12f, 1.7f));
        button.setId(id);
        return button;
    }

    /** A button that is a picture only, and says itself what it sounds like. */
    static Button bare(String id, Runnable does) {
        Button button = new Button();
        button.noText();
        button.setOnClick(event -> does.run());
        button.setId(id);
        return button;
    }

    /** The drop of wax that closes a sheet. */
    static Button shuts(Runnable does) {
        Button button = bare("close", () -> {
            Effects.tell(Effects.Cue.CLICKS, 0.4f, 1f);
            does.run();
        });
        button.addClass("shut_it");
        return button;
    }

    static Component say(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    static Component name(Kind kind) {
        return Component.translatable(FishingExample.NS + ".kind." + kind.id());
    }

    static Component hint(Kind kind) {
        return Component.translatable(FishingExample.NS + ".kind." + kind.id() + ".hint");
    }

    static Component latin(Kind kind) {
        return Component.translatable(FishingExample.NS + ".kind." + kind.id() + ".latin");
    }

    /** One of the interface's own pictures. */
    static SpriteTexture picture(String name) {
        return SpriteTexture.of(FishingExample.NS + ":textures/gui/" + name + ".png");
    }

    /** Shows the plate of {@code kind} in {@code element}, or only its shape. */
    static void picture(UIElement element, Kind kind, boolean known) {
        element.style(style -> style.backgroundTexture(picture("fish/" + kind.id() + (known ? "" : "_shape"))));
    }

    /** So large at once, and as it was in a quarter of a second. */
    static void pop(UIElement element, float from) {
        element.animation(a -> a.duration(0.26f).ease(Eases.QUAD_OUT)
                .style(PropertyRegistry.TRANSFORM_2D, FloatObjectPair.of(0f, Transform2D.identity().scale(from)), FloatObjectPair.of(1f, Transform2D.identity()))
                .start());
    }

    static String kilos(float weight) {
        return String.format(Locale.ROOT, weight < 10f ? "%.2f" : "%.1f", weight);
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

    /** Shows {@code element} or takes it away. */
    static void show(UIElement element, boolean on) {
        toggle(element, "hidden", !on);
        element.setDisplay(on);
    }

    static final String LSS = """
            text, label { font: es_examples_fishing:book; text-shadow: false; text-color: #f4e8c8; font-size: 9; height: 11; vertical-align: center; }
            button { base-background: sprite(es_examples_fishing:textures/gui/button.png); hover-background: sprite(es_examples_fishing:textures/gui/button_on.png);
                pressed-background: sprite(es_examples_fishing:textures/gui/button_down.png); width: 112; height: 30; }
            button text { font-size: 9; height: 100%; margin-top: -1; vertical-align: center; }
            .main { base-background: sprite(es_examples_fishing:textures/gui/main.png); hover-background: sprite(es_examples_fishing:textures/gui/main_on.png);
                pressed-background: sprite(es_examples_fishing:textures/gui/main_down.png); }

            .inks { position: absolute; left: 0; right: 0; top: 0; bottom: 0; }
            .ink { position: absolute; background: sprite(es_examples_fishing:textures/gui/blot_a.png); }
            .ink.one { left: 14%; top: -4%; width: 190; height: 190; }
            .ink.two { left: 44%; top: 20%; width: 170; height: 170; background: sprite(es_examples_fishing:textures/gui/blot_b.png); }
            .ink.three { left: 68%; top: -8%; width: 130; height: 130; transform: rotate(24deg); }
            .ink.four { left: 24%; top: 50%; width: 110; height: 110; background: sprite(es_examples_fishing:textures/gui/blot_b.png); transform: rotate(-30deg); }
            .ink.five { left: 72%; top: 42%; width: 160; height: 160; transform: rotate(-12deg); }

            .purse { position: absolute; left: 3; top: 3; width: 144; height: 50; background: sprite(es_examples_fishing:textures/gui/purse.png); }
            .pearls { position: absolute; left: 27; top: 8; width: 74; height: 14; font-size: 14; text-color: #fff2d0; }
            .bag { position: absolute; left: 27; top: 21; width: 80; height: 9; font-size: 7.5; text-color: #f0c878; }
            .sky { position: absolute; left: 112; top: 7.5; width: 20; height: 20; }
            .pip { position: absolute; width: 8; height: 8; }
            .pip.caught { background: sprite(es_examples_fishing:textures/gui/pip.png); }
            .planks { position: absolute; left: 6; top: 53; flex-direction: row; gap-all: 1; }
            .plank { width: 30; height: 10; background: sprite(es_examples_fishing:textures/gui/plank.png); }
            .plank.gone { background: sprite(es_examples_fishing:textures/gui/plank_gone.png); }

            .line { position: absolute; left: 50%; margin-left: -99; width: 198; top: 55%; }
            .gauge { width: 198; height: 30; background: sprite(es_examples_fishing:textures/gui/gauge.png); }
            .throws .gauge { background: sprite(es_examples_fishing:textures/gui/throw.png); }
            .slider { position: absolute; top: 5; width: 13; height: 13; background: sprite(es_examples_fishing:textures/gui/tackle/cork.png); }
            .slider.shakes { transform: rotate(14deg); }
            .frays { position: absolute; left: 15; top: 18.8; height: 6; overflow: hidden; }
            .frays_picture { position: absolute; left: 0; top: 0; width: 168; height: 6; background: sprite(es_examples_fishing:textures/gui/frays.png); }
            .why { width: 198; height: 13; font-size: 11; horizontal-align: left; margin-left: 5; text-color: #ffa080; text-shadow: true; }
            .out { position: absolute; left: 0; top: 2; width: 194; height: 10; font-size: 8; horizontal-align: right; text-color: #d8dcd0; text-shadow: true; }
            .throws .frays, .throws .out, .throws .why { opacity: 0; }

            .tray { position: absolute; left: 50%; margin-left: -66; bottom: 1; width: 132; height: 44; background: sprite(es_examples_fishing:textures/gui/tray.png); }
            .chosen { position: absolute; top: 3; width: 44; height: 38; background: sprite(es_examples_fishing:textures/gui/chosen.png); }
            .key { position: absolute; top: 28; width: 8; height: 9; font-size: 7.5; horizontal-align: center; text-color: #3a2008; }
            .lure_name { position: absolute; left: 0; top: -7; width: 132; height: 11; font-size: 9; horizontal-align: center; text-shadow: true; }

            .depth { position: absolute; right: 3; bottom: 3; width: 36; height: 116; background: sprite(es_examples_fishing:textures/gui/depth.png); }
            .shut { position: absolute; left: 8; width: 10; background: rect(#e0080c12); }
            .hangs { position: absolute; left: 7; width: 12; height: 12; }
            .number { position: absolute; left: 18; width: 15; height: 10; font-size: 8; horizontal-align: center; text-color: #fff2d0; text-shadow: true; }

            .dot { position: absolute; left: 50%; top: 50%; width: 3; height: 3; margin-left: -1.5; margin-top: -1.5; background: sdf(#c0fff4da, 1.5, 0.5, #60000000); }
            .strikes { position: absolute; left: 50%; top: 50%; width: 64; height: 64; margin-left: -32; margin-top: -32; background: sprite(es_examples_fishing:textures/gui/strikes.png); }
            .words { position: absolute; left: 50%; margin-left: -125; top: 22%; width: 250; height: 34; align-items: center; justify-content: center; background: sprite(es_examples_fishing:textures/gui/stroke.png); }
            .word { width: 230; height: 18; font-size: 14; horizontal-align: center; }
            label.bad { text-color: #ff9a78; }
            label.good { text-color: #ffd884; }
            .offer { position: absolute; left: 50%; margin-left: -115; top: 71%; width: 230; height: 22; flex-direction: row; align-items: center; justify-content: center; background: sprite(es_examples_fishing:textures/gui/under.png); }
            .offered { adaptive-width: true; font-size: 10; margin-right: 8; }
            .mouse { width: 12; height: 15; margin-right: 2; background: sprite(es_examples_fishing:textures/gui/mouse_right.png); }
            .mouse.left { background: sprite(es_examples_fishing:textures/gui/mouse_left.png); }
            .lesson { position: absolute; left: 50%; margin-left: -145; top: 63%; width: 290; height: 20; align-items: center; justify-content: center; background: sprite(es_examples_fishing:textures/gui/under.png); }
            .taught { width: 280; font-size: 9; horizontal-align: center; text-color: #f0d8a0; }
            .hold { position: absolute; left: 50%; margin-left: -30; width: 60; top: 82%; height: 4; background: sdf(#c0081a26, 2, 0.5, #ff8a6830); }
            .leaving { height: 100%; background: sdf(#fff0c060, 2); }

            .tag { position: absolute; right: 41; top: 50%; margin-top: -104; width: 164; height: 136; background: sprite(es_examples_fishing:textures/gui/tag.png); }
            .tag_picture { position: absolute; left: 28; top: 26; width: 108; height: 54; }
            .tag label { width: 144; left: 10; position: absolute; horizontal-align: center; text-color: #38241a; }
            .tag .tag_name { top: 81; height: 13; font-size: 12; }
            .tag .tag_numbers { top: 96; font-size: 9; }
            .tag .tag_by { top: 109; height: 11; font: es_examples_fishing:hand; font-size: 9.5; text-color: #6a4632; }
            .ribbon { position: absolute; left: 26; top: 119; width: 112; height: 24; background: sprite(es_examples_fishing:textures/gui/ribbon.png); }
            .ribbon .ribbon_word { left: 14; width: 84; top: 5; height: 12; font-size: 8.5; text-color: #fff0cc; }

            .old { position: absolute; left: 149; top: 1; width: 236; height: 40; background: sprite(es_examples_fishing:textures/gui/old.png); }
            .old_left { position: absolute; left: 34; top: 23.5; height: 7; overflow: hidden; }
            .old_picture { position: absolute; left: 0; top: 0; width: 174; height: 7; background: sprite(es_examples_fishing:textures/gui/old_left.png); }
            .old_name { position: absolute; left: 68; top: 4; width: 100; height: 13; font-size: 10; horizontal-align: center; text-color: #ffe0a0; }

            .reading .line, .reading .words, .reading .offer, .reading .lesson, .reading .tray, .reading .depth, .reading .tag, .reading .dot { opacity: 0; }
            .shade { width: 100%; height: 100%; align-items: center; justify-content: center; background: rect(#90040a14); }
            .shut_it { position: absolute; width: 20; height: 20; base-background: sprite(es_examples_fishing:textures/gui/shut.png); hover-background: sprite(es_examples_fishing:textures/gui/shut_on.png);
                pressed-background: sprite(es_examples_fishing:textures/gui/shut.png); }

            .album { width: 424; height: 236; background: sprite(es_examples_fishing:textures/gui/album.png); }
            .album .shut_it { left: 404; top: -1; }
            .album text, .album label { text-color: #38241a; }
            .album_title { position: absolute; left: 14; top: 10; width: 190; height: 12; font-size: 10.5; horizontal-align: center; }
            .album_found { position: absolute; left: 218; top: 10; width: 176; height: 12; font-size: 9.5; horizontal-align: center; }
            .page { position: absolute; width: 190; height: 97; }
            .page_picture { position: absolute; left: 4; top: 2; width: 104; height: 52; }
            .page_name { position: absolute; left: 0; top: 59; width: 190; height: 13; font-size: 12; }
            .page_note { position: absolute; left: 0; top: 73; width: 190; height: 20; font: es_examples_fishing:hand; font-size: 9; line-spacing: 0; text-color: #5e4030; }
            .page_number { position: absolute; left: 118; top: 1; width: 66; height: 9; font-size: 8; text-color: #9a3a26; }
            .page_latin { position: absolute; left: 118; top: 12; width: 66; height: 20; font: es_examples_fishing:slant; font-size: 8.5; }
            .page_best { position: absolute; left: 118; top: 34; width: 68; height: 10; font: es_examples_fishing:hand; font-size: 9; text-color: #5e4030; }
            .page_count { position: absolute; left: 118; top: 45; width: 68; height: 10; font: es_examples_fishing:hand; font-size: 9; text-color: #5e4030; }
            .page.unknown .page_name, .page.unknown .page_latin { opacity: 0.55; }
            .turn { position: absolute; top: 205; width: 26; height: 22; }
            .turn.back { left: 8; base-background: sprite(es_examples_fishing:textures/gui/back.png); hover-background: sprite(es_examples_fishing:textures/gui/back_on.png); pressed-background: sprite(es_examples_fishing:textures/gui/back_on.png); }
            .turn.on { left: 390; base-background: sprite(es_examples_fishing:textures/gui/on.png); hover-background: sprite(es_examples_fishing:textures/gui/on_on.png); pressed-background: sprite(es_examples_fishing:textures/gui/on_on.png); }

            .counter { width: 372; height: 232; background: sprite(es_examples_fishing:textures/gui/counter.png); }
            .counter .shut_it { left: 350; top: 24; }
            .counter_title { position: absolute; left: 104; top: 19; width: 164; height: 14; font-size: 12; horizontal-align: center; text-color: #ffe0a0; }
            .counter_pearls { position: absolute; left: 25; top: 204; width: 150; height: 14; font-size: 12; text-color: #fff2d0; text-shadow: true; }
            .counter_sold { position: absolute; right: 26; top: 205; width: 180; height: 12; font-size: 9.5; horizontal-align: right; text-color: #ffd884; text-shadow: true; }
            .ware { position: absolute; left: 66; width: 278; height: 42; }
            .ware text, .ware label { text-color: #38241a; }
            .ware_name { position: absolute; left: 8; top: 4; width: 130; height: 13; font-size: 12; }
            .ware_does { position: absolute; left: 8; top: 17; width: 180; height: 10; font: es_examples_fishing:hand; font-size: 9; text-color: #5e4030; }
            .pin { position: absolute; top: 29; width: 10; height: 10; background: sprite(es_examples_fishing:textures/gui/pin.png); }
            .ware button { position: absolute; left: 188; top: 6; width: 82; height: 32; base-background: sprite(es_examples_fishing:textures/gui/price.png);
                hover-background: sprite(es_examples_fishing:textures/gui/price_on.png); pressed-background: sprite(es_examples_fishing:textures/gui/price_down.png); }
            .ware button text { font-size: 12; height: 26; margin-left: -8; margin-top: 0; }
            .ware .cannot { opacity: 0.45; }

            .letter { width: 268; height: 238; background: sprite(es_examples_fishing:textures/gui/letter.png); }
            .letter label { position: absolute; left: 34; width: 200; text-color: #38241a; horizontal-align: center; }
            .letter .letter_title { top: 26; height: 16; font-size: 14; }
            .letter .letter_text { top: 54; left: 40; width: 188; height: 62; font: es_examples_fishing:hand; font-size: 14; text-color: #4a2c1c; }
            .letter .letter_fact { left: 44; width: 180; horizontal-align: left; font-size: 9.5; }
            .letter button { position: absolute; top: 184; }
            """;
}
