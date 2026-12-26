package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The keeper's counter: what is in one's bag is weighed at once, and line, reel and lamp are bought, each from a shelf of its own. */
final class CounterScreen extends SheetScreen {

    // where the shelves and their pins are in the picture: see tools/ai_playground/fishing/gui.py
    private static final float SHELF = 50f;
    private static final float SHELVES = 51f;
    private static final float PIN = 5f;
    private static final float PINS = 9.4f;

    private final Label pearls = Cards.label("counter_pearls");
    private final Button[] buys = new Button[Ware.values().length];
    private final Label[] does = new Label[buys.length];
    private final UIElement[][] pins = new UIElement[buys.length][Voyage.STEPS];
    private int had = -1;

    /** @param sold how many pearls the bag is worth that is being weighed */
    private CounterScreen(SeaView view, int sold) {
        super(view, "counter");
        UIElement counter = Cards.box("counter", Cards.label("counter_title", Cards.say("counter")), pearls,
                Cards.label("counter_sold", sold == 0 ? Component.empty() : Cards.say("say.weighed", sold)));
        for (Ware ware : Ware.values()) {
            int i = ware.ordinal();
            String id = ware.name().toLowerCase(Locale.ROOT);
            does[i] = Cards.label("ware_does");
            buys[i] = Cards.button("buy_" + id, Component.empty(), () -> view.ask(Action.BUY, i, 0f));
            UIElement shelf = Cards.box("ware", Cards.label("ware_name", Cards.say("ware." + id)), does[i], buys[i]);
            shelf.layout(l -> l.top(SHELF + SHELVES * i));
            for (int k = 0; k < Voyage.STEPS; k++) {
                float x = PIN + PINS * k;
                pins[i][k] = Cards.box("pin");
                pins[i][k].layout(l -> l.left(x));
                shelf.addChild(pins[i][k]);
            }
            counter.addChild(shelf);
        }
        counter.addChild(Cards.shuts(this::onClose));
        root.addChild(counter);
        refresh();
    }

    static void open(SeaView view) {
        Chart.Sailor me = view.me();
        int bag = me == null ? 0 : me.bag();
        view.ask(Action.WEIGH, 0, 0f);
        if (bag > 0) {
            Lessons.did(Lessons.Lesson.SELL);
        }
        Minecraft.getInstance().setScreen(new CounterScreen(view, bag));
    }

    @Override
    void refresh() {
        Chart chart = view.chart();
        if (chart.pearls() != had) {
            pearls.setValue(Cards.say("pearls", chart.pearls()));
            if (had >= 0) {
                Cards.pop(pearls, 1.2f);
            }
            had = chart.pearls();
        }
        for (Ware ware : Ware.values()) {
            int i = ware.ordinal();
            int step = chart.step(ware);
            String id = ware.name().toLowerCase(Locale.ROOT);
            boolean all = step >= Voyage.STEPS;
            for (int k = 0; k < Voyage.STEPS; k++) {
                Cards.show(pins[i][k], k < step);
            }
            does[i].setValue(all ? Cards.say("ware.all") : Cards.say("ware." + id + ".does", much(ware, step + 1)));
            Cards.show(buys[i], !all);
            if (!all) {
                buys[i].setText(Component.literal(Integer.toString(Voyage.price(step))));
                Cards.toggle(buys[i], "cannot", chart.pearls() < Voyage.price(step));
            }
        }
    }

    private static Object much(Ware ware, int step) {
        return switch (ware) {
            case LINE -> Math.round((Voyage.gear(step, 0).bears() / Voyage.gear(step - 1, 0).bears() - 1f) * 100f);
            case REEL -> Hud.half(Math.round(Voyage.deepest(step) * 2f));
            case LAMP -> step;
        };
    }
}
