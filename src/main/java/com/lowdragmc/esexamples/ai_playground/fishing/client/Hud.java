package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Phase;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** What is written over the picture: the line and how it bears, the lure and its depth, the album, and what one is told. */
final class Hud {

    /** What a line bears stands at this part of the bar. */
    private static final float FULL = 0.72f;
    // where things are in the pictures, units: see tools/ai_playground/fishing/gui.py
    private static final float RAIL_X = 15f;
    private static final float RAIL = 168f;
    private static final float PIP_X = 14f;
    private static final float PIP_STEP = 9.2f;
    private static final float PIP_GAP = 7f;
    private static final float PIP_Y = 37.5f;
    private static final float TRAY_X = 9f;
    private static final float TRAY_STEP = 40f;
    private static final float WELL_Y = 13f;
    private static final float WELL = 90f;
    private static final float OLD = 174f;

    private final List<SupplierDataSource<?>> sources = new ArrayList<>();
    private final UIElement root = Cards.box("sea");

    private Hud() {}

    static UI build(ESComponent hud) {
        return new Hud().build();
    }

    /** What a frame is read from; there while one sails. */
    private record Seen(SeaView view, Angling mine, Chart.Sailor me, Chart chart, Report.Line line) {}

    private static Seen seen() {
        SeaView view = SeaView.mine();
        Angling mine = Angling.mine();
        if (view == null || mine == null) {
            return null;
        }
        return new Seen(view, mine, view.me(), view.chart(), view.line(view.me().who(), view.show(1f)));
    }

    private <T> void watch(Supplier<T> read, Consumer<T> show) {
        SupplierDataSource<T> source = SupplierDataSource.of(read);
        source.registerListener(show::accept, true);
        sources.add(source);
    }

    private <T> void watch(T without, java.util.function.Function<Seen, T> read, Consumer<T> show) {
        watch(() -> {
            Seen seen = seen();
            return seen == null ? without : read.apply(seen);
        }, show);
    }

