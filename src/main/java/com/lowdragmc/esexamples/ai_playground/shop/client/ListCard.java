package com.lowdragmc.esexamples.ai_playground.shop.client;

import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.picture;

import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.PropertyRegistry;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.math.interpolate.Eases;
import it.unimi.dsi.fastutil.floats.FloatObjectPair;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** What one was sent for, on a piece of paper: what is had, how much money is left, how often one was wet, and the candle. */
final class ListCard {

    final UIElement card;
    private final UIElement body = box("list_body");
    private final Label title = label("list_title");
    private final Label purse = label("purse_amount");
    private final UIElement strikes = box("row");
    private final UIElement candle;
    private final UIElement burns = box("candle_left");
    private final Label time = label("candle_time");
    private String shows = "";
    private Set<Good> had = Set.of();
    private int candleAt = -1;

    ListCard() {
        UIElement head = box("list_head", title);
        UIElement foot = box("list_foot");
        head.style(style -> style.backgroundTexture(Parts.picture("list").setSprite(0, 0, 432, 90)));
        body.style(style -> style.backgroundTexture(Parts.picture("list").setSprite(0, 92, 432, 40)));
        foot.style(style -> style.backgroundTexture(Parts.picture("list").setSprite(0, 144, 432, 60)));
        candle = box("candle", picture("flame", "flame"), box("candle_line", burns), time);
        card = box("list", head, body, foot);
        Parts.show(card, false);
    }

    /** A thing that has just changed is large for a moment. */
    static void pop(UIElement element) {
        element.animation(a -> a.duration(0.45f).ease(Eases.QUAD_OUT)
                .style(PropertyRegistry.TRANSFORM_2D,
                        FloatObjectPair.of(0f, Transform2D.identity().scale(1.9f)),
                        FloatObjectPair.of(1f, Transform2D.identity()))
                .start());
    }

    /** @param shopping null for who is on no errand */
    void show(@Nullable Shopping shopping) {
        if (!Parts.show(card, shopping != null && shopping.isRunning())) {
            had = Set.of();
            return;
        }
        int seconds = shopping.ticksLeft() / 20;
        if (seconds != candleAt) {
            candleAt = seconds;
            burns.layout(layout -> layout.widthPercent(100 * shopping.candle()));
            time.setValue(Parts.clock(shopping.ticksLeft()));
            Parts.toggle(candle, "short", seconds < 60);
        }
        String now = shopping.errand().ordinal() + " " + shopping.purse() + " " + shopping.strikes() + " "
                + shopping.goods().stream().map(good -> good.id() + shopping.paidFor(good)).toList();
        if (Objects.equals(now, shows) && !body.getChildren().isEmpty()) {
            return;
        }
        shows = now;
        write(shopping);
    }

    private void write(Shopping shopping) {
        title.setValue(Component.translatable(ShopExample.NS + ".errand." + shopping.errand().id()));
        body.clearAllChildren();
        for (Good good : shopping.errand().list()) {
            boolean has = shopping.has(good);
            UIElement row = box(has ? "list_row had" : "list_row", picture(good, "list_icon"),
                    label("list_name", Words.good(good.id())));
            row.setId("list_" + good.id());
            if (has) {
                UIElement mark = picture(shopping.wasStolen(good) ? "mask" : "tick", "list_mark");
                row.addChild(mark);
                if (!had.contains(good)) {
                    pop(mark);
                }
            } else {
                row.addChild(label("list_price", Parts.number(good.price())));
            }
            body.addChild(row);
        }
        purse.setValue(Component.translatable(Parts.KEY + "coins", shopping.purse()));
        strikes.clearAllChildren();
        for (int i = 0; i < Shopping.STRIKES; i++) {
            strikes.addChild(picture(i < shopping.strikes() ? "drop" : "drop_empty", "strike"));
        }
        body.addChildren(box("rule"), box("list_money", picture("purse", "purse"), purse, strikes), candle);
        had = new HashSet<>(shopping.goods());
    }
}
