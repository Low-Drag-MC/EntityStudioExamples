package com.lowdragmc.esexamples.ai_playground.shop.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.WorldUIComponent;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import net.minecraft.network.chat.Component;

/** The keeper's words over its head. */
final class Bubble {

    private final ESObject object;
    private final WorldUIComponent panel;
    private String shows = "";
    private boolean shown;

    Bubble(ESObject object) {
        this.object = object;
        panel = object.getComponent(WorldUIComponent.class);
        object.setVisible(false);
    }

    static UI build(ESComponent on) {
        Label words = Parts.text("words");
        words.setId("words");
        UIElement root = Parts.box("around", Parts.box("bubble", words), Parts.box("tail"), Parts.box("tail_in"));
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        return UI.of(root, Stylesheet.parse(Parts.LSS + LSS));
    }

    void show(Words words, boolean here) {
        boolean seen = here && words.isShown() && !words.soFar().isEmpty();
        if (seen != shown) {
            shown = seen;
            object.setVisible(seen);
        }
        if (!seen) {
            return;
        }
        String now = words.soFar();
        ModularUI ui = panel.userWidget();
        if (!now.equals(shows) && ui != null && ui.getElementById("words") instanceof Label label) {
            shows = now;
            label.setValue(Component.literal(now));
        }
    }

    private static final String LSS = """
            .around { align-items: center; justify-content: flex-end; padding-bottom: 9; }
            .bubble { background: sdf(#f8fbf3dd, 9, 1.5, #ff5a3a20); padding-all: 8; padding-horizontal: 11; max-width: 236; min-width: 60; }
            .words { font-size: 11; horizontal-align: center; width: 212; }
            .tail { position: absolute; bottom: 3; left: 124; width: 12; height: 12; transform: rotate(45deg); background: rect(#ff5a3a20); }
            .tail_in { position: absolute; bottom: 5.5; left: 125; width: 10; height: 10; transform: rotate(45deg); background: rect(#ffefe5c8); }
            """;
}
