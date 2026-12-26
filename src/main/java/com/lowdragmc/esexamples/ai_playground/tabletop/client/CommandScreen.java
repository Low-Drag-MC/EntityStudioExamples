package com.lowdragmc.esexamples.ai_playground.tabletop.client;

import com.lowdragmc.esexamples.ai_playground.tabletop.BoardAct;
import com.lowdragmc.esexamples.ai_playground.tabletop.BoardComponent;
import com.lowdragmc.esexamples.ai_playground.tabletop.FloorPlan;
import com.lowdragmc.esexamples.ai_playground.tabletop.Mode;
import com.lowdragmc.esexamples.ai_playground.tabletop.PropLook;
import com.lowdragmc.esexamples.ai_playground.tabletop.Seat;
import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Level;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Picture;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Transform2D;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * The board from above, with everything a commander needs round it: what one owns, whom one has chosen, what they can do and
 * by which key, the whole floor small, and what is called out. The floor itself is the way to command: the {@link Baton}
 * does what the mouse says there.
 */
final class CommandScreen extends ModularUIScreen {

    /** How far the pointer may go, in the interface's dots, and it is still a click. */
    private static final float STILL = 3f;
    private static final long TWICE_MS = 280;
    /** Held longer than this a key that is also a command moves the view. */
    private static final float TAPPED = 0.22f;
    /** So near to the screen's edge the pointer moves the view. */
    private static final float EDGE = 2.5f;
    /** A press of the pulling down button counts when it is pressed again within so many ticks. */
    private static final int SURE = 60;
    /** So many ticks who looks on is told how. */
    private static final int TOLD = 160;
    /** The parts at the screen's edges are always as large; what is between them has to do with what is left. */
    private static final int MAP = 129;
    private static final int CARD = 123;
    private static final int OWN = 146;
    private static final ResourceLocation FONT = TabletopExample.id("toys");
    private static final int[] PLAN_KEYS = {GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_E, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_G};
    private static final int[] TRAIN_KEYS = {GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_E, GLFW.GLFW_KEY_R};

    /** What was chosen for the last battle, for the next. */
    private static Mode mode = Mode.ALONE;
    private static Side as = Side.TOYS;
    private static Level strength = Level.EASY;

    /** One thing that can be ordered now: its picture, its key, what it is called, and what is said of it. */
    private record Command(String id, String icon, int key, Component name, List<Component> says, boolean can, boolean on, Runnable does) {}

    private final Scene scene;
    private final BoardComponent board;
    private final Baton baton;
    private final Minimap minimap = new Minimap();
    private final UIElement root;
    private final UIElement hud = box("hud");
    private final Label buttons = label("own_text");
    private final Label matches = label("own_text");
    private final Label beds = label("own_text beds");
    private final Label clock = label("clock");
    private final Label versus = label("versus");
    private final UIElement middle = box("panel middle");
    private final UIElement called = box("called");
    private final UIElement map = box("map");
    private final UIElement idle = box("idle");
    private final Label idleCount = label("idle_count");
    private final UIElement groups = box("groups");
    private final UIElement panel = box("panel selection");
    private final Label more = label("more");
    private final UIElement card = box("panel card");
    private final Label hint = label("hint");
    private final UIElement hintBox = box("hint_box");
    private final UIElement band = box("band");
    private final UIElement pointer = box("pointer");
    private final UIElement menu = box("shade");
    private final UIElement menuPanel = box("panel menu");
    private final UIElement result = box("shade result_shade");
    private final Label resultTitle = label("title");
    private final UIElement resultPicture = box("card_picture");
    private final Label resultReason = label("result_reason");
    private final Button again = button("again", this::again);

    private final Set<Integer> held = new HashSet<>();
    /** How long the two keys that are commands as well are held. */
    private float heldA;
    private float heldS;
    private List<Command> commands = List.of();
    private String cardShows = "?";
    private String panelShows = "?";
    private String groupsShow = "";
    private String calledShows = "";
    private String menuShows = "";

    /** How many units have a tile of their own, where there is room for all that is meant to be there. */
    private int most = 20;
    private int fitsWide;
    private int fitsHigh;
    private boolean menuOpen;
    /** Whether another battle is chosen while one goes on. */
    private boolean anew;
    private boolean resultSeen;
    private int round;
    private int looksOn;
    private int sure;
    @Nullable
    private Side seenFrom;

    private float x = Float.NaN;
    private float y;
    private boolean presses;
    private float pressX;
    private float pressY;
    private boolean turns;
    private boolean slides;
    private boolean overFloor;
    private long clickedAt;
    private float clickedX;
    private float clickedY;
    private int calledGroup;
    private long calledAt;
    private long lastFrame;

    private CommandScreen(Scene scene, UIElement root) {
        super(ModularUI.of(UI.of(root, Stylesheet.parse(LSS))), Scene.text("title"));
        this.scene = scene;
        this.root = root;
        // the interface is as large as its root says before any style is read
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        board = scene.board();
        baton = scene.baton();
        round = board.round();
        menuOpen = scene.mine() == null && !board.isRunning() || !board.isRunning() && !board.isWaiting();
        build();
        listen();
        refresh();
        scene.crane().open(FloorPlan.WIDE / 2, FloorPlan.DEEP / 2);
        if (scene.mine() != null) {
            scene.goHome();
        }
        seenFrom = scene.mine();
    }

    static void open(Scene scene) {
        Minecraft.getInstance().setScreen(new CommandScreen(scene, box("root")));
    }

    /** Whether a player is not shown to who looks down at a board: himself, and the others who sit at it. */
    static boolean hides(Player player) {
        return Minecraft.getInstance().screen instanceof CommandScreen screen
                && (player == self() || screen.scene.board().seats().stream().anyMatch(seat -> seat.has(player)));
    }

    private static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    @Override
    public void removed() {
        super.removed();
        baton.cancel();
        baton.choose(List.of());
        baton.pointNowhere();
        scene.crane().close();
        minimap.close();
    }

    // ---- small parts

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

    private static Label label(String classes, Component text) {
        return label(classes).setValue(text);
    }

    private static Button button(String key, Runnable does) {
        Button button = new Button();
        button.setText(Scene.text("menu." + key));
        button.setOnClick(event -> does.run());
        button.setId(key);
        return button;
    }