    private UI build() {
        root.layout(l -> l.widthPercent(100).heightPercent(100));
        ink();
        corner();
        line();
        lures();
        depth();
        middle();
        card();
        old();
        // before a sheet of paper only the purse is left
        watch(() -> Minecraft.getInstance().screen instanceof SheetScreen, v -> Cards.toggle(root, "reading", v));
        root.addEventListener(UIEvents.TICK, event -> sources.forEach(SupplierDataSource::tick));
        return UI.of(root, StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.MODERN), Stylesheet.parse(Cards.LSS));
    }

    /** Before everything: the squid's ink, that runs off again. Each blot has its place in the style sheet. */
    private void ink() {
        UIElement all = Cards.box("inks", Cards.box("ink one"), Cards.box("ink two"), Cards.box("ink three"), Cards.box("ink four"), Cards.box("ink five"));
        root.addChild(all);
        watch(0, s -> Math.round(s.view.notices.ink() * 20f), v -> {
            Cards.show(all, v > 0);
            all.style(style -> style.opacity(v / 20f));
        });
    }

    /** Top left: the pearls, the sky, a gold fish for each kind that is in the album, and the boat's planks in the storm. */
    private void corner() {
        Label pearls = Cards.label("pearls");
        Label bag = Cards.label("bag");
        UIElement sky = Cards.box("sky");
        UIElement purse = Cards.box("purse", pearls, bag, sky);
        for (int i = 0; i < Kind.values().length; i++) {
            int number = i;
            UIElement pip = Cards.box("pip");
            pip.layout(l -> l.left(PIP_X + PIP_STEP * number + (number >= Voyage.NEEDS ? PIP_GAP : 0f) - 4f).top(PIP_Y - 4f));
            purse.addChild(pip);
            watch(false, s -> s.chart.found() > number, v -> {
                if (v) {
                    Cards.pop(pip, 2.4f);
                }
                Cards.toggle(pip, "caught", v);
            });
        }
        root.addChild(purse);
        watch(0, s -> s.chart.pearls(), v -> {
            pearls.setValue(Component.literal(Integer.toString(v)));
            Cards.pop(pearls, 1.25f);
        });
        watch(0, s -> s.me.bag(), v -> bag.setValue(v == 0 ? Component.empty() : Cards.say("bag", v)));
        watch("calm", s -> s.chart.phase() == Phase.DAWN ? "dawn" : s.view.weather() > 0.7f ? "storm" : s.view.weather() > 0.25f ? "rain" : "calm",
                v -> sky.style(style -> style.backgroundTexture(Cards.picture("sky_" + v))));
        UIElement planks = Cards.box("planks");
        for (int i = 0; i < Voyage.PLANKS; i++) {
            int number = i;
            UIElement plank = Cards.box("plank");
            planks.addChild(plank);
            watch(true, s -> s.me.boat() < 0 || s.chart.planks().get(s.me.boat()) > number, v -> {
                if (!v) {
                    Cards.pop(plank, 1.5f);
                }
                Cards.toggle(plank, "gone", !v);
            });
        }
        root.addChild(planks);
        watch(false, s -> s.chart.phase() == Phase.STORM && s.me.boat() >= 0, v -> Cards.show(planks, v));
    }

    /** Under the middle: how tight the line is, and what it still stands; the throw's strength in the same place. */
    private void line() {
        UIElement slider = Cards.box("slider");
        UIElement frays = Cards.box("frays", Cards.box("frays_picture"));
        UIElement gauge = Cards.box("gauge", frays, slider);
        Label out = Cards.label("out");
        Label why = Cards.label("why");
        UIElement all = Cards.box("line", why, gauge, out);
        all.setId("line");
        root.addChild(all);
        watch(0, s -> s.mine.tackle().state == Tackle.State.FAST && s.line != null && s.line.state() == Tackle.State.FAST ? 2 : s.mine.power() >= 0f ? 1 : 0, v -> {
            Cards.show(all, v > 0);
            Cards.toggle(all, "throws", v == 1);
        });
        watch(0, s -> s.mine.power() >= 0f ? Math.round(s.mine.power() * RAIL * 4f) : s.line == null ? 0 : Math.round(Math.min(1f, s.line.strain() * FULL) * RAIL * 4f), v -> {
            slider.layout(l -> l.left(RAIL_X + v / 4f - 6.5f));
            Cards.toggle(slider, "shakes", v > FULL * RAIL * 4f);
        });
        watch(0, s -> s.line == null || s.mine.power() >= 0f ? 0 : Math.round(s.line.danger() * RAIL), v -> frays.layout(l -> l.width(v)));
        watch("", s -> s.line == null || s.mine.power() >= 0f || s.line.danger() < 0.12f ? "" : Fight.End.values()[s.line.by() + 1].name().toLowerCase(Locale.ROOT),
                v -> why.setValue(v.isEmpty() ? Component.empty() : Cards.say("danger." + v)));
        watch(0, s -> s.line == null ? 0 : Math.round(s.line.out()) * 100 + Math.round(s.chart.gear().line()),
                v -> out.setValue(Cards.say("out", v / 100, v % 100)));
    }

    /** At the bottom: the three lures in their tray. */
    private void lures() {
        UIElement tray = Cards.box("tray");
        for (LureKind kind : LureKind.values()) {
            int i = kind.ordinal();
            UIElement ring = Cards.box("chosen");
            ring.layout(l -> l.left(TRAY_X + TRAY_STEP * i - 5f));
            Label key = Cards.label("key", Component.literal(Integer.toString(i + 1)));
            key.layout(l -> l.left(TRAY_X + TRAY_STEP * i + 0.6f));
            tray.addChildren(ring, key);
            watch(false, s -> s.mine.tackle().lure == kind, v -> Cards.show(ring, v));
        }
        Label name = Cards.label("lure_name");
        tray.addChild(name);
        root.addChild(tray);
        watch(LureKind.BEAD, s -> s.mine.tackle().lure, v -> name.setValue(Cards.say("lure." + v.name().toLowerCase(Locale.ROOT))));
    }

    /** At the bottom right: how deep the lure hangs, and how deep the reel lets it. */
    private void depth() {
        UIElement shut = Cards.box("shut");
        UIElement hangs = Cards.box("hangs");
        Label number = Cards.label("number");
        root.addChild(Cards.box("depth", shut, hangs, number));
        float deepest = Voyage.deepest(Voyage.STEPS);
        watch(0, s -> Math.round(Voyage.deepest(s.chart.step(Ware.REEL)) * 2f), v -> {
            float y = WELL_Y + WELL * v / 2f / deepest;
            shut.layout(l -> l.top(y).height(Math.max(0f, WELL_Y + WELL + 2f - y)));
        });
        watch(0, s -> Math.round(s.mine.depth() * 8f), v -> {
            float y = WELL_Y + WELL * v / 8f / deepest;
            hangs.layout(l -> l.top(y - 6f));
            number.layout(l -> l.top(y - 5f));
            number.setValue(Component.literal(half(Math.round(v / 4f))));
        });
        watch(LureKind.BEAD, s -> s.mine.tackle().lure, v -> hangs.style(style -> style.backgroundTexture(Cards.picture("tackle/" + v.name().toLowerCase(Locale.ROOT)))));
    }

    static String half(int halves) {
        return halves / 2 + (halves % 2 == 0 ? "" : ".5");
    }

    /** In the middle: a dot, what the hand's key does, what one is told, and what one does not know yet. */
    private void middle() {
        UIElement dot = Cards.box("dot");
        UIElement strikes = Cards.box("strikes");
        Label word = Cards.label("word");
        UIElement words = Cards.box("words", word);
        Label left = Cards.label("offered");
        Label right = Cards.label("offered");
        UIElement leftKey = Cards.box("mouse left");
        UIElement offer = Cards.box("offer", leftKey, left, Cards.box("mouse right"), right);
        Label lesson = Cards.label("taught");
        UIElement lessons = Cards.box("lesson", lesson);
        UIElement leaving = Cards.box("leaving");
        UIElement hold = Cards.box("hold", leaving);
        root.addChildren(dot, strikes, words, offer, lessons, hold);
        watch(false, s -> s.view.notices.isBitten(), v -> {
            Cards.show(strikes, v);
            if (v) {
                Cards.pop(strikes, 0.4f);
            }
        });
        watch(Angling.Offer.NONE, s -> s.view.notices.card() != null && s.me.boat() < 0 ? Angling.Offer.NONE : s.mine.offer(s.view, s.me), v -> {
            Cards.show(offer, v != Angling.Offer.NONE);
            boolean both = v == Angling.Offer.GIVE;
            Cards.show(leftKey, both);
            Cards.show(left, both);
            left.setValue(both ? Cards.say("offer.reel") : Component.empty());
            right.setValue(v == Angling.Offer.NONE ? Component.empty() : Cards.say("offer." + v.name().toLowerCase(Locale.ROOT)));
        });
        watch(null, s -> Lessons.now(s.view, s.me, s.mine.tackle(), s.mine.offer(s.view, s.me)), (Lessons.Lesson v) -> {
            Cards.show(lessons, v != null);
            lesson.setValue(v == null ? Component.empty() : Cards.say("lesson." + v.name().toLowerCase(Locale.ROOT), v.with()));
        });
        watch(null, s -> s.view.notices.isBitten() ? new Notices.Word("bites", 2) : s.view.notices.word(), (Notices.Word v) -> {
            Cards.show(words, v != null);
            if (v != null) {
                word.setValue(Cards.say("say." + v.key(), v.with()));
                Cards.toggle(word, "bad", v.tone() == 1);
                Cards.toggle(word, "good", v.tone() == 2);
                Cards.pop(word, 1.3f);
            }
        });
        watch(0, s -> Math.round(Math.clamp(s.mine.leaving(), 0f, 1f) * 20f), v -> {
            Cards.show(hold, v > 3);
            leaving.layout(l -> l.widthPercent(v * 5f));
        });
    }

    /** To the right: what somebody has just landed, on a label. */
    private void card() {
        Label name = Cards.label("tag_name");
        Label numbers = Cards.label("tag_numbers");
        Label by = Cards.label("tag_by");
        Label tag = Cards.label("ribbon_word");
        UIElement ribbon = Cards.box("ribbon", tag);
        UIElement picture = Cards.box("tag_picture");
        UIElement card = Cards.box("tag", picture, name, numbers, by, ribbon);
        card.setId("catch");
        root.addChild(card);
        watch(null, s -> s.view.notices.card(), (Notices.Card v) -> {
            Cards.show(card, v != null);
            if (v != null) {
                Cards.show(ribbon, v.isNew() || v.record());
                tag.setValue(Cards.say(v.isNew() ? "new" : "record"));
                Cards.picture(picture, v.kind(), true);
                name.setValue(Cards.name(v.kind()));
                numbers.setValue(Cards.say("numbers", Cards.kilos(Fish.weight(v.kind(), v.size())), Math.round(v.kind().body.length() * v.size() * 100)));
                by.setValue(v.mine() ? Cards.say("yours") : Cards.say("by", v.by()));
                Cards.pop(card, 0.7f);
            }
        });
    }

    /** At the top: how much the Old One has left. */
    private void old() {
        UIElement left = Cards.box("old_left", Cards.box("old_picture"));
        UIElement all = Cards.box("old", left, Cards.label("old_name", Cards.say("old")));
        root.addChild(all);
        watch(-1, s -> s.view.old.now() == null || s.view.old.now().who() < 0 ? -1 : Math.round(s.view.old.now().stamina() * OLD), v -> {
            Cards.show(all, v >= 0);
            left.layout(l -> l.width(Math.max(0, v)));
        });
    }
}
