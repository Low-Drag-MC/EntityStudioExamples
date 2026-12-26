package com.lowdragmc.esexamples.ai_playground.claw.client;

import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.label;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.claw.client.ClawClient.Prompt;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** What a guest sees while they walk about: the round's coins and shelf, and what the keys do. */
final class ClawHud {

    private final Parts.Purse purse = new Parts.Purse();
    private final UIElement keys = box("keys prompt");
    private final Label says = label("says");
    private final UIElement saysBox = box("says_box", says);
    @Nullable
    private Prompt told;
    private String said = "";

    static UI build(ESComponent on) {
        ClawHud hud = new ClawHud();
        Parts.show(hud.keys, false);
        Parts.show(hud.saysBox, false);
        UIElement root = box("hud", box("top", hud.purse.card, hud.saysBox), box("under", hud.keys));
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addEventListener(UIEvents.TICK, event -> hud.tick());
        hud.tick();
        return UI.of(root, Stylesheet.parse(Parts.LSS + LSS));
    }

    private void tick() {
        ClawStage stage = ClawClient.nearest();
        Parts.show(purse.card, stage != null);
        if (stage != null) {
            purse.show(stage.arcade().round());
        }
        Prompt now = stage == null ? null : ClawClient.prompt(stage);
        if (!Objects.equals(now, told)) {
            told = now;
            Parts.show(keys, now != null);
            if (now != null) {
                Parts.line(keys, now.key(), now.args());
            }
        }
        Component words = stage == null || !stage.isSaid() ? null : ClawScreen.words(stage);
        String text = words == null ? "" : words.getString();
        if (!text.equals(said)) {
            said = text;
            Parts.show(saysBox, words != null);
            says.setValue(words == null ? Component.empty() : words);
        }
    }

    private static final String LSS = """
            .hud { width: 100%; height: 100%; }
            .top { position: absolute; left: 0; right: 0; top: 0; align-items: center; }
            .under { position: absolute; left: 0; right: 0; bottom: 42; align-items: center; }
            """;
}
