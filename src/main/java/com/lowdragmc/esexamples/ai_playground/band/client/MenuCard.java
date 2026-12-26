package com.lowdragmc.esexamples.ai_playground.band.client;

import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.button;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.picture;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.say;
import static com.lowdragmc.esexamples.ai_playground.band.client.Parts.toggle;

import com.lowdragmc.esexamples.ai_playground.band.Songs;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent;
import com.lowdragmc.esexamples.ai_playground.band.StageComponent.Phase;
import com.lowdragmc.esexamples.ai_playground.band.rules.Level;
import com.lowdragmc.esexamples.ai_playground.band.rules.Song;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Slider;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** What one asks the snail for: a song by its poster, how hard it shall be, and by how much one hears it late. */
final class MenuCard {

    /** What was chosen last, kept for the next time. */
    private static int song;
    private static Level level = Level.NORMAL;

    private final BandStage stage;
    private final Runnable closes;
    private final UIElement[] posters = new UIElement[Songs.IDS.size()];
    private final UIElement[] papers = new UIElement[Songs.IDS.size()];
    private final UIElement[] bests = new UIElement[Songs.IDS.size()];
    private final Label title = label("menu_title big");
    private final Label facts = label("menu_facts");
    private final Button[] levels = new Button[Level.values().length];
    private final Button starts = button("start", this::start);
    private final Label late = label("late");
    private final Slider slider = new Slider.Horizontal();
    private final Label state = label("menu_state");
    private String shows = "";

    final UIElement root = box("menu");

    MenuCard(BandStage stage, Runnable closes) {
        this.stage = stage;
        this.closes = closes;
        UIElement wall = box("wall");
        for (int i = 0; i < posters.length; i++) {
            int number = i;
            papers[i] = picture(Songs.IDS.get(i), "paper");
            bests[i] = box("bests");
            posters[i] = box("poster poster" + i, papers[i], picture("pin", "pin"));
            posters[i].setId("poster_" + Songs.IDS.get(i));
            posters[i].addEventListener(UIEvents.CLICK, event -> choose(number));
            wall.addChild(box("column", posters[i], bests[i]));
        }
        UIElement how = box("levels");
        for (Level each : Level.values()) {
            levels[each.ordinal()] = button("level." + each.id(), () -> choose(each));
            how.addChild(levels[each.ordinal()]);
        }
        starts.addClass("main");
        slider.sliderStyle(style -> style.trackSize(3).handleSize(8).sliderStep(5f));
        slider.addClass("late_slider");
        slider.setRange(-Settings.MOST, Settings.MOST);
        slider.setValue((float) Settings.late());
        slider.setOnValueChanged(value -> {
            Settings.late(Math.round(value));
            tells();
        });
        slider.setId("late");
        UIElement keys = box("keys");
        BandKeys.LANES.forEach(key -> keys.addChild(cap(key)));
        keys.addChild(label("keys_what", say("keys.strings")));
        UIElement space = cap(BandKeys.CROAK);
        space.addClass("wide_cap");
        keys.addChildren(space, label("keys_what", say("keys.croak")));
        root.addChild(box("menu_card",
                picture("sign", "logo"), wall,
                box("about", title, facts),
                box("choice", how, starts, button("leave", closes)),
                state,
                box("foot", keys, box("lates", late, slider))));
        tells();
    }

