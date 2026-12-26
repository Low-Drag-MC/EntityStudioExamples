package com.lowdragmc.esexamples.ai_playground.gravity.client;

import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.box;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.label;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.paint;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.picture;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.pop;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.say;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.show;
import static com.lowdragmc.esexamples.ai_playground.gravity.client.Paper.toggle;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Wave;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * What a player sees over the room: how whole they are and their guns below, the wave, the points and which side is down
 * above, and in the middle where they aim, what they hit and what there is to say. When it is over, the {@link Slip}.
 */
final class Hud {

    private static final int KILLS = 5;
    private static final int CHARGE_FRAMES = 24;
    private static final int CHARGE_SIDE = 64;
    /** How high the vase stands in its picture, of 40. */
    private static final float VASE = 40f;

    private final ESComponent hud;

    private final UIElement hurt = picture("hurt", "whole");
    private final UIElement crazed = picture("crazed", "whole");
    private final UIElement from = picture("from", "from");

    private final UIElement cross = picture("cross", "cross");
    private final UIElement charge = box("charge");
    private final UIElement aim = box("aim");
    private final Label aimed = label("aimed big");
    private final UIElement mark = box("mark");

    private final UIElement[] net = new UIElement[Side.values().length];
    private final Label wave = label("wave big");
    private final Label left = label("left big");
    private final Label points = label("points big");
    private final UIElement top = box("top");

    private final UIElement boss = box("boss");
    private final UIElement[] cracks = new UIElement[Math.round(FoeKind.GENERAL.health())];

    private final UIElement full = box("full", picture("vase_full", "vase_picture low"));
    private final UIElement crazing = box("vase_picture");
    private final Label health = label("health big");
    private final UIElement vase = box("vase", picture("vase_empty", "vase_picture"), full, crazing);
    private final UIElement whole = box("bottom_left", vase, health);

    private final UIElement[] cards = new UIElement[Weapon.values().length];
    private final UIElement[] ready = new UIElement[Weapon.values().length];
    private final UIElement guns = box("guns");

    private final Label[] kills = new Label[KILLS];
    private final Label atOnce = label("at_once big");

    private final Label words = label("words big");
    private final Label under = label("under big");
    private final UIElement middle = box("middle", box("brush", words), under);

    private final Slip slip = new Slip();
    private final UIElement play = box("whole");
    private final UIElement root = box("whole", hurt, crazed, play, slip.root);

    private int shownHealth = -1;
    private int shownCracked = -1;
    private int shownCharge = -1;
    private int shownPoints = -1;
    private int shownCracks = -1;
    private int shownMark;
    private int shownAtOnce;
    @Nullable
    private Side shownDown;
    @Nullable
    private Side shownAim;
    @Nullable
    private Weapon shownGun;
    private final int[] shownReady = new int[Weapon.values().length];
    @Nullable
    private Notices.Words said;
    private int shownHurt;

    private Hud(ESComponent hud) {
        this.hud = hud;
        UIElement cube = box("net");
        // the crate unfolded, seen from inside: the ceiling, the four walls, the floor
        int[][] places = {{1, 2}, {1, 0}, {1, 1}, {3, 1}, {0, 1}, {2, 1}};
        for (Side side : Side.values()) {
            UIElement tile = box("tile", picture("down", "arrow"));
            paint(tile, "tile", 0xFF000000 | Parts.colour(side));
            int[] place = places[side.ordinal()];
            tile.layout(layout -> layout.left(place[0] * 8.5f).top(place[1] * 8.5f));
            net[side.ordinal()] = tile;
            cube.addChild(tile);
        }
        top.addChildren(cube, box("standing", wave, left), points);
        UIElement row = box("cracks");
        for (int i = 0; i < cracks.length; i++) {
            cracks[i] = picture("urn_whole", "crack");
            row.addChild(cracks[i]);
        }
        boss.addChildren(picture("general", "portrait"), box("boss_words", label("boss_name big", say("hud.general")), row));
        for (Weapon weapon : Weapon.values()) {
            int i = weapon.ordinal();
            String name = weapon.name().toLowerCase();
            ready[i] = box("ready");
            ready[i].lss("background", String.format("sdf(#ff%06x, 1)", Colours.of(weapon)));
            cards[i] = box("card",
                    box("key", label("key_text", Component.literal(String.valueOf(i + 1)))),
                    picture("gun_" + name, "gun"),
                    box("card_words", label("gun_name big", say("gun." + name)), box("bar", ready[i])));
            guns.addChild(cards[i]);
            shownReady[i] = -1;
        }
        UIElement list = box("kills");
        for (int i = 0; i < KILLS; i++) {
            kills[i] = label("kill big");
            show(kills[i], false);
            list.addChild(kills[i]);
        }
        play.addChildren(
                box("whole centred", from), box("whole centred", charge), box("whole centred", aim), box("whole centred", cross),
                box("whole centred", mark), box("whole centred", aimed), top, boss, whole, guns, list,
                box("whole centred", atOnce), middle);
        for (UIElement each : List.of(hurt, crazed, from, aim, aimed, mark, charge, left, boss, crazing, middle, atOnce)) {
            show(each, false);
        }
        aimed.setValue(say("hud.aim"));
        root.addEventListener(UIEvents.TICK, event -> refresh());
    }

