package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb.Phase;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Vitals;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What a player in the arena is told: their health and strength, the seals, and which key does something now. */
final class ColossusHud {

    /** Pictures of the ring from empty to full, how many beside one another, and how large each is. */
    private static final int RINGS = 32;

    private static final int COLUMNS = 8;
    private static final int RING = 96;
    /** The stroke that shows the health: its picture, and how wide it is drawn. */
    private static final int STROKE_WIDE = 512;

    private static final int STROKE_HIGH = 32;
    private static final float BAR = 132;

    /** Ticks the name stands there for whoever comes in, and the last words; and when these begin. */
    private static final int NAMED = 110;

    private static final int LAST_WORDS = 500;
    private static final int RESTS_AFTER = 60;

    private final ESComponent on;

    private final UIElement health = box("health");
    private final UIElement gauge = box("gauge");
    private final UIElement ring = box("ring");
    private final UIElement charge = box("charge");
    private final List<UIElement> seals = new ArrayList<>();
    private final List<UIElement> lights = new ArrayList<>();
    private final Label warns = label("warns");
    private final Label key = label("key");
    private final Label says = label("says");
    private final UIElement prompt = box("prompt", box("cap", key), says);
    private final UIElement veil = box("veil");
    private final UIElement title = box("card", box("title_picture"), label("name"));
    private final Label time = label("line");
    private final Label best = label("line");
    private final UIElement rests = box("card", box("rests_picture"), label("name"), time, best, label("again"));

    private int strength = -1;
    private int raised = -1;
    private int well = -1;
    private String told = "";
    private String warned = "";
    private int downs = -1;
    private int dark;
    private int there;
    private int lies;

    private ColossusHud(ESComponent on) {
        this.on = on;
    }

    static UI build(ESComponent on) {
        ColossusHud hud = new ColossusHud(on);
        UIElement row = box("seals");
        for (int i = 0; i < 3; i++) {
            UIElement light = box("light");
            UIElement seal = box("seal", box("mirror"), light, box("blossom"));
            hud.lights.add(light);
            hud.seals.add(seal);
            row.addChild(seal);
        }
        UIElement root = box(
                "hud", hud.veil, row, hud.title, hud.rests, box("middle", hud.warns), hud.gauge,
                box("bar", hud.health), box("under", hud.prompt));
        hud.gauge.addChildren(box("dish"), hud.ring, hud.charge);
        name(hud.title, "title");
        name(hud.rests, "won");
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addEventListener(UIEvents.TICK, event -> hud.tick());
        return UI.of(root, Stylesheet.parse(LSS));
    }

    private static void name(UIElement card, String text) {
        for (UIElement each : card.getChildren()) {
            if (each instanceof Label label && label.hasClass("name")) {
                label.setValue(say(text));
            } else if (each instanceof Label label && label.hasClass("again")) {
                label.setValue(say("again"));
            }
        }
    }

    private void tick() {
        KitComponent kit = on.owner().tree().root().getComponent(KitComponent.class);
        ArenaComponent arena = kit == null ? null : kit.arena();
        if (arena == null || !arena.isReady()) {
            return;
        }
        Climb c = kit.mover().climb();
        gauges(kit, c, arena.isWon());
        seals(arena, c);
        says(arena, c);
        cards(kit, arena);
        if (downs >= 0 && kit.downs() > downs) {
            dark = 12;
        }
        downs = kit.downs();
        toggle(veil, "dark", dark > 0);
        dark = Math.max(0, dark - 1);
    }

    private void gauges(KitComponent kit, Climb c, boolean won) {
        int now = Math.round(kit.health() / Vitals.WHOLE * 100f);
        if (now != well) {
            well = now;
            health.layout(layout -> layout.width(BAR * now / 100f));
            health.style(style -> style.backgroundTexture(picture("health")
                    .setSprite(0, 0, Math.max(1, STROKE_WIDE * now / 100), STROKE_HIGH)
                    .setColor(now < 35 ? 0xFFF0543C : 0xFFF3EDDD)));
        }
        toggle(health.getParent(), "hidden", won);
        toggle(gauge, "hidden", won || c.grip >= Tuning.GRIP && c.charge == 0 && c.phase != Phase.CLIMB);
        int grip = Math.round(c.grip / Tuning.GRIP * (RINGS - 1));
        if (grip != strength) {
            strength = grip;
            int color = grip > RINGS / 2 ? 0xFFC6EE82 : grip > RINGS / 4 ? 0xFFF7C855 : 0xFFF0543C;
            ring.style(style -> style.backgroundTexture(picture("ring")
                    .setSprite(grip % COLUMNS * RING, grip / COLUMNS * RING, RING, RING)
                    .setColor(color)));
        }
        toggle(gauge, "tired", c.grip < Tuning.GRIP / 4);
        if (c.charge != raised) {
            raised = c.charge;
            float part = c.charge / (float) Tuning.CHARGE_TICKS;
            charge.lss("transform", "scale(" + Math.max(0.02f, part) + ")");
            toggle(charge, "full", c.charge == Tuning.CHARGE_TICKS);
        }
    }

