package com.lowdragmc.esexamples.ai_playground.claw.client;

import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.say;
import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.show;
import static com.lowdragmc.esexamples.ai_playground.claw.client.Parts.toggle;

import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Action;
import com.lowdragmc.esexamples.ai_playground.claw.client.ClawClient.Prompt;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Happening;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Moment;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * At the machine: the levers, the button, a shove against the glass and the cheering, whether it is this player's turn or
 * another's.
 */
final class ClawScreen extends ModularUIScreen {

    private final ClawStage stage;
    private final UIElement root;
    private final Parts.Purse purse = new Parts.Purse();
    private final Label says = label("says");
    private final UIElement saysBox = box("says_box", says);
    private final UIElement keys = box("keys hint");
    private final Label turn = label("turn");
    private final UIElement turnBox = box("turn_box", turn);
    private final UIElement time = box("left_of");
    private final UIElement timeBox = box("time", time);
    private final UIElement tilt = box("left_of");
    private final UIElement tiltBox = box("tilt", tilt);
    private final UIElement spirit = box("left_of");
    private final UIElement ring = box("beat_ring");
    /** Its corners are rounded so far that it is a ring, whatever its size. */
    private final SDFRectTexture ringShape = SDFRectTexture.of(0).setBorderColor(0xFFFFE070).setStroke(2f);
    private final UIElement cheers = box("cheers", box("beat", ring), label("cheer_word", say("cheer")), box("spirit", spirit));
    private final Label title = label("card_title");
    private final Label tries = label("card_row");
    private final Label left = label("card_row");
    private final Label best = label("card_row");
    private final Button again = Parts.button("again", this::again);
    private final UIElement card = box("card", title, tries, left, best, again);

    private boolean forth;
    private boolean back;
    private boolean leftwards;
    private boolean rightwards;
    @Nullable
    private Prompt told;
    private String said = "";
    private String carded = "";

