package com.lowdragmc.esexamples.ai_playground.band.client;

import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.say;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** What hangs over the snail: what one can ask it for, and with which key. */
final class Sign {

    private Sign() {}

    static UI build(ESComponent on) {
        Label title = label("sign_title big", say("title"));
        Label what = label("sign_what");
        UIElement root = box("sign", title, what);
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addEventListener(UIEvents.TICK, event -> {
            StageComponent stage = on.owner().root().getComponentInChildren(StageComponent.class);
            boolean joins = stage != null && stage.phase() == Phase.OPENING;
            Component text = say(joins ? "sign.join" : "sign.choose", Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage());
            if (!text.equals(what.getValue())) {
                what.setValue(text);
            }
        });
        return UI.of(root, Stylesheet.parse(Parts.LSS + LSS));
    }

    private static final String LSS = """
            .sign { align-items: center; justify-content: center; gap-all: 2; background: sdf(#d014121a, 8, 1.5, #ffc87a2a); }
            .sign_title { width: 100%; font-size: 18; height: 20; horizontal-align: center; text-color: #ffc43d; }
            .sign_what { width: 100%; font-size: 11; height: 14; horizontal-align: center; }
            """;
}