    private void seals(ArenaComponent arena, Climb c) {
        Seals all = arena.health();
        int near = near(arena, c);
        for (int i = 0; i < seals.size(); i++) {
            UIElement seal = seals.get(i);
            boolean broken = all.isBroken(i);
            toggle(seal, "broken", broken);
            toggle(seal, "shut", !broken && !all.isOpen(i));
            toggle(seal, "near", i == near && !broken);
            float left = broken || !all.isOpen(i) ? 0f : 0.25f + 0.75f * all.left(i) / Seals.WHOLE;
            lights.get(i).lss("opacity", Float.toString(left));
        }
    }

    /** The seal within reach of the sword, or −1. */
    private static int near(ArenaComponent arena, Climb c) {
        var player = Minecraft.getInstance().player;
        var chest = player.position().subtract(arena.origin()).toVector3f().add(0f, Tuning.CHEST, 0f);
        for (int i = 0; i < arena.seals().size(); i++) {
            var mark = arena.seals().get(i);
            if (arena.frame(arena.clock()).toArena(mark.bone(), mark.at(), new Vector3f()).distance(chest)
                    < Tuning.STRIKE_REACH) {
                return i;
            }
        }
        return -1;
    }

    private void says(ArenaComponent arena, Climb c) {
        Options keys = Minecraft.getInstance().options;
        boolean shaken = c.on() && arena.shaking(arena.clock() + 6, c.bone) > Tuning.SHAKEN;
        warn(shaken && !arena.isWon() ? "hold" : "");
        int near = near(arena, c);
        if (arena.isWon()) {
            tell(null, "");
        } else if (shaken) {
            tell(keys.keyUse, "hold_key");
        } else if (near >= 0 && arena.health().isOpen(near)) {
            tell(keys.keyAttack, "strike");
        } else if (near >= 0 && !arena.health().isBroken(near)) {
            tell(null, "shut");
        } else if (c.phase == Phase.CLIMB && c.grip < 0.4f * Tuning.GRIP) {
            tell(null, "rest");
        } else if (c.phase == Phase.CLIMB) {
            tell(keys.keyJump, "hop");
        } else if (!c.on() && arena.timeline().at(arena.clock()).clip().equals("sleep")) {
            tell(null, "asleep");
        } else if (!c.on()) {
            tell(null, "climb");
        } else {
            tell(null, "");
        }
    }

    /** The name of it all for whoever comes in while it sleeps, and what there is to say once it does again. */
    private void cards(KitComponent kit, ArenaComponent arena) {
        String clip = arena.timeline().at(arena.clock()).clip();
        there = clip.equals("sleep") ? there + 1 : NAMED;
        toggle(title, "shown", there > 15 && there < NAMED);
        lies = clip.equals("dead") && arena.isWon() ? lies + 1 : 0;
        toggle(rests, "shown", lies > RESTS_AFTER && lies < RESTS_AFTER + LAST_WORDS);
        if (lies == RESTS_AFTER) {
            time.setValue(kit.downs() == 0
                    ? say("time_unhurt", clock(arena.freedIn()))
                    : say("time", clock(arena.freedIn()), kit.downs()));
            best.setValue(say("best", clock(arena.quickest())));
        }
    }

    private static String clock(int ticks) {
        return String.format(Locale.ROOT, "%d:%02d", ticks / 1200, ticks / 20 % 60);
    }

    private void warn(String what) {
        if (!what.equals(warned)) {
            warned = what;
            if (!what.isEmpty()) {
                warns.setValue(say(what));
            }
            toggle(warns, "shown", !what.isEmpty());
        }
    }

    private void tell(@Nullable KeyMapping press, String what) {
        if (!what.equals(told)) {
            told = what;
            toggle(prompt, "hidden", what.isEmpty());
            if (what.isEmpty()) {
                return;
            }
            toggle(prompt, "bare", press == null);
            key.setValue(press == null ? Component.empty() : press.getTranslatedKeyMessage());
            says.setValue(say(what));
        }
    }

    private static Component say(String key, Object... with) {
        return Component.translatable(ColossusExample.NS + ".ui." + key, with);
    }

    private static UIElement box(String classes, UIElement... inside) {
        UIElement element = new UIElement();
        element.addClasses(classes.split(" "));
        element.addChildren(inside);
        return element;
    }

