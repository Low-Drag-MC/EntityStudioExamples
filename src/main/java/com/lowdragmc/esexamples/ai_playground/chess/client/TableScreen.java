package com.lowdragmc.esexamples.ai_playground.chess.client;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.esexamples.ai_playground.chess.ChessAct;
import com.lowdragmc.esexamples.ai_playground.chess.ChessExample;
import com.lowdragmc.esexamples.ai_playground.chess.ChessTableComponent;
import com.lowdragmc.esexamples.ai_playground.chess.PieceBody;
import com.lowdragmc.esexamples.ai_playground.chess.Seat;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Game;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Level;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Move;
import com.lowdragmc.esexamples.ai_playground.chess.rules.PieceType;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Result;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Side;
import com.lowdragmc.esexamples.ai_playground.chess.rules.Square;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The board from above, with everything a game of chess needs round it. The board itself is the way to play: a click picks
 * a piece and a second sends it, the right button turns the view and the wheel brings it nearer. All of this makes way
 * while the pieces fight.
 */
final class TableScreen extends ModularUIScreen {

    private static final String KEY = ChessExample.NS + ".table.";
    private static final int[] WORTH = {1, 3, 3, 5, 9, 0};
    /** A press of the resigning button counts when it is pressed again within so many ticks. */
    private static final int SURE = 60;
    /** How many full moves of the game are seen at once. */
    private static final int ROWS = 13;

    /** What was chosen for the last game, for the next. */
    private static ChessAct.With with = ChessAct.With.COMPUTER;
    /** The side one plays by its ordinal, or 2 for whichever. */
    private static int as = 0;
    private static int strength = Level.CASUAL.number();

    private final Stage stage;
    private final ChessTableComponent table;
    private final UIElement root;
    private final UIElement hud = box("hud");
    private final UIElement bars = box("bars");
    private final SeatCard far = new SeatCard();
    private final SeatCard near = new SeatCard();
    private final Label status = label("status_text");
    private final UIElement statusBox = box("status");
    private final Label hint = label("hint");
    private final UIElement hintBox = box("hint_box");
    private final UIElement offer = box("panel offer");
    private final UIElement moves = box("panel moves");
    private final ScrollerView sheet = new ScrollerView();
    private final UIElement promotion = box("shade");
    private final Map<PieceType, UIElement> promotions = new EnumMap<>(PieceType.class);
    private final UIElement menu = box("shade");
    private final UIElement menuPanel = box("panel menu");
    private final UIElement result = box("shade result_shade");
    private final Label resultTitle = label("result_title");
    private final Label resultReason = label("result_reason");
    private final Button takeBack = button("take_back", this::takeBack);
    private final Button draw = button("draw", () -> ask(ChessAct.Action.DRAW));
    private final Button resign = button("resign", this::resign);
    private final Button films = button("films", this::toggleFilms);
    private final Button again = button("again", () -> again(false));
    private final Button change = button("switch", () -> again(true));

    private boolean menuOpen;
    private boolean resultSeen;
    /** The empty seat was asked for. */
    private boolean joins;
    /** Which side is looked at the board from. */
    private Side behind;
    private float lastX = Float.NaN;
    private float lastY;
    private boolean turning;
    private int sure;
    private int round;
    private List<String> written = List.of();
    private String menuShows = "";

    private TableScreen(Stage stage, UIElement root) {
        super(ModularUI.of(UI.of(root, Stylesheet.parse(LSS))), Component.translatable(KEY + "title"));
        this.stage = stage;
        this.root = root;
        // the interface is as large as its root says before any style is read
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        table = stage.table();
        round = table.round();
        Side mine = table.sideOf(self());
        behind = mine == null ? Side.WHITE : mine;
        menuOpen = mine == null && (table.mayBegin(self()) || table.mayJoin(self()));
        resultSeen = table.game().isOver();
        build();
        listen();
        refresh();
        stage.camera().open(behind);
    }

    static void open(Stage stage) {
        Minecraft.getInstance().setScreen(new TableScreen(stage, box("root")));
    }