    private ClawScreen(ClawStage stage, UIElement root) {
        super(ModularUI.of(UI.of(root, Stylesheet.parse(Parts.LSS + LSS))), say("title"));
        this.stage = stage;
        this.root = root;
        // the interface is as large as its root says before any style is read
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        root.addChildren(box("top", purse.card, saysBox), cheers, box("bottom", tiltBox, timeBox, turnBox, keys), box("middle", card));
        ring.style(style -> style.backgroundTexture(ringShape));
        root.addEventListener(UIEvents.TICK, event -> refresh());
        root.addEventListener(UIEvents.MOUSE_MOVE, event ->
                stage.camera().leans(event.x / Math.max(1, width) * 2 - 1, event.y / Math.max(1, height) * 2 - 1));
        root.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (Parts.isShown(card)) {
                return;
            }
            if (event.button == 0) {
                press();
            } else if (event.button == 1) {
                nudge();
            }
        });
        for (UIElement each : new UIElement[] {saysBox, turnBox, timeBox, tiltBox, cheers, card}) {
            Parts.show(each, false);
        }
        refresh();
    }

    static void open(ClawStage stage) {
        if (!isOpenAt(stage)) {
            stage.ask(Action.STEP_UP);
            stage.camera().open();
            Minecraft.getInstance().setScreen(new ClawScreen(stage, box("machine")));
        }
    }

    static boolean isOpenAt(ClawStage stage) {
        return Minecraft.getInstance().screen instanceof ClawScreen screen && screen.stage == stage;
    }

    @Override
    public void removed() {
        super.removed();
        stage.hands(0f, 0f);
        stage.camera().close();
        stage.ask(Action.STEP_BACK);
    }

    // ---- the hands

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (moves(key, scan, true)) {
            return true;
        }
        Options options = minecraft.options;
        if (options.keyJump.matches(key, scan) || key == GLFW.GLFW_KEY_ENTER) {
            press();
            return true;
        }
        if (options.keySwapOffhand.matches(key, scan)) {
            nudge();
            return true;
        }
        if (options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        return moves(key, scan, false) || super.keyReleased(key, scan, modifiers);
    }

    private boolean moves(int key, int scan, boolean down) {
        Options options = minecraft.options;
        if (options.keyUp.matches(key, scan) || key == GLFW.GLFW_KEY_UP) {
            forth = down;
        } else if (options.keyDown.matches(key, scan) || key == GLFW.GLFW_KEY_DOWN) {
            back = down;
        } else if (options.keyLeft.matches(key, scan) || key == GLFW.GLFW_KEY_LEFT) {
            leftwards = down;
        } else if (options.keyRight.matches(key, scan) || key == GLFW.GLFW_KEY_RIGHT) {
            rightwards = down;
        } else {
            return false;
        }
        stage.hands(right(), towards());
        return true;
    }

    private float right() {
        return (rightwards ? 1f : 0f) - (leftwards ? 1f : 0f);
    }

    private float towards() {
        return (back ? 1f : 0f) - (forth ? 1f : 0f);
    }

    /** The button: a coin, down, closed, or a clap, whichever it is time for. */
    private void press() {
        if (stage.arcade().round().state() != Round.State.PLAYING) {
            again();
        } else if (stage.arcade().cheers() >= 0) {
            stage.clap();
        } else if (stage.isDriver()) {
            stage.press();
        }
    }

    /** With the way one steers, or away from oneself. */
    private void nudge() {
        float x = right();
        float z = towards();
        stage.nudge(x, x == 0f && z == 0f ? -1f : z);
    }

    private void again() {
        stage.effects().tell("ui", 0.4f);
        stage.ask(Action.ANEW);
    }

    // ---- what is on the screen

    private void refresh() {
        Round round = stage.arcade().round();
        purse.show(round);
        Phase phase = stage.phase();
        Component words = stage.isSaid() ? words(stage) : happens(stage);
        String now = words == null ? "" : words.getString();
        if (!now.equals(said)) {
            said = now;
            Parts.show(saysBox, words != null);
            says.setValue(words == null ? Component.empty() : words);
        }
        Prompt does = hint(round, phase);
        if (!does.equals(told)) {
            told = does;
            Parts.line(keys, does.key(), does.args());
        }
        boolean mine = stage.isDriver();
        boolean waits = !mine && round.state() == Round.State.PLAYING;
        if (show(turnBox, waits || !stage.arcade().line().isEmpty())) {
            Component of = mine ? say("yours_then", stage.arcade().line().size()) : say("others");
            turn.setValue(of);
        }
        if (show(timeBox, mine && phase == Phase.STEER)) {
            float left = 1f - stage.steered() / (float) Program.STEER_TICKS;
            time.layout(layout -> layout.width(Math.clamp(left, 0f, 1f) * TIME));
            toggle(timeBox, "late", left < 0.25f);
        }
        float shaken = stage.arcade().tilt();
        if (show(tiltBox, shaken > 0.01f)) {
            tilt.layout(layout -> layout.width(Math.clamp(shaken, 0f, 1f) * TILT));
            toggle(tiltBox, "late", shaken > 0.6f);
        }
        if (show(cheers, stage.arcade().cheers() >= 0)) {
            float beside = stage.beside();
            float far = Float.isNaN(beside) ? 0.5f : beside < 0f ? -beside : 1f - beside;
            float size = 35 + 58 * far;
            ring.layout(layout -> layout.width(size).height(size).left(48 - size / 2).top(48 - size / 2));
            ringShape.setRadius(size / 2);
            spirit.layout(layout -> layout.width(stage.arcade().spirit() * SPIRIT));
        }
        card(round);
    }

    private void card(Round round) {
        boolean over = round.state() != Round.State.PLAYING && stage.phase() == Phase.IDLE;
        String now = over ? round.state() + " " + round.tries() + " " + round.coins() + " " + round.best() : "";
        if (now.equals(carded)) {
            return;
        }
        carded = now;
        if (show(card, over)) {
            toggle(card, "lost", round.state() == Round.State.BROKE);
            title.setValue(say(round.state() == Round.State.WON ? "card.won" : "card.broke"));
            tries.setValue(say("card.tries", round.tries(), round.wins()));
            left.setValue(say("card.coins", round.coins()));
            best.setValue(say("card.best", round.best()));
        }
    }

    /** What has just happened, in a word or two. */
    static Component words(ClawStage stage) {
        Moment moment = stage.said();
        return switch (moment) {
            case WON, PLACED, SOLD -> say("says." + ClawStage.name(moment), Parts.name(ToyTable.kind(stage.saidNumber())));
            case HAPPENING -> happens(stage);
            // the Big One it has lost makes it the more eager
            case SLIPPED -> stage.arcade().resolve() > 0 && stage.arcade().round().bigIsDue() ? say("says.lost_big") : say("says.slipped");
            default -> say("says." + ClawStage.name(moment), stage.saidNumber());
        };
    }

    private static Component happens(ClawStage stage) {
        Happening now = stage.arcade().happening();
        return now == Happening.NONE ? null : say("says." + now.name().toLowerCase(Locale.ROOT));
    }

    private Prompt hint(Round round, Phase phase) {
        Parts.Key drop = new Parts.Key("key.jump");
        Parts.Key shove = new Parts.Key("key.swapOffhand");
        if (round.state() != Round.State.PLAYING) {
            return new Prompt("hint.again", drop);
        }
        if (stage.arcade().cheers() >= 0) {
            return new Prompt("hint.cheer", drop);
        }
        if (!stage.isDriver()) {
            return new Prompt("hint.watch", shove);
        }
        return switch (phase) {
            case IDLE -> round.coins() > 0 ? new Prompt("hint.coin", drop) : new Prompt("hint.no_coin");
            case STEER -> new Prompt("hint.steer", new Parts.Key("key.forward"), new Parts.Key("key.left"), new Parts.Key("key.back"),
                    new Parts.Key("key.right"), drop, shove);
            case LOWER -> new Prompt("hint.lower", drop);
            case CARRY -> new Prompt("hint.carry");
            case SULK -> new Prompt("hint.sulk");
            default -> new Prompt("hint.wait", shove);
        };
    }

    /** How long the bars are when they are full. */
    private static final float TIME = 158;
    private static final float TILT = 98;
    private static final float SPIRIT = 88;

    private static final String LSS = """
            .machine { width: 100%; height: 100%; }
            .top { position: absolute; left: 0; right: 0; top: 0; align-items: center; }
            .bottom { position: absolute; left: 0; right: 0; bottom: 6; align-items: center; }
            .turn_box { height: 17; padding-horizontal: 10; margin-bottom: 3; align-items: center; justify-content: center;
                background: sdf(#d0301850, 6, 0.7, #ff9a6cff); }
            .turn { adaptive-width: true; text-color: #dccfff; }
            .time { width: 170; height: 16; background: sprite(es_examples_claw:textures/gui/bar_time.png); }
            .tilt { width: 110; height: 16; background: sprite(es_examples_claw:textures/gui/bar_tilt.png); }
            .spirit { width: 100; height: 16; background: sprite(es_examples_claw:textures/gui/bar_spirit.png); }
            .left_of { position: absolute; left: 6; top: 6; height: 4; background: sdf(#ff5fe6ff, 2); }
            .tilt .left_of { background: sdf(#ffffa640, 2); }
            .spirit .left_of { background: sdf(#ffff5aa8, 2); }
            .late .left_of { background: sdf(#ffff4a38, 2); }
            .cheers { position: absolute; right: 22; top: 26%; width: 100; align-items: center; }
            .beat { width: 96; height: 96; background: sprite(es_examples_claw:textures/gui/beat.png); }
            .beat_ring { position: absolute; }
            .cheer_word { font-size: 15; height: 18; margin-top: -4; adaptive-width: true; text-color: #ffe070; text-shadow: true; }
            .middle { position: absolute; left: 0; right: 0; top: 14; bottom: 0; align-items: center; justify-content: center; }
            .card { width: 236; height: 190; align-items: center; background: sprite(es_examples_claw:textures/gui/card.png); }
            .card.lost { background: sprite(es_examples_claw:textures/gui/card_broke.png); }
            .card_title { margin-top: 28; margin-bottom: 18; font-size: 17; height: 20; width: 168; horizontal-align: center; text-color: #ffe9a8; text-shadow: true; }
            .card_row { width: 176; height: 19; margin-bottom: 4; font-size: 10; horizontal-align: center; }
            button { width: 116; height: 40; margin-top: -5; base-background: sprite(es_examples_claw:textures/gui/button.png);
                hover-background: sprite(es_examples_claw:textures/gui/button_on.png); pressed-background: sprite(es_examples_claw:textures/gui/button_down.png); }
            button text { font-size: 12; text-color: #5a2404; height: 100%; vertical-align: center; }
            """;
}