    private static Label label(String classes) {
        Label label = new Label();
        label.addClasses(classes.split(" "));
        label.setValue(Component.empty());
        return label;
    }

    private static SpriteTexture picture(String name) {
        return SpriteTexture.of(ColossusExample.NS + ":textures/gui/" + name + ".png");
    }

    private static void toggle(UIElement element, String name, boolean on) {
        if (element.hasClass(name) != on) {
            if (on) {
                element.addClass(name);
            } else {
                element.removeClass(name);
            }
        }
    }

    private static final String LSS = """
            label { font: es_examples_colossus:brush; text-shadow: true; text-color: #f6f0e0; font-size: 10; height: 12; adaptive-width: true; vertical-align: center; }
            .hud { width: 100%; height: 100%; }
            .veil { position: absolute; left: 0; right: 0; top: 0; bottom: 0; background: rect(#ff000000); opacity: 0; transition: opacity 0.5 quad_out; }
            .veil.dark { opacity: 1; transition: opacity 0.05 linear; }

            .seals { position: absolute; left: 0; right: 0; top: 8; flex-direction: row; gap-all: 7; justify-content: center; }
            .seal { width: 23; height: 23; transition: transform 0.25 quad_out; }
            .seal.near { transform: scale(1.3); }
            .seal.shut { opacity: 0.62; }
            .mirror { position: absolute; left: 0; top: 0; width: 100%; height: 100%; background: sprite(es_examples_colossus:textures/gui/seal.png); transition: opacity 0.6 quad_out; }
            .light { position: absolute; left: 0; top: 0; width: 100%; height: 100%; background: sprite(es_examples_colossus:textures/gui/seal_light.png); opacity: 0; transition: opacity 0.3 quad_out; }
            .blossom { position: absolute; left: 0; top: 0; width: 100%; height: 100%; background: sprite(es_examples_colossus:textures/gui/seal_broken.png); opacity: 0; transform: rotate(-130deg) scale(0.1); transition: opacity 0.4 quad_out, transform 0.9 quad_out; }
            .seal.broken .mirror { opacity: 0; }
            .seal.broken .blossom { opacity: 1; transform: rotate(0deg) scale(1); }

            .middle { position: absolute; left: 0; right: 0; top: 25%; align-items: center; }
            .warns { font-size: 26; height: 30; text-color: #ffdf9a; opacity: 0; transition: opacity 0.2 quad_out; }
            .warns.shown { opacity: 1; }

            .gauge { position: absolute; left: 50%; top: 50%; margin-left: 30; margin-top: -30; width: 30; height: 30; transition: opacity 0.3 quad_out; }
            .gauge.hidden { opacity: 0; }
            .dish { position: absolute; left: 1; top: 1; width: 28; height: 28; background: sdf(#6a0c0c0e, 14); }
            .ring { position: absolute; left: 0; top: 0; width: 30; height: 30; }
            .charge { position: absolute; left: 9; top: 9; width: 12; height: 12; background: sdf(#e0f6f0e0, 6); transform: scale(0); }
            .charge.full { background: sdf(#ff8af4ff, 6); }

            .bar { position: absolute; left: 50%; margin-left: -66; bottom: 11; width: 132; height: 9; background: sprite(es_examples_colossus:textures/gui/bar.png); transition: opacity 0.6 quad_out; }
            .bar.hidden { opacity: 0; }
            .health { height: 9; width: 132; transition: width 0.2 quad_out; }

            .under { position: absolute; left: 0; right: 0; bottom: 22; align-items: center; }
            .prompt { flex-direction: row; gap-all: 5; align-items: center; height: 20; background: sprite(es_examples_colossus:textures/gui/wash.png); padding-horizontal: 26; transition: opacity 0.25 quad_out; }
            .prompt.hidden { opacity: 0; }
            .cap { height: 11; padding-horizontal: 4; background: sdf(#fff0e9d8, 3); }
            .cap label { text-color: #22201a; text-shadow: false; font-size: 9; height: 11; }
            .prompt.bare .cap { display: none; }

            .card { position: absolute; left: 6%; top: 9%; width: 200; padding-top: 14; padding-bottom: 26; background: sprite(es_examples_colossus:textures/gui/card.png); align-items: center; opacity: 0; transition: opacity 0.9 quad_out; }
            .card.shown { opacity: 1; transition: opacity 1.4 quad_out; }
            .title_picture { width: 79; height: 140; background: sprite(es_examples_colossus:textures/gui/title.png); }
            .rests_picture { width: 79; height: 140; background: sprite(es_examples_colossus:textures/gui/rests.png); }
            .name { font-size: 15; height: 19; }
            .line { font-size: 11; height: 14; text-color: #f4ecd8; }
            .again { font-size: 10; height: 15; text-color: #e6dcc4; }
            """;
}