    static boolean isOpen() {
        return Minecraft.getInstance().screen instanceof TableScreen;
    }

    private static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    @Override
    public void removed() {
        super.removed();
        stage.hand().pick(null);
        stage.hand().point(null);
        stage.camera().close();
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

    private static Label label(String classes, String key) {
        return label(classes).setValue(Component.translatable(KEY + key));
    }

    private static Button button(String key, Runnable does) {
        Button button = new Button();
        button.setText(Component.translatable(KEY + key));
        button.setOnClick(event -> does.run());
        button.setId(key);
        return button;
    }

    /** A piece's portrait. */
    private static UIElement portrait(Side side, PieceType type, String classes) {
        UIElement element = box(classes);
        element.style(style -> style.backgroundTexture(SpriteTexture.of(ChessExample.NS + ":textures/gui/"
                + type.name().toLowerCase(Locale.ROOT) + "_" + PieceBody.court(side) + ".png")));
        return element;
    }

    private static Component side(Side side) {
        return Component.translatable(KEY + side.name().toLowerCase(Locale.ROOT));
    }

    static Component name(PieceType type) {
        return Component.translatable(ChessExample.NS + ".piece." + type.name().toLowerCase(Locale.ROOT));
    }

    private Component name(Seat seat) {
        return switch (seat.kind()) {
            case EMPTY -> Component.translatable(KEY + "empty_seat");
            case PLAYER -> Component.literal(seat.name());
            case COMPUTER -> Component.translatable(KEY + "computer", level(table.strength()));
        };
    }

    private static Component level(Level level) {
        return Component.translatable(KEY + "level." + level.name().toLowerCase(Locale.ROOT));
    }

    /** One of the two players: whose court, what they have taken, and whether it is on them. */
    private final class SeatCard {
        private final UIElement card = box("panel seat");
        private final UIElement picture = box("seat_picture");
        private final Label name = label("seat_name");
        private final Label doing = label("seat_doing");
        private final UIElement taken = box("taken");
        private String shows = "";

        SeatCard() {
            card.addChildren(picture, box("seat_words", name, doing, taken));
        }

        void show(Side side) {
            Game game = table.game();
            Seat seat = table.seat(side);
            boolean turn = table.isPlaying() && !stage.isBusy() && game.sideToMove() == side;
            card.removeClass("turn_ivory");
            card.removeClass("turn_ember");
            if (turn) {
                card.addClass("turn_" + PieceBody.court(side));
            }
            int dots = seat.isComputer() && turn ? 1 + self().tickCount / 8 % 3 : 0;
            doing.setValue(dots > 0
                    ? Component.translatable(KEY + "thinks").append(".".repeat(dots))
                    : side(side));
            List<PieceType> captured = new ArrayList<>();
            int worth = 0;
            for (Move move : stage.shownMoves()) {
                if (move.isPromotion()) {
                    worth += (move.side() == side ? 1 : -1) * (WORTH[move.promotion().ordinal()] - 1);
                }
                if (move.isCapture()) {
                    worth += (move.side() == side ? 1 : -1) * WORTH[move.captured().type().ordinal()];
                    if (move.side() == side) {
                        captured.add(move.captured().type());
                    }
                }
            }
            String now = side + seat.name() + seat.kind() + table.strength() + captured + worth;
            if (now.equals(shows)) {
                return;
            }
            shows = now;
            name.setValue(name(seat));
            picture.clearAllChildren();
            picture.addChild(portrait(side, PieceType.KING, "seat_king"));
            taken.clearAllChildren();
            captured.sort(Comparator.comparing(type -> -WORTH[type.ordinal()]));
            captured.forEach(type -> taken.addChild(portrait(side.other(), type, "taken_piece")));
            if (worth > 0) {
                taken.addChild(label("ahead").setValue(Component.literal("+" + worth)));
            }
        }
    }

    // ---- what is on the screen

    private void build() {
        bars.addChildren(box("bar bar_top"), box("bar bar_bottom"));
        statusBox.addChild(status);
        hintBox.addChild(hint);
        UIElement answers = box(
                "row", button("accept", () -> ask(ChessAct.Action.DRAW)), button("decline", () -> ask(ChessAct.Action.DECLINE)));
        offer.addChildren(label("offer_text", "offers_draw"), answers);

        sheet.addClass("sheet");
        sheet.scrollerStyle(style -> style.mode(ScrollerMode.VERTICAL)
                .horizontalScrollDisplay(ScrollDisplay.NEVER)
                .verticalScrollDisplay(ScrollDisplay.NEVER));
        sheet.viewPort(port -> port.style(style -> style.backgroundTexture(IGuiTexture.EMPTY)));
        moves.addChildren(label("moves_title", "moves"), sheet);

        UIElement actions = box("actions", takeBack, draw, resign, button("turn", this::turnRound), films,
                button("new_game", () -> menuOpen = true), button("leave", this::onClose));
        hud.addChildren(box("cards", far.card, near.card), box("top", statusBox, hintBox, offer), moves, box("bottom", actions));

        UIElement choices = box("row");
        for (PieceType type : PieceType.PROMOTIONS) {
            UIElement card = box("choice");
            promotions.put(type, card);
            card.addEventListener(UIEvents.MOUSE_DOWN, event -> stage.hand().promote(type));
            choices.addChild(card);
        }
        promotion.addChild(box("panel promotion", label("menu_title", "promote"), choices));
        menu.addChild(menuPanel);
        result.addChild(box("panel result", resultTitle, resultReason, box("row",
                again, change, button("look", () -> resultSeen = true))));
        nameFilms();
        root.addChildren(bars, hud, promotion, result, menu);
    }

    private void listen() {
        root.addEventListener(UIEvents.TICK, event -> tick0());
        root.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (onBoard(event)) {
                if (event.button == 0) {
                    stage.hand().click(pointed(event));
                } else if (event.button == 1) {
                    turning = true;
                }
            }
        });
        root.addEventListener(UIEvents.MOUSE_UP, event -> {
            if (event.button == 1) {
                turning = false;
            }
        }, true);
        root.addEventListener(UIEvents.MOUSE_MOVE, event -> {
            if (turning && !Float.isNaN(lastX)) {
                stage.camera().orbit((lastX - event.x) * 0.012f, (event.y - lastY) * 0.008f, 1f);
            }
            lastX = event.x;
            lastY = event.y;
            stage.hand().point(onBoard(event) && !turning ? pointed(event) : null);
        });
        root.addEventListener(UIEvents.MOUSE_WHEEL, event -> {
            if (onBoard(event)) {
                stage.camera().orbit(0f, 0f, event.deltaY > 0 ? 0.88f : 1.14f);
            }
        });
    }

    /** Whether it is the board that is under the pointer, not something of the interface. */
    private boolean onBoard(UIEvent event) {
        return !menuOpen && !promotion.isDisplayed() && !result.isDisplayed()
                && (event.target == root || event.target == hud || event.target == bars || event.target.hasClass("through"));
    }

    @Nullable
    private Square pointed(UIEvent event) {
        Vec3[] ray = GameSelection.ray(event.x / width, event.y / height);
        return ray == null ? null : stage.hand().pointed(ray[0], ray[1]);
    }

    private void tick0() {
        if (!Stage.ALL.contains(stage) || !self().isAlive()) {
            onClose();
            return;
        }
        if (table.round() != round) {
            round = table.round();
            resultSeen = false;
            menuOpen = false;
            Side mine = table.sideOf(self());
            if (mine != null && mine != behind && !(table.plays(self(), Side.WHITE) && table.plays(self(), Side.BLACK))) {
                behind = mine;
                stage.camera().sitBehind(mine);
            }
        }
        if (joins && table.sideOf(self()) != null) {
            joins = false;
            menuOpen = false;
            behind = table.sideOf(self());
            stage.camera().sitBehind(behind);
        }
        if (sure > 0 && --sure == 0) {
            resign.setText(Component.translatable(KEY + "resign"));
        }
        refresh();
    }

    private void refresh() {
        Game game = table.game();
        boolean filming = stage.camera().isFilming();
        toggle(hud, "away", filming || menuOpen);
        toggle(bars, "shut", filming);
        far.show(behind.other());
        near.show(behind);
        showStatus(game);
        write(game);

        Side mine = table.sideOf(self());
        boolean plays = mine != null && table.isPlaying();
        takeBack.setDisplay(plays && table.mayTakeBack());
        takeBack.setActive(!game.moves().isEmpty());
        draw.setDisplay(plays);
        draw.setText(Component.translatable(KEY + (game.claimableDraw().isPresent() ? "claim_draw" : "draw")));
        resign.setDisplay(plays);
        offer.setDisplay(plays && table.drawOffer() == mine.other());

        boolean promotes = stage.hand().promotes();
        if (promotes && !promotion.isDisplayed()) {
            promotions.forEach((type, card) -> {
                card.clearAllChildren();
                card.addChildren(portrait(game.sideToMove(), type, "choice_picture"), label("choice_name").setValue(name(type)));
            });
        }
        promotion.setDisplay(promotes);

        if (menuOpen) {
            showMenu();
        }
        menu.setDisplay(menuOpen);

        boolean over = stage.hasEnded() && game.isOver() && !resultSeen && !menuOpen;
        if (over && !result.isDisplayed()) {
            showResult(game.result());
        }
        result.setDisplay(over);
        // who only looked on has nothing to play again
        again.setDisplay(mine != null);
        change.setDisplay(mine != null);
        statusBox.setDisplay(!over);
        hintBox.setDisplay(hintBox.isDisplayed() && !over);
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

    private void showStatus(Game game) {
        boolean check = table.isPlaying() && !stage.isBusy() && game.position().inCheck();
        Component text;
        if (stage.isMoving()) {
            Move move = game.moves().get(stage.told() - 1);
            text = Component.empty().append(side(move.side())).append("  ").append(name(move.piece().type())).append(" ")
                    .append(game.sanMoves().get(stage.told() - 1));
        } else if (game.isOver() && !stage.isBusy()) {
            text = outcome(game.result());
        } else if (game.isOver() || stage.isBusy()) {
            text = Component.translatable(KEY + "title");
        } else if (!table.isPlaying()) {
            boolean waits = table.sideOf(self()) != null;
            text = Component.translatable(KEY + (waits ? "waits_for_friend" : "nobody_plays"));
        } else if (check) {
            text = Component.translatable(KEY + "check");
        } else if (table.mayMove(self())) {
            text = Component.translatable(KEY + "your_turn", side(game.sideToMove()));
        } else {
            text = Component.translatable(KEY + "turn_of", side(game.sideToMove()));
        }
        status.setValue(text);
        toggle(statusBox, "check", check);
        PieceBody named = stage.hand().named();
        boolean fresh = game.moves().isEmpty() && !stage.isBusy() && table.isPlaying();
        hintBox.setDisplay(named != null || fresh);
        if (named != null) {
            hint.setValue(Component.empty().append(name(named.type()).copy().withColor(0xFFF4D78C)).append("  ")
                    .append(Component.translatable(ChessExample.NS + ".piece." + named.name() + ".says")));
        } else if (fresh) {
            hint.setValue(Component.translatable(KEY + "hint"));
        }
    }

    /** The moves as they are written down, the last one lit. */
    private void write(Game game) {
        List<String> now = game.sanMoves().subList(0, stage.told());
        if (now.equals(written) && !sheet.viewContainer.getChildren().isEmpty()) {
            return;
        }
        written = List.copyOf(now);
        sheet.clearAllScrollViewChildren();
        UIElement last = null;
        for (int i = 0; i < Math.max(1, now.size()); i += 2) {
            UIElement row = box("move_row", label("move_number").setValue(Component.literal(i / 2 + 1 + ".")));
            for (int j = i; j < i + 2; j++) {
                Label move = label(j == now.size() - 1 ? "move move_last" : "move");
                move.setValue(Component.literal(j < now.size() ? now.get(j) : ""));
                row.addChild(move);
            }
            sheet.addScrollViewChild(row);
            last = row;
        }
        int rows = Math.max(1, (now.size() + 1) / 2);
        moves.layout(layout -> layout.height(Math.min(ROWS, rows) * 10 + 34));
        sheet.scrollToChildDelayed(last);
    }

    private static Component outcome(Result result) {
        return Component.translatable(KEY + "outcome." + result.outcome().name().toLowerCase(Locale.ROOT));
    }

    private void showResult(Result end) {
        resultTitle.setValue(outcome(end));
        MutableComponent why = Component.translatable(KEY + "reason." + end.reason().name().toLowerCase(Locale.ROOT));
        int moves = (table.game().moves().size() + 1) / 2;
        resultReason.setValue(why.append("  ").append(Component.translatable(KEY + "in_moves", moves)));
        toggle(result, "won_ivory", end.outcome() == Result.Outcome.WHITE_WINS);
        toggle(result, "won_ember", end.outcome() == Result.Outcome.BLACK_WINS);
    }

    // ---- a new game

    private void showMenu() {
        boolean begins = table.mayBegin(self());
        boolean joins = table.mayJoin(self());
        String now = begins + " " + joins + " " + with + as + strength + table.isPlaying();
        if (now.equals(menuShows)) {
            return;
        }
        menuShows = now;
        menuPanel.clearAllChildren();
        menuPanel.addChildren(label("menu_title", "title"), label("menu_under", "under_title"));
        if (joins) {
            Side free = table.seat(Side.WHITE).isEmpty() ? Side.WHITE : Side.BLACK;
            Button join = button("join", () -> {
                ask(ChessAct.Action.JOIN);
                this.joins = true;
            });
            join.setText(Component.translatable(KEY + "join", name(table.seat(free.other())), side(free)));
            join.addClass("main");
            menuPanel.addChild(join);
        }
        if (begins) {
            UIElement modes = box("row");
            for (ChessAct.With one : ChessAct.With.values()) {
                String key = "with." + one.name().toLowerCase(Locale.ROOT);
                UIElement pictures = switch (one) {
                    case COMPUTER -> box("mode_pictures", portrait(Side.WHITE, PieceType.KING, "mode_picture"));
                    case FRIEND -> box("mode_pictures", portrait(Side.WHITE, PieceType.PAWN, "mode_picture"),
                            portrait(Side.BLACK, PieceType.PAWN, "mode_picture close"));
                    case SELF -> box("mode_pictures", portrait(Side.WHITE, PieceType.QUEEN, "mode_picture"),
                            portrait(Side.BLACK, PieceType.QUEEN, "mode_picture close"));
                    case NOBODY -> box("mode_pictures", portrait(Side.WHITE, PieceType.ROOK, "mode_picture"),
                            portrait(Side.BLACK, PieceType.ROOK, "mode_picture close"));
                };
                modes.addChild(tile("mode", with == one, () -> with = one, pictures, label("tile_name", key)));
            }
            menuPanel.addChildren(modes);
            if (with == ChessAct.With.COMPUTER || with == ChessAct.With.FRIEND) {
                menuPanel.addChild(line("play_as",
                        tile("as", as == 0, () -> as = 0, portrait(Side.WHITE, PieceType.KING, "as_picture"), label("tile_name", "white")),
                        tile("as", as == 1, () -> as = 1, portrait(Side.BLACK, PieceType.KING, "as_picture"), label("tile_name", "black")),
                        tile("as", as == 2, () -> as = 2, label("as_picture any").setValue(Component.literal("?")),
                                label("tile_name", "either"))));
            }
            if (with == ChessAct.With.COMPUTER || with == ChessAct.With.NOBODY) {
                List<UIElement> levels = new ArrayList<>();
                for (Level level : Level.values()) {
                    Label name = label("tile_name").setValue(level(level));
                    levels.add(tile("level", strength == level.number(), () -> strength = level.number(), name));
                }
                menuPanel.addChild(line("strength", levels.toArray(UIElement[]::new)));
            }
            Button start = button("start", this::begin);
            start.addClass("main");
            menuPanel.addChild(box("row", start, button("back", this::closeMenu)));
        } else {
            menuPanel.addChildren(label("menu_under", "others_play"), button("back", this::closeMenu));
        }
    }

    private static UIElement line(String key, UIElement... tiles) {
        return box("menu_line", label("line_name", key), box("row", tiles));
    }

    private UIElement tile(String classes, boolean chosen, Runnable does, UIElement... inside) {
        UIElement tile = box("tile " + classes + (chosen ? " chosen" : ""), inside);
        tile.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            stage.effects().announce("hover", 0.5f);
            does.run();
        });
        return tile;
    }

    private void closeMenu() {
        menuOpen = false;
        if (table.sideOf(self()) == null && !table.isPlaying()) {
            onClose();
        }
    }

    private void begin() {
        int plays = as == 2 ? self().getRandom().nextInt(2) : as;
        // the menu goes as the new game comes
        stage.hand().ask(ChessAct.Action.BEGIN, with.ordinal(), plays, strength);
    }

    private void again(boolean change) {
        stage.hand().ask(ChessAct.Action.AGAIN, change ? 1 : 0, 0, 0);
    }

    // ---- the buttons

    private void ask(ChessAct.Action action) {
        stage.hand().ask(action, 0, 0, 0);
    }

    private void takeBack() {
        stage.hand().pick(null);
        ask(ChessAct.Action.TAKE_BACK);
    }

    private void resign() {
        if (sure > 0) {
            sure = 1;
            ask(ChessAct.Action.RESIGN);
        } else {
            sure = SURE;
            resign.setText(Component.translatable(KEY + "resign_sure"));
        }
    }

    private void turnRound() {
        behind = behind.other();
        stage.camera().sitBehind(behind);
    }

    private void toggleFilms() {
        stage.camera().films(!stage.camera().films());
        nameFilms();
    }

    private void nameFilms() {
        films.setText(Component.translatable(KEY + (stage.camera().films() ? "films" : "films_off")));
    }

    private static final String LSS = """
            .hud { width: 100%; height: 100%; position: absolute; transition: opacity 0.35 quad_out; }
            .hud.away { opacity: 0; }
            text, label { text-shadow: false; text-color: #efe6d2; font-size: 8; height: 10; vertical-align: center; }
            .panel { background: sdf(#e0120f16, 5, 1, #60c9a45c); padding-all: 6; gap-all: 4; }
            .row { flex-direction: row; gap-all: 4; justify-content: center; align-items: center; }

            .bars { width: 100%; height: 100%; position: absolute; }
            .bar { position: absolute; width: 100%; height: 10%; background: rect(#ff000000); transition: transform 0.45 quad_out; }
            .bar_top { top: 0; transform: translateY(-101%); }
            .bar_bottom { bottom: 0; transform: translateY(101%); }
            .bars.shut .bar_top { transform: translateY(0); }
            .bars.shut .bar_bottom { transform: translateY(0); }

            button { base-background: sdf(#e0241d2a, 4, 1, #70c9a45c); hover-background: sdf(#f04a3a26, 4, 1, #ffe8c877);
                pressed-background: sdf(#ff120f16, 4, 1, #ffc9a45c); height: 16; padding-horizontal: 5; }
            button text { font-size: 8; text-color: #efe6d2; height: 100%; vertical-align: center; }
            button.__disabled__ text { text-color: #6d6558; }
            .main { base-background: sdf(#f0a8762c, 4, 1, #ffe8c877); hover-background: sdf(#ffd09a40, 4, 1, #fffff0c0); height: 20; }
            .main text { text-color: #1a130a; font-size: 9; }

            .cards { position: absolute; left: 6; top: 6; bottom: 28; justify-content: space-between; }
            .seat { flex-direction: row; width: 134; height: 38; padding-all: 4; gap-all: 5; align-items: center;
                transition: background 0.25; }
            .turn_ivory { background: sdf(#f01a2028, 5, 1.5, #ff6fe0ff); }
            .turn_ember { background: sdf(#f02a1a12, 5, 1.5, #ffff9a30); }
            .seat_picture { width: 30; height: 30; background: sdf(#80000000, 4); }
            .seat_king { width: 30; height: 30; }
            .seat_words { flex: 1; gap-all: 0; }
            .seat_name { font-size: 9; }
            .seat_doing { text-color: #a89c86; font-size: 7; height: 8; }
            .taken { flex-direction: row; height: 12; align-items: center; }
            .taken_piece { width: 12; height: 12; margin-right: -6.5; }
            .ahead { text-color: #c9a45c; font-size: 7; margin-left: 9; width: 16; }

            .top { position: absolute; left: 100; right: 100; top: 6; align-items: center; gap-all: 4; }
            .status { background: sdf(#e0120f16, 8, 1, #60c9a45c); height: 18; padding-horizontal: 12; justify-content: center;
                transition: background 0.2; }
            .status_text { font-size: 9; text-color: #f4e3b4; adaptive-width: true; }
            .status.check { background: sdf(#f0701410, 8, 1, #ffff7050); }
            .offer { align-items: center; }
            .offer_text { adaptive-width: true; }

            .moves { position: absolute; right: 6; top: 6; width: 92; }
            .moves_title { horizontal-align: center; text-color: #c9a45c; }
            .sheet { flex: 1; width: 100%; }
            .move_row { flex-direction: row; height: 10; width: 100%; }
            .move_number { width: 17; text-color: #7d7362; font-size: 7; }
            .move { flex: 1; font-size: 8; }
            .move_last { text-color: #ffd36a; }

            .bottom { position: absolute; left: 0; right: 0; bottom: 6; align-items: center; gap-all: 3; }
            .actions { flex-direction: row; gap-all: 3; }
            .hint_box { background: sdf(#a0120f16, 6); height: 13; padding-horizontal: 8; justify-content: center; }
            .hint { text-color: #d8ccb2; font-size: 7; adaptive-width: true; }

            .shade { position: absolute; width: 100%; height: 100%; align-items: center; justify-content: center; background: rect(#59000000); }
            .result_shade { background: rect(#00000000); justify-content: flex-start; padding-top: 34; }
            .menu { align-items: center; padding-all: 10; gap-all: 6; }
            .menu_title { font-size: 15; height: 17; text-color: #f4d78c; adaptive-width: true; }
            .menu_under { text-color: #a89c86; adaptive-width: true; }
            .menu_line { align-items: center; gap-all: 2; }
            .line_name { text-color: #a89c86; adaptive-width: true; font-size: 7; }
            .tile { background: sdf(#a01e1824, 4, 1, #38c9a45c); align-items: center; padding-all: 3; transition: background 0.12; }
            .tile:hover { background: sdf(#d03a2e24, 4, 1, #a0e8c877); }
            .tile.chosen { background: sdf(#e04a3a20, 4, 1.5, #ffffd36a); }
            .tile_name { horizontal-align: center; adaptive-width: true; font-size: 8; }
            .mode { width: 66; height: 54; }
            .mode_pictures { flex-direction: row; height: 36; justify-content: center; }
            .mode_picture { width: 36; height: 36; }
            .close { margin-left: -14; }
            .as { width: 56; height: 38; }
            .as_picture { width: 22; height: 22; }
            .any { font-size: 16; horizontal-align: center; }
            .level { width: 47; height: 16; justify-content: center; }

            .promotion { align-items: center; padding-all: 8; }
            .choice { width: 54; height: 66; align-items: center; padding-all: 3; background: sdf(#a01e1824, 4, 1, #50c9a45c);
                transition: transform 0.12 quad_out; }
            .choice:hover { background: sdf(#e04a3a20, 4, 1.5, #ffffd36a); transform: scale(1.06); }
            .choice_picture { width: 48; height: 48; }
            .choice_name { horizontal-align: center; adaptive-width: true; }

            .result { align-items: center; padding-all: 10; padding-horizontal: 18; gap-all: 6; }
            .result_title { font-size: 18; height: 20; text-color: #f4d78c; adaptive-width: true; }
            .won_ivory .result_title { text-color: #a8ecff; }
            .won_ember .result_title { text-color: #ffb45a; }
            .result_reason { adaptive-width: true; text-color: #c8bca2; }
            """;
}