    static UI build(ESComponent hud) {
        return UI.of(
                new Hud(hud).root,
                StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.MODERN),
                Stylesheet.parse(STYLE + Slip.STYLE));
    }

    private void refresh() {
        KitComponent kit = hud.hostEntity() == null ? null : ESEntityRuntime.find(hud.hostEntity(), KitComponent.class);
        ArenaComponent arena = kit == null ? null : kit.arena();
        boolean there = arena != null && kit.shown() instanceof KitLook;
        if (!show(play, there && !arena.phase().isOver())) {
            slip.refresh(there ? arena : null);
            if (!there) {
                show(hurt, false);
                show(crazed, false);
                return;
            }
        } else {
            slip.refresh(null);
        }
        KitLook look = (KitLook) kit.shown();
        Notices notices = look.notices();
        whole(kit, notices);
        aim(kit, look, arena, notices);
        standing(look, arena);
        guns(kit, look);
        said(kit, arena, notices);
    }

    /** How whole the player is, and what has just taken from that. */
    private void whole(KitComponent kit, Notices notices) {
        int now = kit.isUp() ? (int) Math.ceil(kit.health()) : 0;
        if (now != shownHealth) {
            if (now > shownHealth && shownHealth >= 0) {
                pop(vase, 1.25f, 0.35f);
            } else if (now < shownHealth) {
                pop(health, 1.3f, 0.25f);
            }
            shownHealth = now;
            health.setValue(Component.literal(String.valueOf(now)));
            toggle(health, "low", now <= 35);
            full.layout(layout -> layout.height(VASE * now / KitComponent.HEALTH));
            int cracked = now > 75 ? 0 : now > 50 ? 1 : now > 25 ? 2 : 3;
            if (cracked != shownCracked) {
                shownCracked = cracked;
                if (cracked > 0) {
                    paint(crazing, "vase_cracks" + cracked, 0xFFFFFFFF);
                }
                show(crazing, cracked > 0);
            }
            float little = Math.clamp((40f - now) / 32f, 0f, 1f);
            if (show(crazed, little > 0f)) {
                crazed.lss("opacity", String.valueOf(little));
            }
        }
        int hurts = Math.round(notices.hurt() * 20);
        if (hurts != shownHurt) {
            shownHurt = hurts;
            String strength = String.valueOf(hurts / 20f);
            if (show(hurt, hurts > 0)) {
                hurt.lss("opacity", strength);
            }
            if (show(from, hurts > 0)) {
                from.lss("opacity", strength);
                from.lss("transform", "rotate(" + Math.round(notices.hurtFrom()) + ")");
            }
        }
    }

    private void aim(KitComponent kit, KitLook look, ArenaComponent arena, Notices notices) {
        show(cross, kit.isUp());
        Side side = kit.isUp() && arena.isCharged() ? look.aimed() : null;
        side = side == arena.down() ? null : side;
        if (side != shownAim) {
            shownAim = side;
            show(aim, side != null);
            show(aimed, side != null);
            if (side != null) {
                paint(aim, "aim", 0xFF000000 | Colours.paler(Parts.colour(side), 0.35f));
                pop(aim, 1.35f, 0.15f);
            }
        }
        // the room takes a moment before another panel answers
        int filled = arena.isCharged() || arena.phase() == Match.Phase.IDLE ? CHARGE_FRAMES : (int) (look.charge() * CHARGE_FRAMES);
        if (filled != shownCharge) {
            shownCharge = filled;
            if (show(charge, filled < CHARGE_FRAMES)) {
                charge.style(style -> style.backgroundTexture(
                        picture("charge").setSprite(filled * CHARGE_SIDE, 0, CHARGE_SIDE, CHARGE_SIDE)));
            }
        }
        int hit = !notices.isHit() ? 0 : notices.isKill() ? 2 : 1;
        if (hit != shownMark) {
            shownMark = hit;
            if (show(mark, hit > 0)) {
                paint(mark, hit == 2 ? "kill" : "hit", 0xFFFFFFFF);
                pop(mark, hit == 2 ? 1.6f : 1.25f, 0.16f);
            }
        }
    }

    private void standing(KitLook look, ArenaComponent arena) {
        if (arena.down() != shownDown) {
            shownDown = arena.down();
            for (Side side : Side.values()) {
                toggle(net[side.ordinal()], "now", side == shownDown);
            }
        }
        Component now = say("hud.wave", arena.wave(), Wave.ALL.size());
        if (!now.equals(wave.getValue())) {
            wave.setValue(now);
        }
        Component still = arena.phase() == Match.Phase.WAVE ? say("hud.left", arena.left()) : Component.empty();
        if (!still.equals(left.getValue())) {
            left.setValue(still);
            show(left, arena.phase() == Match.Phase.WAVE);
        }
        if (arena.points() != shownPoints) {
            if (arena.points() > shownPoints && shownPoints >= 0) {
                pop(points, 1.25f, 0.2f);
            }
            shownPoints = arena.points();
            points.setValue(Component.literal(Paper.points(shownPoints)));
        }
        GeneralLook general = look.room() == null ? null : look.room().general();
        if (show(boss, general != null)) {
            int fallen = general.cracks();
            if (fallen != shownCracks) {
                shownCracks = fallen;
                for (int i = 0; i < cracks.length; i++) {
                    boolean broken = i < fallen;
                    if (cracks[i].hasClass("broken") != broken) {
                        toggle(cracks[i], "broken", broken);
                        paint(cracks[i], broken ? "urn_broken" : "urn_whole", 0xFFFFFFFF);
                        pop(cracks[i], 2.2f, 0.5f);
                    }
                }
            }
        }
    }

    private void guns(KitComponent kit, KitLook look) {
        Weapon now = kit.isUp() ? look.inHand() : null;
        if (now != shownGun) {
            shownGun = now;
            for (Weapon weapon : Weapon.values()) {
                toggle(cards[weapon.ordinal()], "held", weapon == now);
            }
        }
        for (Weapon weapon : Weapon.values()) {
            int i = weapon.ordinal();
            int part = Math.round(look.ready(weapon) * 24);
            if (part != shownReady[i]) {
                shownReady[i] = part;
                ready[i].layout(layout -> layout.widthPercent(100f * part / 24));
            }
        }
    }

    private void said(KitComponent kit, ArenaComponent arena, Notices notices) {
        List<Notices.Kill> now = new ArrayList<>(notices.kills());
        for (int i = 0; i < KILLS; i++) {
            Notices.Kill kill = i < now.size() ? now.get(i) : null;
            if (show(kills[i], kill != null)) {
                Component text = say(kill.fell() ? "hud.fell" : "hud.killed", kill.points());
                if (!text.equals(kills[i].getValue())) {
                    kills[i].setValue(text);
                    toggle(kills[i], "fell", kill.fell());
                }
            }
        }
        int many = notices.atOnce();
        if (many != shownAtOnce) {
            if (show(atOnce, many > 1)) {
                atOnce.setValue(say("hud.at_once", many));
                pop(atOnce, 1.5f, 0.3f);
            }
            shownAtOnce = many;
        }
        if (notices.middle() != said) {
            said = notices.middle();
            if (show(middle, said != null)) {
                words.setValue(said.text());
                words.lss("text-color", String.format("#%08x", said.colour()));
                if (show(under, said.under() != null)) {
                    under.setValue(said.under());
                }
                pop(middle, 1.18f, 0.22f);
            }
        }
    }

    private static final String STYLE = """
            text, label { text-shadow: false; text-color: #fff4dc; font-size: 8; height: 10; vertical-align: center; }
            .big { font: es_examples_gravity:sign; }
            .whole { position: absolute; left: 0; top: 0; width: 100%; height: 100%; }
            .centred { align-items: center; justify-content: center; }

            .cross { width: 22; height: 22; }
            .aim { width: 34; height: 34; }
            .aimed { position: absolute; top: 50%; margin-top: 20; left: 0; width: 100%; horizontal-align: center; font-size: 9; height: 11; text-shadow: true; }
            .charge { width: 30; height: 30; opacity: 0.85; }
            .mark { width: 26; height: 26; }
            .from { width: 150; height: 150; }

            .top { position: absolute; top: 6; left: 50%; margin-left: -88; width: 176; height: 36; flex-direction: row; align-items: center;
                padding-horizontal: 11; background: sprite(es_examples_gravity:textures/gui/plaque.png, 0,0,64,64, 14,14,14,14, #ffffff); }
            .net { width: 34; height: 26; }
            .tile { position: absolute; width: 8; height: 8; opacity: 0.62; }
            .tile.now { opacity: 1; transform: scale(1.4); z-index: 2; }
            .arrow { width: 100%; height: 100%; opacity: 0; }
            .tile.now .arrow { opacity: 1; }
            .standing { flex: 1; align-items: center; }
            .wave { width: 100%; horizontal-align: center; font-size: 10; height: 12; }
            .left { width: 100%; horizontal-align: center; font-size: 8; height: 10; text-color: #b9c6ea; }
            .points { width: 48; height: 16; horizontal-align: right; font-size: 13; text-color: #ffd27a; }

            .boss { position: absolute; top: 44; left: 50%; margin-left: -62; width: 124; height: 38; flex-direction: row; align-items: center; gap-all: 5;
                padding-horizontal: 8; background: sprite(es_examples_gravity:textures/gui/plaque.png, 0,0,64,64, 14,14,14,14, #ffd0c4); }
            .portrait { width: 34; height: 34; }
            .boss_words { flex: 1; gap-all: 1; }
            .boss_name { width: 100%; font-size: 10; height: 12; text-color: #ffb49c; horizontal-align: center; }
            .cracks { width: 100%; flex-direction: row; justify-content: center; gap-all: 4; }
            .crack { width: 17; height: 17; }

            .bottom_left { position: absolute; left: 12; bottom: 10; flex-direction: row; align-items: flex-end; gap-all: 4; }
            .vase { width: 31; height: 40; }
            .vase_picture { position: absolute; left: 0; top: 0; width: 31; height: 40; }
            .vase_picture.low { top: auto; bottom: 0; }
            .full { position: absolute; left: 0; bottom: 0; width: 31; height: 40; overflow: hidden; }
            .health { width: 44; height: 22; font-size: 20; text-shadow: true; }
            .health.low { text-color: #ff6a54; }

            .guns { position: absolute; left: 50%; margin-left: -118; width: 236; bottom: 8; height: 34; flex-direction: row; align-items: flex-end; justify-content: center; gap-all: 4; }
            .card { width: 56; height: 24; flex-direction: row; align-items: center; justify-content: center; opacity: 0.7; gap-all: 3; padding-horizontal: 4;
                background: sdf(#900d1430, 5); }
            .card.held { width: 116; height: 34; opacity: 1; padding-horizontal: 8;
                background: sprite(es_examples_gravity:textures/gui/plaque.png, 0,0,64,64, 14,14,14,14, #ffffff); }
            .key { width: 9; height: 9; background: sprite(es_examples_gravity:textures/gui/key.png); }
            .key_text { width: 100%; height: 100%; horizontal-align: center; font-size: 6; text-color: #1e368c; }
            .gun { width: 36; height: 18; }
            .held .key { display: none; }
            .held .gun { width: 48; height: 24; }
            .card_words { display: none; flex: 1; gap-all: 2; }
            .held .card_words { display: flex; }
            .gun_name { width: 100%; font-size: 9; height: 11; horizontal-align: center; }
            .bar { width: 100%; height: 3; background: sdf(#90000000, 1.5); }
            .ready { width: 100%; height: 100%; }

            .kills { position: absolute; right: 14; top: 34%; width: 80; align-items: flex-end; }
            .kill { width: 80; horizontal-align: right; font-size: 10; height: 12; text-shadow: true; }
            .kill.fell { text-color: #ffd27a; font-size: 13; height: 14; }
            .at_once { position: absolute; top: 50%; margin-top: 34; left: 0; width: 100%; height: 18; horizontal-align: center; font-size: 14; text-color: #ffd27a; text-shadow: true; }

            .middle { position: absolute; top: 83; left: 0; width: 100%; align-items: center; gap-all: 1; }
            .brush { width: 206; height: 28; align-items: center; justify-content: center; background: sprite(es_examples_gravity:textures/gui/brush.png); }
            .words { width: 100%; height: 22; horizontal-align: center; font-size: 16; }
            .under { width: 100%; height: 12; horizontal-align: center; font-size: 10; text-shadow: true; }
            """;
}