    private static UIElement picture(String name, String classes) {
        UIElement element = box(classes);
        paint(element, name);
        return element;
    }

    private static void paint(UIElement element, String name) {
        element.style(style -> style.backgroundTexture(SpriteTexture.of(TabletopExample.NS + ":textures/gui/" + name + ".png")));
    }

    /** A picture on a card of its own. */
    private static UIElement portrait(String name) {
        return box("portrait", picture(name, "card_picture"));
    }

    /** What is said beside the pointer, in the same letters as the rest. */
    private static Component tip(Component text) {
        return Component.empty().withStyle(Style.EMPTY.withFont(FONT)).append(text);
    }

    private static String of(UnitType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    /** As much of a bar's colour as there is of {@code part}. */
    private static UIElement bar(String classes, float part) {
        UIElement full = box("bar_full");
        full.layout(layout -> layout.widthPercent(100 * Math.clamp(part, 0f, 1f)));
        return box("bar " + classes, full);
    }

    private static String health(float part) {
        return part > 0.6f ? "well" : part > 0.3f ? "hurt" : "dying";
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

    /** What something costs, in its goods' colours. */
    private static MutableComponent cost(int buttons, int matches, int beds) {
        MutableComponent text = Component.empty();
        if (buttons > 0) {
            text.append(Scene.text("cost.buttons", buttons).copy().withColor(0xFF7CC8F4)).append("  ");
        }
        if (matches > 0) {
            text.append(Scene.text("cost.matches", matches).copy().withColor(0xFFF0D070)).append("  ");
        }
        if (beds > 0) {
            text.append(Scene.text(beds == 1 ? "cost.bed" : "cost.beds", beds).copy().withColor(0xFFB0E0A0));
        }
        return text;
    }

    // ---- what is on the screen

    private void build() {
        UIElement own = box("panel own", picture("buttons", "own_icon"), buttons, picture("matches", "own_icon"), matches,
                picture("sign_beds", "own_icon"), beds);
        middle.addChildren(versus, clock);
        UIElement right = box("top_right", button("menu", () -> menuOpen = true), button("leave", this::onClose));

        map.style(style -> style.backgroundTexture(SpriteTexture.of(Minimap.TEXTURE)));
        map.setId("minimap");
        idle.addChildren(picture("sign_idle", "idle_icon"), idleCount);
        idle.setId("idle");
        idle.style(style -> style.tooltips(tip(Scene.text("tip.idle"))));
        idle.addEventListener(UIEvents.MOUSE_DOWN, event -> baton.nextIdle());
        panel.setId("selection");
        card.setId("card");
        hintBox.addChild(box("hint_paper", hint));
        hintBox.setAllowHitTest(false);
        hintBox.getChildren().forEach(paper -> paper.setAllowHitTest(false));
        hint.setAllowHitTest(false);
        hud.addChildren(own, middle, right, called, box("panel map_frame", map), idle, groups, panel, card, hintBox);

        menu.addChild(menuPanel);
        result.addChild(box("panel result", box("ribbon", resultTitle),
                box("result_words", box("portrait", resultPicture), resultReason),
                box("row", again, button("other", () -> {
                    resultSeen = true;
                    menuOpen = true;
                }), button("look", () -> resultSeen = true), button("leave", this::onClose))));
        band.setAllowHitTest(false);
        pointer.setAllowHitTest(false);
        band.setDisplay(false);
        root.addChildren(hud, band, result, menu, pointer);
    }

    private void listen() {
        root.addEventListener(UIEvents.TICK, event -> tick0());
        root.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            follow(event);
            if (!onFloor(event)) {
                return;
            }
            if (event.button == 0) {
                presses = true;
                pressX = event.x;
                pressY = event.y;
                // who walks is not there any more when the button is let go
                baton.point(x / width, y / height);
                baton.touch();
            } else if (event.button == 1) {
                baton.point(x / width, y / height);
                baton.use();
            } else if (event.button == 2) {
                turns = true;
            }
        });
        root.addEventListener(UIEvents.MOUSE_UP, event -> {
            if (event.button == 2) {
                turns = false;
            }
            if (event.button == 0) {
                slides = false;
                if (presses) {
                    presses = false;
                    release(event);
                }
            }
        }, true);
        root.addEventListener(UIEvents.MOUSE_MOVE, event -> {
            if (turns && !Float.isNaN(x)) {
                scene.crane().round((x - event.x) * 0.012f);
            }
            follow(event);
        });
        root.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            if (onFloor(event)) {
                scene.crane().nearer(event.deltaY > 0 ? 0.86f : 1.16f);
            }
        });
        map.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.button == 0) {
                slides = true;
                slide(event);
            } else if (event.button == 1) {
                baton.use(new Baton.Under(0, mapX(event), mapZ(event)));
            }
        });
        map.addEventListener(UIEvents.MOUSE_MOVE, event -> {
            if (slides) {
                slide(event);
            }
        });
    }

    private float mapX(UIEvent event) {
        return (event.x - map.getContentX()) / map.getContentWidth() * FloorPlan.WIDE;
    }

    private float mapZ(UIEvent event) {
        return (event.y - map.getContentY()) / map.getContentHeight() * FloorPlan.DEEP;
    }

    private void slide(UIEvent event) {
        scene.crane().look(mapX(event), mapZ(event));
    }

    private void follow(UIEvent event) {
        x = event.x;
        y = event.y;
        pointer.layout(layout -> layout.left(x + 9).top(y + 8));
        if (presses && isDragged()) {
            band.setDisplay(true);
            band.layout(layout -> layout.left(Math.min(x, pressX)).top(Math.min(y, pressY))
                    .width(Math.abs(x - pressX)).height(Math.abs(y - pressY)));
        }
    }

    private boolean isDragged() {
        return Math.abs(x - pressX) > STILL || Math.abs(y - pressY) > STILL;
    }

    private void release(UIEvent event) {
        x = event.x;
        y = event.y;
        band.setDisplay(false);
        if (isDragged() && !baton.isAiming() && !baton.isPlanning()) {
            baton.box(pressX / width, pressY / height, x / width, y / height, isHeld(GLFW.GLFW_KEY_LEFT_SHIFT));
            return;
        }
        long now = System.currentTimeMillis();
        boolean twice = now - clickedAt < TWICE_MS && Math.abs(clickedX - x) < STILL && Math.abs(clickedY - y) < STILL;
        clickedAt = now;
        clickedX = x;
        clickedY = y;
        baton.click(isHeld(GLFW.GLFW_KEY_LEFT_SHIFT), twice || isHeld(GLFW.GLFW_KEY_LEFT_CONTROL));
    }

    /** Whether it is the floor that is under the pointer, not something of the interface. */
    private boolean onFloor(UIEvent event) {
        return isFloor(event.target);
    }

    private boolean isFloor(@Nullable UIElement element) {
        return !menuOpen && !result.isDisplayed() && (element == root || element == hud);
    }

    // ---- keys

    private boolean isHeld(int key) {
        return held.contains(key) || key == GLFW.GLFW_KEY_LEFT_SHIFT && held.contains(GLFW.GLFW_KEY_RIGHT_SHIFT)
                || key == GLFW.GLFW_KEY_LEFT_CONTROL && held.contains(GLFW.GLFW_KEY_RIGHT_CONTROL);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        boolean first = held.add(key);
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            boolean plays = board.isRunning() || board.isWaiting();
            if (menuOpen && plays) {
                closeMenu();
            } else if (menuOpen || !baton.cancel()) {
                // nobody leaves a battle by a key pressed once too often
                menuOpen = plays;
                if (!plays) {
                    onClose();
                }
            }
            return true;
        }
        if (menuOpen) {
            return super.keyPressed(key, scan, modifiers);
        }
        if (first && press(key)) {
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private boolean press(int key) {
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            int number = key - GLFW.GLFW_KEY_0;
            if (isHeld(GLFW.GLFW_KEY_LEFT_CONTROL)) {
                baton.group(number);
            } else {
                long now = System.currentTimeMillis();
                baton.call(number, isHeld(GLFW.GLFW_KEY_LEFT_SHIFT), number == calledGroup && now - calledAt < 2 * TWICE_MS);
                calledGroup = number;
                calledAt = now;
            }
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_I -> baton.nextIdle();
            case GLFW.GLFW_KEY_BACKSPACE -> scene.goHome();
            case GLFW.GLFW_KEY_SPACE -> lookAtAlarm();
            case GLFW.GLFW_KEY_X -> scene.crane().straighten();
            // these two move the view as well: what is meant shows when they are let go
            case GLFW.GLFW_KEY_A -> heldA = 0f;
            case GLFW.GLFW_KEY_S -> heldS = 0f;
            default -> {
                return run(key);
            }
        }
        return true;
    }

    private boolean run(int key) {
        for (Command command : commands) {
            if (command.key == key) {
                command.does.run();
                refresh();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyReleased(int key, int scan, int modifiers) {
        boolean was = held.remove(key);
        if (was && !menuOpen && (key == GLFW.GLFW_KEY_A && heldA < TAPPED || key == GLFW.GLFW_KEY_S && heldS < TAPPED)) {
            run(key);
        }
        return super.keyReleased(key, scan, modifiers);
    }

    private void lookAtAlarm() {
        Scene.Notice alarm = scene.alarm();
        if (alarm != null) {
            scene.crane().look(alarm.x(), alarm.z());
        } else {
            scene.goHome();
        }
    }

    // ---- every frame

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float seconds = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        pan(seconds);
        overFloor = !Float.isNaN(x) && isFloor(modularUI.getLastHoveredElement());
        if (overFloor) {
            baton.point(x / width, y / height);
        } else {
            baton.pointNowhere();
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void pan(float seconds) {
        if (menuOpen) {
            return;
        }
        boolean commands = baton.hasUnits();
        heldA += held.contains(GLFW.GLFW_KEY_A) ? seconds : 0f;
        heldS += held.contains(GLFW.GLFW_KEY_S) ? seconds : 0f;
        float right = 0f;
        float near = 0f;
        if (held.contains(GLFW.GLFW_KEY_D) || held.contains(GLFW.GLFW_KEY_RIGHT)) {
            right += 1f;
        }
        if (held.contains(GLFW.GLFW_KEY_A) && (!commands || heldA > TAPPED) || held.contains(GLFW.GLFW_KEY_LEFT)) {
            right -= 1f;
        }
        if (held.contains(GLFW.GLFW_KEY_S) && (!commands || heldS > TAPPED) || held.contains(GLFW.GLFW_KEY_DOWN)) {
            near += 1f;
        }
        if (held.contains(GLFW.GLFW_KEY_W) || held.contains(GLFW.GLFW_KEY_UP)) {
            near -= 1f;
        }
        if (Minecraft.getInstance().isWindowActive() && !Float.isNaN(x) && !presses && !turns) {
            right += x > width - EDGE ? 1f : x < EDGE ? -1f : 0f;
            near += y > height - EDGE ? 1f : y < EDGE ? -1f : 0f;
        }
        if (right != 0f || near != 0f) {
            scene.crane().pan(Math.clamp(right, -1f, 1f), Math.clamp(near, -1f, 1f), seconds);
        }
        if (held.contains(GLFW.GLFW_KEY_Z) != held.contains(GLFW.GLFW_KEY_C)) {
            scene.crane().round((held.contains(GLFW.GLFW_KEY_Z) ? 1.4f : -1.4f) * seconds);
        }
    }

    // ---- every tick

    private void tick0() {
        if (!Scene.ALL.contains(scene) || !self().isAlive()) {
            onClose();
            return;
        }
        if (board.round() != round) {
            round = board.round();
            resultSeen = false;
            menuOpen = false;
            anew = false;
            looksOn = 0;
        }
        looksOn += menuOpen ? 0 : 1;
        Side mine = scene.mine();
        if (mine != seenFrom) {
            seenFrom = mine;
            if (mine != null) {
                menuOpen = false;
                scene.goHome();
            }
        }
        if (sure > 0) {
            sure--;
        }
        minimap.paint(scene);
        refresh();
    }

    /** Lets the parts in the middle keep out of the others' way on a small screen. */
    private void fit() {
        if (fitsWide == width && fitsHigh == height) {
            return;
        }
        fitsWide = width;
        fitsHigh = height;
        float left = Math.max(OWN, (width - 190) / 2f);
        float wide = Math.min(190, width - 84 - left);
        middle.layout(layout -> layout.left(left).width(wide));
        versus.layout(layout -> layout.width(wide - 44));
        float free = width - MAP - CARD;
        float panelWide = Math.min(214, free);
        float panelLeft = MAP + (free - panelWide) / 2;
        panel.layout(layout -> layout.left(panelLeft).width(panelWide));
        groups.layout(layout -> layout.left(panelLeft));
        most = 2 * (int) ((panelWide - 9) / 20);
        float size = Math.min(1f, (height - 6) / 250f);
        menuPanel.style(style -> style.transform2D(new Transform2D().scale(size)));
    }

    private void refresh() {
        fit();
        Side mine = scene.mine();
        Side from = scene.seenFrom();
        Picture picture = scene.picture();
        Picture.Means means = picture.means(from);
        buttons.setValue(Component.literal("" + means.buttons()));
        matches.setValue(Component.literal("" + means.matches()));
        beds.setValue(Component.literal(means.slept() + "/" + means.beds()));
        toggle(beds, "full", means.slept() >= means.beds() || picture.houses().stream().anyMatch(house -> house.side() == from && lacksBeds(house, means)));
        int seconds = picture.now() / com.lowdragmc.esexamples.ai_playground.tabletop.rules.World.STEPS;
        clock.setValue(Component.literal(time(seconds)));
        versus.setValue(versus());

        int idles = mine == null ? 0 : baton.idle().size();
        idle.setDisplay(idles > 0);
        idleCount.setValue(Component.literal("" + idles));

        showCalled();
        showGroups();
        showPanel(picture, means);
        showCard(means);
        showHint();
        showPointer();

        if (menuOpen) {
            showMenu();
        }
        menu.setDisplay(menuOpen);
        boolean over = picture.winner() != null && scene.isShown() && !resultSeen && !menuOpen;
        if (over && !result.isDisplayed()) {
            boolean won = picture.winner() == from;
            resultTitle.setValue(Scene.text(mine == null ? "result.won_" + side(picture.winner()) : won ? "result.victory" : "result.defeat"));
            toggle(result, "lost", mine != null && !won);
            paint(resultPicture, picture.winner() == Side.TOYS ? "nutcracker" : "mouse_king");
            Side loser = picture.winner().other();
            resultReason.setValue(Scene.text(
                    scene.gaveUp() ? "result.gave_up" : "result.after", side(loser, "side"), time(seconds)));
        }
        // who only looked on does not take the seats of those who played
        again.setDisplay(mine != null || board.seats().isEmpty());
        result.setDisplay(over);
        toggle(hud, "away", menuOpen && !board.isRunning());
    }

    private static String time(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    /** Whether the next in its queue waits for a bed. */
    private static boolean lacksBeds(Picture.House house, Picture.Means means) {
        return !house.queue().isEmpty() && house.trained() == 0f && means.slept() + house.queue().getFirst().beds > means.beds();
    }

    private static String side(Side side) {
        return side.name().toLowerCase(Locale.ROOT);
    }

    private static Component side(Side side, String key) {
        return Scene.text(key + "." + side(side));
    }

    /** Whether the battle to come waits for another player. After one that is over nobody waits until it is asked for again. */
    private boolean waits() {
        return board.isWaiting() && scene.picture().winner() == null;
    }

    private Component versus() {
        if (waits()) {
            return Scene.text("says.waits");
        }
        if (board.isWaiting() || !board.isRunning() && scene.picture().winner() == null) {
            return Scene.text("title");
        }
        MutableComponent text = Component.empty().append(players(Side.TOYS))
                .append(Component.literal(" ").append(Scene.text("versus")).append(" ").withColor(0xFFB9B4B0)).append(players(Side.MICE));
        if (Arrays.stream(Side.values()).anyMatch(side -> board.seats().stream().noneMatch(seat -> seat.side() == side))) {
            text.append(Component.literal("  (").append(Scene.text("level." + board.strength().name().toLowerCase(Locale.ROOT))).append(")").withColor(0xFFB9B4B0));
        }
        return text;
    }

    private Component players(Side side) {
        List<Seat> own = board.seats().stream().filter(seat -> seat.side() == side).toList();
        MutableComponent text = Component.empty();
        for (Seat seat : own) {
            text.append(own.getFirst() == seat ? "" : " + ").append(seat.name());
        }
        if (own.isEmpty()) {
            text.append(Scene.text("computer"));
        }
        return text.withColor(side == Side.TOYS ? 0xFFFF9278 : 0xFFCFA8FF);
    }

    /** What was called out, the newest last; a click goes where it was. */
    private void showCalled() {
        StringBuilder now = new StringBuilder();
        scene.notices().forEach(notice -> now.append(notice.tick()).append(' '));
        if (now.toString().equals(calledShows)) {
            return;
        }
        calledShows = now.toString();
        called.clearAllChildren();
        for (Scene.Notice notice : scene.notices()) {
            UIElement line = box(notice.bad() ? "call bad" : "call", label("call_text", notice.text()));
            if (notice.x() >= 0) {
                line.addEventListener(UIEvents.MOUSE_DOWN, event -> scene.crane().look(notice.x(), notice.z()));
            }
            called.addChild(line);
        }
    }

    private void showGroups() {
        StringBuilder now = new StringBuilder();
        for (int i = 1; i <= 9; i++) {
            now.append(baton.groupSize(i)).append(' ');
        }
        if (now.toString().equals(groupsShow)) {
            return;
        }
        groupsShow = now.toString();
        groups.clearAllChildren();
        for (int i = 1; i <= 9; i++) {
            int number = i;
            if (baton.groupSize(i) > 0) {
                UIElement chip = box("chip", label("chip_text", Component.literal(i + ": " + baton.groupSize(i))));
                chip.addEventListener(UIEvents.MOUSE_DOWN, event -> baton.call(number, false, true));
                groups.addChild(chip);
            }
        }
    }

    // ---- who is chosen

    private void showPanel(Picture picture, Picture.Means means) {
        List<Picture.Figure> chosen = baton.chosen();
        int thing = baton.thing();
        StringBuilder now = new StringBuilder().append(thing).append(' ');
        chosen.forEach(figure -> now.append(figure.id()).append(':').append(figure.life() * 20 / figure.type().life).append(' '));
        Picture.House house = picture.house(thing);
        Picture.Figure stranger = picture.figure(thing);
        Picture.Heap heap = picture.heap(thing);
        if (house != null) {
            now.append(house.life()).append(house.queue()).append(Math.round(house.trained() * 30)).append(Math.round(house.built() * 30))
                    .append(house.isFinished());
        } else if (stranger != null) {
            now.append(stranger.life());
        } else if (heap != null) {
            now.append(heap.left());
        }
        if (now.toString().equals(panelShows)) {
            return;
        }
        panelShows = now.toString();
        panel.clearAllChildren();
        panel.setDisplay(!chosen.isEmpty() || thing != 0);
        if (chosen.size() == 1) {
            Picture.Figure one = chosen.getFirst();
            showUnit(one);
        } else if (!chosen.isEmpty()) {
            UIElement tiles = box("tiles");
            for (Picture.Figure figure : chosen.subList(0, Math.min(most, chosen.size()))) {
                float part = (float) figure.life() / figure.type().life;
                UIElement tile = box("tile", picture(of(figure.type()), "tile_icon"), bar(health(part), part));
                tile.addEventListener(UIEvents.MOUSE_DOWN, event -> baton.choose(event.button == 0 && !isHeld(GLFW.GLFW_KEY_LEFT_CONTROL)
                        ? List.of(figure.id())
                        : chosen.stream().filter(other -> other.type() == figure.type()).map(Picture.Figure::id).toList()));
                tiles.addChild(tile);
            }
            panel.addChild(tiles);
            if (chosen.size() > most) {
                panel.addChild(more.setValue(Component.literal("+" + (chosen.size() - most))));
            }
        } else if (stranger != null) {
            showUnit(stranger);
        } else if (heap != null) {
            panel.addChild(box("one", portrait(PropLook.of(heap.goods())),
                    box("words", label("name", Scene.text("heap." + PropLook.of(heap.goods()))),
                            label("detail", Scene.text("left", heap.left())), bar("well", (float) heap.left() / heap.whole()))));
        } else if (house != null) {
            showHouse(house);
        }
    }

    private void showUnit(Picture.Figure one) {
        UnitType type = one.type();
        float part = (float) one.life() / type.life;
        panel.addChild(box("one", portrait(of(type)), box("words", label("name", Scene.name(type)),
                label("detail", Component.literal(one.life() + " / " + type.life)), bar(health(part), part),
                label("detail", Scene.text("fights_with", type.damage, String.format(Locale.ROOT, "%.1f", type.range))),
                label("detail small", Scene.text("unit." + of(type) + ".says")))));
    }

    private void showHouse(Picture.House house) {
        BuildingType type = house.type();
        float part = (float) house.life() / type.life;
        UIElement words = box("words", label("name", Scene.name(house.side(), type)),
                label("detail", Component.literal(house.life() + " / " + type.life)), bar(health(part), part));
        if (!house.isFinished()) {
            words.addChildren(label("detail", Scene.text("is_built")), bar("work", house.built()));
        } else if (house.side() == scene.mine() && type.trains()) {
            UIElement queue = box("queue");
            for (int i = 0; i < com.lowdragmc.esexamples.ai_playground.tabletop.rules.Building.QUEUE; i++) {
                int index = i;
                UnitType waits = i < house.queue().size() ? house.queue().get(i) : null;
                UIElement tile = box(waits == null ? "tile empty" : "tile");
                tile.setId("queue_" + i);
                if (waits != null) {
                    tile.addChildren(picture(of(waits), "tile_icon"), bar("work", i == 0 ? house.trained() : 0f));
                    tile.style(style -> style.tooltips(tip(Scene.text("tip.cancel", Scene.name(waits)))));
                    tile.addEventListener(UIEvents.MOUSE_DOWN, event -> baton.cancelTraining(index));
                }
                queue.addChild(tile);
            }
            words.addChild(queue);
        } else {
            words.addChild(label("detail small", Scene.text("building." + of(type) + ".says")));
        }
        panel.addChild(box("one", portrait(PropLook.of(house.side(), type)), words));
    }

    private static String of(BuildingType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    // ---- what they can do

    private void showCard(Picture.Means means) {
        commands = commands(means);
        StringBuilder now = new StringBuilder();
        commands.forEach(command -> now.append(command.id).append(command.can).append(command.on));
        if (now.toString().equals(cardShows)) {
            return;
        }
        cardShows = now.toString();
        card.clearAllChildren();
        card.setDisplay(!commands.isEmpty());
        for (Command command : commands) {
            UIElement tile = box("command" + (command.can ? "" : " cannot") + (command.on ? " on" : ""), picture(command.icon, "command_icon"),
                    box("key", label("key_text", Component.literal(keyName(command.key)))));
            tile.setId("command_" + command.id);
            List<Component> says = new ArrayList<>();
            says.add(Component.empty().append(command.name).append(Component.literal("  [" + keyName(command.key) + "]").withColor(0xFFC9A45C)));
            says.addAll(command.says);
            tile.style(style -> style.tooltips(says.stream().map(CommandScreen::tip).toArray(Component[]::new)));
            String id = command.id;
            tile.addEventListener(UIEvents.MOUSE_DOWN, event -> commands.stream().filter(one -> one.id.equals(id)).findFirst()
                    .ifPresent(one -> one.does.run()));
            card.addChild(tile);
        }
    }

    private static String keyName(int key) {
        return key == GLFW.GLFW_KEY_DELETE ? "Del" : String.valueOf((char) key);
    }

    private List<Command> commands(Picture.Means means) {
        List<Command> now = new ArrayList<>();
        Side mine = scene.mine();
        if (mine == null || !board.isRunning()) {
            return now;
        }
        if (baton.hasUnits()) {
            now.add(new Command("attack", "sign_attack", GLFW.GLFW_KEY_A, Scene.text("command.attack"), List.of(Scene.text("command.attack.says")), true,
                    baton.isAiming(), baton::aim));
            now.add(new Command("stop", "sign_stop", GLFW.GLFW_KEY_S, Scene.text("command.stop"), List.of(Scene.text("command.stop.says")), true, false, baton::stop));
            now.add(new Command("hold", "sign_hold", GLFW.GLFW_KEY_H, Scene.text("command.hold"), List.of(Scene.text("command.hold.says")), true, false, baton::hold));
            if (baton.hasWorkers()) {
                for (int i = 0; i < Baton.PLANS.size(); i++) {
                    BuildingType type = Baton.PLANS.get(i);
                    List<Component> says = new ArrayList<>(List.of(cost(type.buttons, type.matches, 0), Scene.text("building." + of(type) + ".says")));
                    boolean lacks = lacks(mine, type.needs());
                    if (lacks) {
                        says.add(Scene.text("refused.needs", Scene.name(mine, type.needs())).copy().withColor(0xFFFF7050));
                    }
                    now.add(new Command("build_" + of(type), PropLook.of(mine, type), PLAN_KEYS[i], Scene.name(mine, type), says,
                            !lacks && means.buttons() >= type.buttons && means.matches() >= type.matches, false, () -> baton.plan(type)));
                }
            }
            return now;
        }
        Picture.House house = baton.house();
        if (house == null) {
            return now;
        }
        int next = 0;
        for (Role role : Role.values()) {
            UnitType type = UnitType.of(mine, role);
            if (!house.isFinished() || type.trainedAt() != house.type()) {
                continue;
            }
            boolean lacks = lacks(mine, type.needs());
            List<Component> says = new ArrayList<>(List.of(cost(type.buttons, type.matches, type.beds), Scene.text("unit." + of(type) + ".says")));
            if (lacks) {
                says.add(Scene.text("refused.needs", Scene.name(mine, type.needs())).copy().withColor(0xFFFF7050));
            }
            now.add(new Command("train_" + of(type), of(type), TRAIN_KEYS[next++], Scene.name(type), says,
                    !lacks && means.buttons() >= type.buttons && means.matches() >= type.matches, false, () -> baton.train(type)));
        }
        now.add(new Command("raze", "sign_raze", GLFW.GLFW_KEY_DELETE, Scene.text(sure > 0 ? "command.raze_sure" : "command.raze"),
                List.of(Scene.text("command.raze.says")), true, sure > 0, this::raze));
        return now;
    }

    private boolean lacks(Side side, @Nullable BuildingType type) {
        return type != null && scene.picture().houses().stream().noneMatch(house -> house.side() == side && house.type() == type && house.isFinished());
    }

    private void raze() {
        if (sure > 0) {
            sure = 0;
            baton.raze();
        } else {
            sure = SURE;
        }
    }

    // ---- what is said, and what the pointer shows

    private void showHint() {
        String key = null;
        if (waits()) {
            key = "hint.waits";
        } else if (scene.mine() == null) {
            key = board.isRunning() && looksOn < TOLD ? "hint.looks_on" : null;
        } else if (!board.isRunning()) {
            key = null;
        } else if (baton.isPlanning()) {
            key = "hint.plans";
        } else if (baton.isAiming()) {
            key = "hint.aims";
        } else if (sure > 0) {
            key = "command.raze_sure";
        } else if (!baton.hasUnits() && baton.thing() == 0) {
            key = "hint.chooses";
        } else if (baton.house() != null && baton.house().type().trains()) {
            key = lacksBeds(baton.house(), scene.picture().means(scene.mine())) ? "hint.no_beds" : "hint.trains";
        } else if (baton.hasWorkers()) {
            key = "hint.works";
        } else if (baton.hasUnits()) {
            key = "hint.fights";
        }
        hintBox.setDisplay(key != null && !menuOpen);
        if (key != null) {
            hint.setValue(Scene.text(key));
        }
    }

    private void showPointer() {
        Baton.Deed deed = overFloor && !menuOpen ? baton.deed() : Baton.Deed.NONE;
        boolean shows = deed != Baton.Deed.NONE;
        pointer.setDisplay(shows);
        if (shows) {
            String sign = "sign_" + deed.name().toLowerCase(Locale.ROOT);
            pointer.style(style -> style.backgroundTexture(SpriteTexture.of(TabletopExample.NS + ":textures/gui/" + sign + ".png")));
        }
    }

    // ---- a new battle

    private void showMenu() {
        boolean plays = scene.mine() != null;
        boolean begins = board.mayBegin(self());
        boolean joins = board.mayJoin(self());
        boolean goesOn = plays && (board.isRunning() || board.isWaiting()) && !anew;
        String now = plays + " " + begins + joins + goesOn + mode + as + strength + board.isRunning() + board.isWaiting() + board.seats().size();
        if (now.equals(menuShows)) {
            return;
        }
        menuShows = now;
        menuPanel.clearAllChildren();
        UIElement body = box("menu_body");
        menuPanel.addChildren(picture("poster", "poster"), box("ribbon", label("title", Scene.text("title"))), body);
        if (goesOn) {
            body.addChildren(label("menu_under", waits() ? Scene.text("hint.waits") : versus()));
            Button on = button("go_on", this::closeMenu);
            on.addClass("main");
            Button leaves = board.isRunning() ? button("give_up", () -> {
                scene.ask(BoardAct.Action.GIVE_UP, 0, 0, 0);
                menuOpen = false;
            }) : button("stand_up", () -> scene.ask(BoardAct.Action.LEAVE, 0, 0, 0));
            body.addChild(box("row", on, leaves));
            if (begins) {
                body.addChild(button("other", () -> anew = true));
            }
        } else if (joins) {
            Button join = button("join", () -> scene.ask(BoardAct.Action.JOIN, 0, 0, 0));
            join.setText(Scene.text("menu.join", board.seats().getFirst().name(), side(Objects.requireNonNull(board.freeSide()), "side")));
            join.addClass("main");
            body.addChildren(label("menu_under", Scene.text("menu.under")), join, button("back", this::closeMenu));
        } else if (begins) {
            UIElement modes = box("row");
            for (Mode one : Mode.values()) {
                UIElement pictures = switch (one) {
                    case ALONE -> box("mode_pictures", picture("soldier", "mode_picture"));
                    case TOGETHER -> box("mode_pictures", picture("soldier", "mode_picture"), picture("musketeer", "mode_picture close"));
                    case DUEL -> box("mode_pictures", picture("nutcracker", "mode_picture"), picture("mouse_king", "mode_picture close"));
                    case WATCH -> box("mode_pictures", picture("sign_look", "mode_picture"));
                };
                modes.addChild(choice("mode", one.name(), mode == one, () -> mode = one, pictures,
                        label("choice_name", Scene.text("mode." + one.name().toLowerCase(Locale.ROOT)))));
            }
            UIElement line = box("menu_line");
            if (mode != Mode.WATCH) {
                line.addChildren(label("line_name", Scene.text("menu.play_as")),
                        choice("pill as", "toys", as == Side.TOYS, () -> as = Side.TOYS, picture("nutcracker", "as_picture"), label("choice_name", side(Side.TOYS, "side"))),
                        choice("pill as", "mice", as == Side.MICE, () -> as = Side.MICE, picture("mouse_king", "as_picture"), label("choice_name", side(Side.MICE, "side"))));
            }
            if (mode != Mode.DUEL) {
                line.addChild(label("line_name", Scene.text("menu.strength")));
                for (Level level : Level.values()) {
                    String key = level.name().toLowerCase(Locale.ROOT);
                    line.addChild(choice("pill level", key, strength == level, () -> strength = level, label("choice_name", Scene.text("level." + key))));
                }
            }
            Button start = button("start", this::begin);
            start.addClass("main");
            body.addChildren(modes, line, box("row", start, button("back", this::closeMenu)));
        } else {
            body.addChildren(label("menu_under", Scene.text("menu.others_play")), button("back", this::closeMenu));
        }
    }

    private UIElement choice(String classes, String id, boolean chosen, Runnable does, UIElement... inside) {
        UIElement choice = box("choice " + classes + (chosen ? " chosen" : ""), inside);
        choice.setId("choice_" + id.toLowerCase(Locale.ROOT));
        choice.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            scene.effects().announce(Cue.SELECT);
            does.run();
        });
        return choice;
    }

    private void closeMenu() {
        if (anew) {
            anew = false;
            return;
        }
        menuOpen = false;
        if (!board.isRunning() && !board.isWaiting() && scene.picture().winner() == null) {
            onClose();
        }
    }

    /** The same battle once more, whoever chose it. */
    private void again() {
        scene.ask(BoardAct.Action.BEGIN, board.mode().ordinal(), scene.seenFrom().ordinal(), board.strength().ordinal());
    }

    private void begin() {
        // the menu goes as the new battle comes
        scene.ask(BoardAct.Action.BEGIN, mode.ordinal(), as.ordinal(), strength.ordinal());
    }

    private static final String LSS = """
            .hud { width: 100%; height: 100%; position: absolute; transition: opacity 0.3 quad_out; }
            .hud.away { opacity: 0; }
            text, label { font: es_examples_tabletop:toys; text-shadow: false; text-color: #f6e9cc; font-size: 8; height: 10; vertical-align: center; }
            .row { flex-direction: row; gap-all: 5; justify-content: center; align-items: center; }

            button { base-background: sdf(#ffa62c30, 4, 1, #ffd9a850); hover-background: sdf(#ffcc3c38, 4, 1, #ffffe6a0);
                pressed-background: sdf(#ff7c1c26, 4, 1, #ffd9a850); height: 16; padding-horizontal: 7; }
            button text { font-size: 8; text-color: #fff3d8; height: 100%; vertical-align: center; }
            button.main { base-background: sdf(#fff0b840, 5, 1.2, #ffa62c30); hover-background: sdf(#ffffd468, 5, 1.2, #ffcc3c38);
                pressed-background: sdf(#ffd09a30, 5, 1.2, #ff7c1c26); height: 21; padding-horizontal: 14; }
            button.main text { text-color: #5a1a1c; font-size: 10; }

            .own { position: absolute; left: 4; top: 4; width: 138; height: 21; flex-direction: row; align-items: center; padding-horizontal: 5;
                gap-all: 2; background: sprite(es_examples_tabletop:textures/gui/panel_own.png); }
            .own_icon { width: 15; height: 15; }
            .own_text { width: 24; font-size: 9; }
            .beds { width: 32; }
            .own_text.full { text-color: #ff8a68; }
            .middle { position: absolute; top: 4; height: 21; flex-direction: row; align-items: center;
                padding-horizontal: 8; background: sprite(es_examples_tabletop:textures/gui/panel_middle.png); }
            .versus { text-wrap: hover_roll; }
            .clock { width: 26; font-size: 9; horizontal-align: right; text-color: #f0c66c; }
            .top_right { position: absolute; right: 4; top: 6; flex-direction: row; gap-all: 3; }

            .called { position: absolute; left: 4; top: 42; gap-all: 2; align-items: flex-start; }
            .call { background: sdf(#d8142244, 4, 1, #c0b08a48); height: 14; padding-horizontal: 6; justify-content: center; }
            .call.bad { background: sdf(#e8a02028, 4, 1, #ffffc070); }
            .call_text { adaptive-width: true; }

            .map_frame { position: absolute; left: 4; bottom: 4; width: 121; height: 94; align-items: center; justify-content: center;
                background: sprite(es_examples_tabletop:textures/gui/panel_map.png); }
            .map { width: 108; height: 81; }
            .idle { position: absolute; left: 4; bottom: 100; flex-direction: row; height: 19; width: 38; align-items: center; justify-content: center;
                background: sdf(#fff6e9cc, 4, 1.2, #ffba2c26); gap-all: 2; }
            .idle:hover { background: sdf(#fffff8e2, 4, 1.2, #ffde8c28); }
            .idle_icon { width: 15; height: 15; }
            .idle_count { width: 13; font-size: 9; text-color: #34221e; }

            .groups { position: absolute; bottom: 69; flex-direction: row; gap-all: 2; }
            .chip { background: sdf(#f0f6e9cc, 3, 1, #ffba2c26); height: 13; padding-horizontal: 5; justify-content: center; }
            .chip:hover { background: sdf(#fffff8e2, 3, 1, #ffde8c28); }
            .chip_text { adaptive-width: true; font-size: 7; text-color: #34221e; }

            .selection { position: absolute; bottom: 4; height: 62; padding-all: 5;
                background: sprite(es_examples_tabletop:textures/gui/panel_selection.png); }
            .tiles { flex-direction: row; flex-wrap: wrap; gap-all: 1; justify-content: center; }
            .tile { width: 19; height: 25; padding-all: 1.5; align-items: center; background: sprite(es_examples_tabletop:textures/gui/card_small.png); }
            .tile:hover { background: sprite(es_examples_tabletop:textures/gui/card_small_hover.png); }
            .tile.empty { background: sprite(es_examples_tabletop:textures/gui/card_empty.png); }
            .tile_icon { width: 17; height: 17; }
            .more { position: absolute; right: 2; top: -13; adaptive-width: true; text-shadow: true; font-size: 9; }
            .bar { width: 100%; height: 3.5; padding-all: 0.5; background: rect(#ff2a1a18, 1); }
            .tile .bar { width: 15; }
            .bar_full { height: 100%; }
            .well .bar_full { background: rect(#ff5cb85a, 1); }
            .hurt .bar_full { background: rect(#fff0b840, 1); }
            .dying .bar_full { background: rect(#ffe04a3c, 1); }
            .work .bar_full { background: rect(#ff5a9ce6, 1); }
            .one { flex-direction: row; gap-all: 6; width: 100%; height: 100%; align-items: center; }
            .portrait { width: 47; height: 49; padding-all: 2; align-items: center; justify-content: center;
                background: sprite(es_examples_tabletop:textures/gui/card_portrait.png); }
            .card_picture { width: 43; height: 43; }
            .words { flex: 1; gap-all: 1.5; }
            .name { font-size: 10; height: 11; text-color: #f8d27c; }
            .detail { text-color: #d6cdb8; font-size: 7; height: 8; }
            .queue { flex-direction: row; gap-all: 2; }
            .words .queue { margin-top: 0; }

            .card { position: absolute; right: 4; bottom: 4; width: 115; height: 94; padding-all: 5; flex-direction: row; flex-wrap: wrap; gap-all: 1.5;
                align-content: flex-start; background: sprite(es_examples_tabletop:textures/gui/panel_card.png); }
            .command { width: 34; height: 27; align-items: center; justify-content: center; background: sprite(es_examples_tabletop:textures/gui/card.png); }
            .command:hover { background: sprite(es_examples_tabletop:textures/gui/card_hover.png); }
            .command.on { background: sprite(es_examples_tabletop:textures/gui/card_on.png); }
            .command.cannot { opacity: 0.42; }
            .command_icon { width: 23; height: 23; margin-left: 4; }
            .key { position: absolute; left: 1.5; top: 1.5; height: 8.5; padding-horizontal: 2; background: sdf(#ff1d3a72, 2); }
            .key_text { font-size: 7; height: 8; adaptive-width: true; text-color: #ffe6a0; }

            .hint_box { position: absolute; left: 0; width: 100%; top: 27; height: 13; align-items: center; }
            .hint_paper { height: 12; padding-horizontal: 7; justify-content: center; background: sdf(#90101a34, 6); }
            .hint { font-size: 7; height: 9; adaptive-width: true; }

            .band { position: absolute; background: sdf(#30f0c66c, 0, 1, #fff0c66c); }
            .pointer { position: absolute; width: 16; height: 16; }

            .shade { position: absolute; width: 100%; height: 100%; align-items: center; justify-content: center; background: rect(#70050a18); }
            .result_shade { background: rect(#30000000); justify-content: flex-start; padding-top: 50; }
            .ribbon { position: absolute; width: 236; height: 44; left: 50%; margin-left: -118; top: -24; background: sprite(es_examples_tabletop:textures/gui/ribbon.png); }
            .title { font-size: 17; height: 36; margin-top: 2; width: 100%; horizontal-align: center; text-color: #fff3d8; text-shadow: true; }
            .menu { width: 344; height: 224; margin-top: 18; background: sprite(es_examples_tabletop:textures/gui/panel_menu.png); }
            .poster { position: absolute; left: 5.75; top: 5.5; width: 332.5; height: 92; }
            .menu_body { position: absolute; left: 6; width: 332; top: 99; height: 118; align-items: center; justify-content: center; gap-all: 5; }
            .menu_under { font-size: 9; adaptive-width: true; margin-bottom: 4; }
            .menu_line { flex-direction: row; gap-all: 3; height: 21; align-items: center; }
            .line_name { text-color: #b9b4b0; adaptive-width: true; margin-horizontal: 3; }
            .choice { align-items: center; }
            .choice_name { horizontal-align: center; adaptive-width: true; font-size: 8; }
            .mode { width: 76; height: 56; padding-top: 2; background: sprite(es_examples_tabletop:textures/gui/card_mode.png); }
            .mode:hover { background: sprite(es_examples_tabletop:textures/gui/card_mode_hover.png); }
            .mode.chosen { background: sprite(es_examples_tabletop:textures/gui/card_mode_on.png); }
            .mode .choice_name { text-color: #34221e; font-size: 7; }
            .mode_pictures { flex-direction: row; height: 40; justify-content: center; align-items: center; }
            .mode_picture { width: 39; height: 39; }
            .close { margin-left: -9; }
            .pill { height: 20; flex-direction: row; justify-content: center; gap-all: 2; background: sdf(#ff1c3160, 4, 1, #ff56709c); }
            .pill:hover { background: sdf(#ff2c4a88, 4, 1, #ffa8bce0); }
            .pill.chosen { background: sdf(#ffa62c30, 4, 1.2, #fff0c66c); }
            .as { width: 48; }
            .as_picture { width: 18; height: 18; }
            .level { width: 40; }
            .result { width: 250; height: 118; align-items: center; justify-content: flex-end; padding-bottom: 12; gap-all: 8;
                background: sprite(es_examples_tabletop:textures/gui/panel_result.png); }
            .result.lost .ribbon, .lost .ribbon { background: sprite(es_examples_tabletop:textures/gui/ribbon_lost.png); }
            .result button { padding-horizontal: 5; }
            .result_words { flex-direction: row; gap-all: 8; width: 226; align-items: center; }
            .result_reason { flex: 1; height: 40; text-wrap: wrap; font-size: 9; }
            """;
}
