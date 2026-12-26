package com.lowdragmc.esexamples.ai_playground.claw.client;

import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.label;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import net.minecraft.network.chat.Component;

/** The words in small lamps on the machine's brow: those that have room stand in the middle, longer ones run by. */
final class Ticker {

    /** Lamps on in a tick. */
    private static final int RUNS = 2;
    private static final int WIDE = ClawRoom.PANEL_WIDE;

    private final Label words = label("words");
    private float left = WIDE;
    private String shown = "";

    static UI build(ESComponent on) {
        Ticker ticker = new Ticker();
        ticker.words.setId("words");
        ticker.words.setValue(Parts.say("sign"));
        UIElement root = box("panel", ticker.words, box("gaps"));
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addEventListener(UIEvents.TICK, event -> ticker.tick());
        return UI.of(root, Stylesheet.parse(LSS));
    }

    /** Has the panel say something else. */
    static void say(WorldUIComponent panel, Component words) {
        ModularUI ui = panel.userWidget();
        if (ui != null && ui.getElementById("words") instanceof Label label && !label.getValue().equals(words)) {
            label.setValue(words);
            panel.requestRenderUpdate();
        }
    }

    private void tick() {
        String now = words.getValue().getString();
        float wide = words.getSizeWidth();
        if (!now.equals(shown)) {
            shown = now;
            left = WIDE;
            // how long it is one knows a tick later
            words.layout(layout -> layout.left(WIDE));
            return;
        }
        left = wide <= WIDE - 4 ? Math.round((WIDE - wide) / 2) : left < -wide ? WIDE : left - RUNS;
        words.layout(layout -> layout.left(left));
    }

    private static final String LSS = """
            .panel { width: 100%; height: 100%; }
            text, label { font: es_examples_claw:pixel; text-shadow: false; }
            .words { position: absolute; top: 6; height: 12; font-size: 12; adaptive-width: true; text-color: #ffb43c; vertical-align: center; }
            .gaps { position: absolute; left: 0; top: 0; width: 172; height: 24; background: sprite(es_examples_claw:textures/gui/led.png); }
            """;
}
