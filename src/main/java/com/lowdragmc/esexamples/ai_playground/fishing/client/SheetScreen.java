package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;

/** A sheet of paper before one's eyes, gone when one is no longer in the bottle. */
abstract class SheetScreen extends ModularUIScreen {

    final SeaView view;
    final UIElement root;

    SheetScreen(SeaView view, String name) {
        this(view, name, Cards.box("shade"));
    }

    private SheetScreen(SeaView view, String name, UIElement root) {
        super(ModularUI.of(UI.of(root, Stylesheet.parse(Cards.LSS))), Cards.say(name));
        this.view = view;
        this.root = root;
        // the interface is as large as its root says before any style is read
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addEventListener(UIEvents.TICK, event -> {
            if (SeaView.mine() != view) {
                onClose();
            } else {
                refresh();
            }
        });
    }

    abstract void refresh();
}