    static UIElement cap(KeyMapping key) {
        Label name = label("cap_name",
                Component.literal(key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT)));
        return box("cap", name);
    }

    private void tells() {
        int by = Settings.late();
        late.setValue(say("late", (by > 0 ? "+" : "") + by));
    }

    private void choose(int number) {
        if (canChoose() && song != number) {
            song = number;
            stage.effects().tell("ui_pick", 0.6f);
            Parts.pop(papers[number], 1.10f, 0.25f);
        }
    }

    private void choose(Level to) {
        if (level != to) {
            level = to;
            stage.effects().tell("ui_pick", 0.4f, 0.9f + 0.15f * to.ordinal());
        }
    }

    private boolean canChoose() {
        return stage.stage().phase() != Phase.OPENING;
    }

    private void start() {
        if (stage.stage().canJoin()) {
            stage.join(level);
        } else if (stage.stage().canStart()) {
            stage.start(song, level);
        }
    }

    /** @return whether the menu has a use for {@code key} */
    boolean key(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> choose(Math.floorMod(song - 1, posters.length));
            case GLFW.GLFW_KEY_RIGHT -> choose((song + 1) % posters.length);
            case GLFW.GLFW_KEY_UP -> choose(Level.values()[Math.min(level.ordinal() + 1, levels.length - 1)]);
            case GLFW.GLFW_KEY_DOWN -> choose(Level.values()[Math.max(level.ordinal() - 1, 0)]);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> start();
            default -> {
                return false;
            }
        }
        return true;
    }

    void refresh(boolean shown) {
        LocalPlayer self = BandStage.self();
        if (!shown || self == null) {
            stage.preview(-1);
            return;
        }
        StageComponent on = stage.stage();
        boolean joins = on.phase() == Phase.OPENING;
        if (joins) {
            song = on.songNumber();
        }
        boolean free = on.canStart() || on.phase() == Phase.BOWS || on.phase() == Phase.BOOED;
        stage.preview(free ? song : -1);
        toggle(starts, "off", !on.canStart() && !on.canJoin());
        StringBuilder now = new StringBuilder().append(song).append(level).append(on.phase()).append(on.canStart());
        for (int i = 0; i < posters.length; i++) {
            now.append(on.best(self.getUUID(), i, level)).append(',');
        }
        if (now.toString().equals(shows)) {
            return;
        }
        shows = now.toString();
        for (int i = 0; i < posters.length; i++) {
            toggle(posters[i], "chosen", i == song);
            toggle(posters[i], "other", i != song);
            bests[i].clearAllChildren();
            bests[i].addChild(Parts.stars("small", Parts.stars(on.best(self.getUUID(), i, level), i, level)));
        }
        for (Level each : Level.values()) {
            toggle(levels[each.ordinal()], "chosen_level", each == level);
        }
        Song what = Songs.of(song);
        title.setValue(Parts.song(song));
        int best = on.best(self.getUUID(), song, level);
        facts.setValue(best > 0
                ? say("facts_best", Math.round(what.bpm()), Parts.clock(what.length()), what.chart(level).size(), Parts.points(best))
                : say("facts", Math.round(what.bpm()), Parts.clock(what.length()), what.chart(level).size()));
        starts.setText(say(joins ? "join" : "start"));
        String who = on.players().stream().filter(each -> !each.hasLeft()).map(each -> each.name()).collect(Collectors.joining(", "));
        state.setValue(joins ? say("state.joins", who) : on.phase() == Phase.PLAYING ? say("state.plays", who) : say("tip." + level.id()));
    }

    static final String LSS = """
            .menu { position: absolute; left: 0; top: 0; height: 100%; padding-left: 10; justify-content: center; }
            .menu_card { width: 296; align-items: center; gap-all: 3; }
            .logo { width: 186; height: 42; }
            .wall { flex-direction: row; gap-all: 9; }
            .column { align-items: center; gap-all: 2; }
            .poster { width: 81; height: 108; transition: transform 0.18 quad_out, opacity 0.18 quad_out; }
            .paper { width: 100%; height: 100%; }
            .pin { position: absolute; left: 36; top: -3; width: 10; height: 10; }
            .poster0 { transform: rotate(-1.5deg); }
            .poster1 { transform: rotate(0.8deg); }
            .poster2 { transform: rotate(-0.6deg); }
            .poster.other { opacity: 0.62; }
            .poster.other:hover { opacity: 0.95; }
            .poster.chosen { transform: scale(1.05); }
            .bests { height: 11; background: sdf(#9014121a, 4); padding-horizontal: 3; }
            .tight .menu_card { gap-all: 2; } .tight .poster { width: 66; height: 88; } .tight .logo { width: 146; height: 33; } .tight .pin { left: 28; }
            .small .star { width: 10; height: 10; }
            .about { width: 100%; align-items: center; background: sdf(#b014121a, 4); padding-all: 3; }
            .menu_title { font-size: 12; height: 13; width: 100%; horizontal-align: center; text-color: #ffc43d; }
            .menu_facts { font-size: 7; height: 9; width: 100%; horizontal-align: center; }
            .choice { flex-direction: row; gap-all: 5; align-items: center; justify-content: center; }
            .levels { flex-direction: row; gap-all: 2; }
            .chosen_level { base-background: sdf(#f0b06a1c, 4, 1, #ffffc43d); hover-background: sdf(#f0b06a1c, 4, 1, #ffffc43d); }
            .menu_state { width: 100%; font-size: 7; height: 11; horizontal-align: center; text-color: #d8e8c8; background: sdf(#9014121a, 4); }
            .foot { flex-direction: row; width: 100%; justify-content: space-between; align-items: center; background: sdf(#9014121a, 4); padding-all: 3; }
            .keys { flex-direction: row; gap-all: 2; align-items: center; }
            .cap { height: 11; min-width: 11; padding-horizontal: 3; background: sdf(#fff6e8c3, 2.5, 1, #ff14121a); align-items: center; }
            .cap_name { adaptive-width: true; height: 11; font-size: 7; text-color: #2a2028; horizontal-align: center; }
            .keys_what { adaptive-width: true; font-size: 7; height: 11; margin-left: 1; margin-right: 3; }
            .lates { width: 82; }
            .late { font-size: 6; height: 7; width: 100%; horizontal-align: center; }
            .late_slider { width: 100%; height: 9; }
            .late_slider .__slider_track__ { background: sdf(#80f6e8c3, 2); }
            .late_slider .__slider_fill__ { background: sdf(#ffc87a2a, 2); }
            .late_slider .__slider_handle__ { base-background: sdf(#ffffc43d, 4, 1, #ff14121a); hover-background: sdf(#ffffe08a, 4, 1, #ff14121a);
                pressed-background: sdf(#fff0812b, 4, 1, #ff14121a); height: 8; padding-horizontal: 0; }
            """;
}
