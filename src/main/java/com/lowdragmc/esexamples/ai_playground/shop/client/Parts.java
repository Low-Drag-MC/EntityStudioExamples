package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import net.minecraft.network.chat.Component;

/** What the shop's interfaces are put together from, and how all of them look: ink on paper, wood and brass. */
final class Parts {

    static final String KEY = ShopExample.NS + ".ui.";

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

    static Button button(String key, Runnable does) {
        Button button = new Button();
        button.setText(say(key));
        button.setOnClick(event -> does.run());
        button.setId(key);
        return button;
    }

    static SpriteTexture picture(String name) {
        return SpriteTexture.of(ShopExample.NS + ":textures/gui/" + name + ".png");
    }

    static UIElement picture(String name, String classes) {
        UIElement element = box("picture " + classes);
        element.style(style -> style.backgroundTexture(picture(name)));
        return element;
    }

    static UIElement picture(Good good, String classes) {
        return picture(good.id(), classes);
    }

    /** A sum of money: a coin and how many. */
    static UIElement coins(Label amount, String classes) {
        return box("coins " + classes, picture("coin", "coin"), amount);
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

    /** Minutes and seconds. */
    static Component clock(int ticks) {
        int seconds = (ticks + 19) / 20;
        return Component.literal(seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60);
    }

    static final String LSS = """
            text, label { text-shadow: false; text-color: #3a2616; font-size: 8; height: 10; vertical-align: center; }
            .row { flex-direction: row; gap-all: 4; justify-content: center; align-items: center; }
            .coins { flex-direction: row; gap-all: 2; align-items: center; }
            .coin { width: 9; height: 9; }

            .list { width: 116; }
            .list_head { width: 100%; height: 22.5; }
            .list_foot { width: 100%; height: 15; }
            .list_body { width: 100%; padding-left: 9; padding-right: 9; gap-all: 1.5; padding-top: 1; padding-bottom: 1; }
            .list_title { position: absolute; left: 0; right: 0; top: 12; font-size: 9; horizontal-align: center; text-color: #7a2f1c; }
            .list_row { flex-direction: row; height: 14; align-items: center; gap-all: 4; width: 100%; }
            .list_icon { width: 14; height: 14; }
            .list_name { flex: 1; font-size: 8; }
            .list_price { text-color: #9a7a50; font-size: 7; width: 14; horizontal-align: right; }
            .list_mark { width: 11; height: 11; }
            .list_row.had .list_name { text-color: #9c8a68; }
            .rule { width: 100%; height: 0.75; background: rect(#60a07c4c); margin-top: 1.5; margin-bottom: 1.5; }
            .list_money { flex-direction: row; height: 12; align-items: center; gap-all: 3; width: 100%; }
            .purse { width: 11; height: 11; }
            .purse_amount { flex: 1; font-size: 9; }
            .strike { width: 9; height: 9; }
            .candle { flex-direction: row; height: 10; align-items: center; gap-all: 3; width: 100%; }
            .flame { width: 8; height: 10; }
            .candle_line { flex: 1; height: 4; background: sdf(#50806040, 2); }
            .candle_left { height: 4; background: sdf(#fff0d9a0, 2, 0.5, #ffb08a48); }
            .candle_time { width: 22; font-size: 7; horizontal-align: right; text-color: #7a5a38; }
            .candle.short .candle_time { text-color: #c03018; }
            .candle.short .candle_left { background: sdf(#fff08050, 2, 0.5, #ffa03018); }
            """;
}
