package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import net.minecraft.client.Minecraft;

/** How the voyage went, when the message is out of the Old One's mouth. One may fish on in the dawn, or begin anew. */
final class ResultScreen extends SheetScreen {

    private final Label[] facts = new Label[4];
    private final int number;

    private ResultScreen(SeaView view) {
        super(view, "won");
        number = view.chart().number();
        Label message = Cards.text("letter_text");
        message.setValue(Cards.say("message"));
        UIElement letter = Cards.box("letter", Cards.label("letter_title", Cards.say("won")), message);
        for (int i = 0; i < facts.length; i++) {
            float y = 129f + 13f * i;
            facts[i] = Cards.label("letter_fact");
            facts[i].layout(l -> l.top(y));
            letter.addChild(facts[i]);
        }
        UIElement stay = Cards.button("stay", Cards.say("stay"), this::onClose);
        UIElement again = Cards.button("again", Cards.say("again"), () -> {
            view.ask(Action.AGAIN, 0, 0f);
            onClose();
        });
        again.addClass("main");
        stay.layout(l -> l.left(20));
        again.layout(l -> l.left(136));
        letter.addChildren(stay, again);
        root.addChild(letter);
        refresh();
    }

    static void open(SeaView view) {
        Minecraft.getInstance().setScreen(new ResultScreen(view));
    }

    @Override
    void refresh() {
        Chart chart = view.chart();
        if (chart.number() != number) {
            // somebody of the crew went on
            onClose();
            return;
        }
        int seconds = chart.took() / 20;
        facts[0].setValue(Cards.say("result.time", seconds / 60, String.format("%02d", seconds % 60)));
        facts[1].setValue(Cards.say("result.fish", chart.landed(), chart.found(), Kind.values().length));
        facts[2].setValue(chart.heaviest() == null ? Cards.say("result.none") : Cards.say("result.heaviest", Cards.name(chart.heaviest()), Cards.kilos(chart.weight())));
        facts[3].setValue(Cards.say("result.lost", chart.lost()));
    }
}
