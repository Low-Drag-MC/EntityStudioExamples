package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Page;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** The keeper's album, two leaves at a time: of each kind a shape and a hint until one is landed, then its plate and the largest that was. */
final class AlbumScreen extends SheetScreen {

    /** Kinds that are seen at once, two on each leaf. */
    private static final int SEEN = 4;
    private static final int LEAVES = (Kind.values().length + SEEN - 1) / SEEN;
    private static final float[] LEFT = {21f, 222f};
    private static final float[] TOP = {25f, 122f};

    /** Where it was open last. */
    private static int leaf;

    private final Label found = Cards.label("album_found");
    private final UIElement[] pages = new UIElement[Kind.values().length];
    private final Label[] names = new Label[pages.length];
    private final Label[] latin = new Label[pages.length];
    private final Label[] best = new Label[pages.length];
    private final Label[] count = new Label[pages.length];
    private final UIElement[] pictures = new UIElement[pages.length];
    private final UIElement back = turn("back", -1);
    private final UIElement on = turn("on", 1);

    private AlbumScreen(SeaView view) {
        super(view, "album");
        UIElement album = Cards.box("album", Cards.label("album_title", Cards.say("album")), found);
        for (Kind kind : Kind.values()) {
            int i = kind.ordinal();
            names[i] = Cards.label("page_name");
            latin[i] = Cards.text("page_latin");
            best[i] = Cards.label("page_best");
            count[i] = Cards.label("page_count");
            pictures[i] = Cards.box("page_picture");
            Label note = Cards.text("page_note");
            note.setValue(Cards.hint(kind));
            pages[i] = Cards.box("page", pictures[i], Cards.label("page_number", Cards.say("number", i + 1)), names[i], latin[i], best[i], count[i], note);
            pages[i].setId("page_" + kind.id());
            pages[i].layout(l -> l.left(LEFT[i % SEEN / 2]).top(TOP[i % 2]));
            album.addChild(pages[i]);
        }
        album.addChildren(back, on, Cards.shuts(this::onClose));
        root.addChild(album);
        refresh();
        turns(0);
    }

    static void open(SeaView view) {
        Minecraft.getInstance().setScreen(new AlbumScreen(view));
    }

    /** Opens it where {@code kind} is, the next time. */
    static void marks(Kind kind) {
        leaf = kind.ordinal() / SEEN;
    }

    private UIElement turn(String way, int by) {
        UIElement button = Cards.bare(way, () -> {
            turns(by);
            Effects.tell(Effects.Cue.PAGE, 0.5f, 1f);
        });
        button.addClasses("turn", way);
        return button;
    }

    private void turns(int by) {
        leaf = Math.clamp(leaf + by, 0, LEAVES - 1);
        for (int i = 0; i < pages.length; i++) {
            Cards.show(pages[i], i / SEEN == leaf);
        }
        Cards.show(back, leaf > 0);
        Cards.show(on, leaf < LEAVES - 1);
    }

    @Override
    void refresh() {
        Chart chart = view.chart();
        found.setValue(Cards.say("found", chart.found(), pages.length, Voyage.NEEDS));
        for (Kind kind : Kind.values()) {
            int i = kind.ordinal();
            Page page = chart.album().get(i);
            Cards.toggle(pages[i], "unknown", page == null);
            names[i].setValue(page == null ? Cards.say("unknown") : Cards.name(kind));
            latin[i].setValue(page == null ? Component.empty() : Cards.latin(kind));
            Cards.picture(pictures[i], kind, page != null);
            best[i].setValue(page == null ? Component.empty() : Cards.say("best", Cards.kilos(Fish.weight(kind, page.size()))));
            count[i].setValue(page == null ? Component.empty() : Cards.say("count", page.count()));
        }
    }
}
