package com.lowdragmc.esexamples.ai_playground.shop.client;

import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.box;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.button;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.isShown;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.label;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.number;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.picture;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.say;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.show;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.text;
import static com.lowdragmc.esexamples.ai_playground.shop.client.Parts.toggle;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.esexamples.ai_playground.shop.Customer;
import com.lowdragmc.esexamples.ai_playground.shop.Deal;
import com.lowdragmc.esexamples.ai_playground.shop.ShopAct;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Errand;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Haggle.Topic;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Slider;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.style.Stylesheet;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * At the counter, face to face with the owl: it is asked for goods, haggled with and praised here, a good is turned over
 * and shown to be broken, an errand is taken on, and its receipt is read.
 */
final class CounterScreen extends ModularUIScreen {

    /** How near a click must be to a place where a good may be flawed, and to the good itself, in blocks. */
    private static final double ON_SPOT = 0.085;
    private static final double ON_GOOD = 0.34;
    /** Further than this the mouse turns the good, nearer it points at something. */
    private static final float DRAGS = 4f;
    /** When each star is given, and the title after them, in ticks after the receipt has come. */
    private static final int[] STARS = {16, 27, 38};
    private static final int STAMPED = 54;
    /** The errand is given up when that is pressed again within so many ticks. */
    private static final int SURE = 60;

    private final ShopStage stage;
    private final ShopComponent shop;
    /** Shows a receipt to who is not at the counter. */
    private final boolean away;
    private final UIElement root;

    private final ListCard list = new ListCard();
    private final Label words = text("speech_words");
    private final UIElement speech = box("speech", words, box("speech_tail"), box("speech_tail_in"));
    private final UIElement errands = box("errands");
    private final UIElement goods = box("board goods");
    private final Map<Good, UIElement> tiles = new EnumMap<>(Good.class);
    private final Label waits = label("waits");
    private final UIElement waitsBox = box("waits_box", waits);
    private final Button givesUp = button("give_up", this::giveUp);
    private int sure;

    private final UIElement deal = box("board deal");
    private final UIElement dealPicture = box("deal_picture");
    private final Label dealName = label("deal_name");
    private final Label asks = label("asks");
    private final Label asked = label("asked");
    private final UIElement tags = box("tags");
    private final Slider slider = new Slider.Horizontal();
    private final Button offers = button("offer", this::offer);
    private final Button pays = button("pay", () -> act(ShopAct.Action.ACCEPT, 0));
    private final Map<Topic, Button> praises = new EnumMap<>(Topic.class);
    private final UIElement turning = box("board turning");

    private final UIElement receipt = box("shade");
    private final UIElement paper = box("receipt");
    private final UIElement[] stars = new UIElement[3];
    /** How many stars each errand is shown with. */
    private final int[] bests = new int[Errand.values().length];
    private final Label title = label("receipt_title");
    private int given;

    private boolean turns;
    private float pressX = Float.NaN;
    private float pressY;
    private float lastX;
    private float lastY;
    private boolean drags;
    @Nullable
    private Good dealt;
    private int ask;
    private String tagged = "";
    private String shows = "";

    private CounterScreen(ShopStage stage, boolean away, UIElement root) {
        super(ModularUI.of(UI.of(root, Stylesheet.parse(Parts.LSS + LSS))), say("title"));
        this.stage = stage;
        this.away = away;
        this.root = root;
        shop = stage.shop();
        // the interface is as large as its root says before any style is read
        root.layout(layout -> layout.widthPercent(100).heightPercent(100));
        build();
        root.addEventListener(UIEvents.TICK, event -> refresh());
        listen();
        refresh();
    }

    static void open(ShopStage stage) {
        if (isOpenAt(stage) || isOut(stage, false)) {
            return;
        }
        stage.ask(ShopAct.Action.TALK);
        stage.camera().open();
        Minecraft.getInstance().setScreen(new CounterScreen(stage, false, box("counter")));
    }

    /** The receipt alone, wherever one is. */
    static void receipt(ShopStage stage) {
        if (!isOut(stage, true)) {
            Minecraft.getInstance().setScreen(new CounterScreen(stage, true, box("counter")));
        }
    }

    /** Whether this player cannot be at the counter, or {@code away} from it with a receipt: the shop or they are gone, or carried off. */
    private static boolean isOut(ShopStage stage, boolean away) {
        LocalPlayer player = self();
        return !ShopStage.ALL.contains(stage) || player == null || !player.isAlive()
                || !away && stage.shop().keeper().carried() == player.getId();
    }

    static boolean isOpenAt(ShopStage stage) {
        return Minecraft.getInstance().screen instanceof CounterScreen screen && screen.stage == stage;
    }

    @Override
    public void removed() {
        super.removed();
        stage.owl().tempt(0f);
        if (turns) {
            stage.turns(false);
        }
        if (!away) {
            stage.camera().close();
            stage.ask(ShopAct.Action.LEAVE);
        }
    }

    private static LocalPlayer self() {
        return Minecraft.getInstance().player;
    }

    private void act(ShopAct.Action action, int number) {
        stage.ask(action, number);
    }

    // ---- what is on the screen

    private void build() {
        for (Errand errand : Errand.values()) {
            errands.addChild(errand(errand));
        }
        goods.addChild(label("board_title", say("ask_for")));
        UIElement grid = box("grid");
        for (Good good : Good.values()) {
            UIElement tile = box("tile", picture(good, "tile_picture"), Parts.coins(label("tile_price", number(good.price())), "tile_coins"));
            tile.setId("good_" + good.id());
            tile.addEventListener(UIEvents.CLICK, event -> {
                stage.effects().tell("ui_click", 0.5f);
                act(ShopAct.Action.ASK, good.ordinal());
            });
            tile.addEventListener(UIEvents.MOUSE_ENTER, event -> {
                stage.effects().tell("ui_hover", 0.25f);
                shows = "";
                dealtHover = good;
            });
            tile.addEventListener(UIEvents.MOUSE_LEAVE, event -> dealtHover = dealtHover == good ? null : dealtHover);
            tiles.put(good, tile);
            grid.addChild(tile);
        }
        goods.addChildren(grid, named);

        slider.sliderStyle(style -> style.trackSize(4).handleSize(11).sliderStep(1f));
        slider.addClass("slider");
        slider.setOnValueChanged(value -> offered());
        UIElement praise = box("row praise", label("asked", say("praise")));
        for (Topic topic : Topic.values()) {
            Button button = button("praise." + topic.name().toLowerCase(Locale.ROOT), () -> act(ShopAct.Action.PRAISE, topic.ordinal()));
            praises.put(topic, button);
            praise.addChild(button);
        }
        offers.addClass("main");
        deal.addChildren(
                box("deal_head", dealPicture, box("deal_words", dealName, box("deal_price", asked, Parts.coins(asks, "large"), tags)),
                        button("turn", () -> turn(true)), button("walk_away", () -> act(ShopAct.Action.WALK_AWAY, 0))),
                box("deal_offer", slider, offers, pays),
                praise);
        turning.addChildren(label("turn_hint", say("turn_hint")), button("turned", () -> turn(false)));

        for (int i = 0; i < stars.length; i++) {
            stars[i] = picture("star_empty", "star");
        }
        receipt.addChild(paper);
        show(receipt, false);
        waitsBox.addChildren(givesUp, button("leave", this::onClose));
        root.addChildren(box("corner", list.card), speech, errands, goods, box("bottom", deal, turning, waitsBox), receipt);
    }

    /** The good whose name is told under the board. */
    @Nullable
    private Good dealtHover;
    private final Label named = label("named");

    private UIElement errand(Errand errand) {
        UIElement pictures = box("row errand_goods");
        errand.list().forEach(good -> pictures.addChild(picture(good, "errand_good")));
        Label what = text("errand_text");
        what.setValue(Component.translatable(ShopExample.NS + ".errand." + errand.id() + ".text"));
        UIElement best = box("row");
        best.addClass("best");
        UIElement card = box("errand",
                label("errand_title", Component.translatable(ShopExample.NS + ".errand." + errand.id())),
                pictures, what,
                box("errand_facts",
                        Parts.coins(label("fact", number(errand.purse())), ""),
                        box("coins", picture("flame", "small_flame"), label("fact", Parts.clock(errand.seconds() * 20)))),
                best);
        card.setId("errand_" + errand.id());
        card.addEventListener(UIEvents.MOUSE_ENTER, event -> stage.effects().tell("ui_hover", 0.3f));
        card.addEventListener(UIEvents.CLICK, event -> act(ShopAct.Action.BEGIN, errand.ordinal()));
        return card;
    }

    private void listen() {
        root.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            if (event.target != root || event.button != 0) {
                return;
            }
            pressX = lastX = event.x;
            pressY = lastY = event.y;
            drags = false;
            if (!turns && !away && isOn(event, stage.place().world(ShopRoom.BELL).add(0, 0.08, 0), 0.16)) {
                act(ShopAct.Action.RING, 0);
            }
        });
        root.addEventListener(UIEvents.MOUSE_MOVE, event -> {
            if (Float.isNaN(pressX) || !turns) {
                return;
            }
            drags |= Math.hypot(event.x - pressX, event.y - pressY) > DRAGS;
            if (drags) {
                stage.turnBy((event.x - lastX) * 0.022f, (event.y - lastY) * 0.018f);
            }
            lastX = event.x;
            lastY = event.y;
        });
        root.addEventListener(UIEvents.MOUSE_UP, event -> {
            if (!Float.isNaN(pressX) && turns && !drags && event.button == 0) {
                point(event);
            }
            pressX = Float.NaN;
        }, true);
    }

    @Nullable
    private Vec3[] ray(UIEvent event) {
        return GameSelection.ray(event.x / width, event.y / height);
    }

    private boolean isOn(UIEvent event, Vec3 what, double near) {
        Vec3[] ray = ray(event);
        return ray != null && off(ray, what) < near;
    }

    /** How far a place is off a ray. */
    private static double off(Vec3[] ray, Vec3 what) {
        Vec3 way = ray[1].subtract(ray[0]).normalize();
        Vec3 to = what.subtract(ray[0]);
        return to.subtract(way.scale(to.dot(way))).length();
    }

    /** Shows the owl a place on the good, as it lies in one's hands. */
    private void point(UIEvent event) {
        Deal now = stage.deal();
        Vec3[] ray = ray(event);
        if (now == null || ray == null) {
            return;
        }
        Ware ware = stage.ware(now.good());
        Vec3 middle = stage.place().world(stage.middle());
        if (off(ray, middle) > ON_GOOD) {
            return;
        }
        int best = -1;
        double least = ON_SPOT;
        for (int i = 0; i < Good.SPOTS; i++) {
            Vec3 spot = ware.spot(i);
            // what is on its far side is not seen
            boolean near = spot != null && spot.distanceTo(ray[0]) < middle.distanceTo(ray[0]) + 0.05;
            double off = near ? off(ray, spot) : Double.MAX_VALUE;
            if (off < least && shop.stock().flaw(now.good()) == i) {
                least = off;
                best = i;
            }
        }
        act(ShopAct.Action.POINT, best);
        turn(false);
    }

    private void giveUp() {
        if (sure > 0) {
            sure = 1;
            act(ShopAct.Action.GIVE_UP, 0);
        } else {
            sure = SURE;
            givesUp.setText(say("give_up_sure"));
        }
    }

    private void turn(boolean on) {
        if (turns != on) {
            turns = on;
            stage.turns(on);
        }
    }

    private void offer() {
        stage.effects().tell("ui_offer", 0.7f);
        act(ShopAct.Action.OFFER, Math.round(slider.getValue()));
    }

    /** Another sum is thought of: the owl sees one's lips move, and its eyes say what it would make of it. */
    private void offered() {
        int coins = Math.round(slider.getValue());
        offers.setText(say("offer", coins));
        Deal now = stage.deal();
        if (now != null && !now.isOver()) {
            stage.owl().tempt(Haggle.delight(coins, now.least(), now.ask()));
        }
    }

    // ---- every tick

    private void refresh() {
        if (isOut(stage, away)) {
            onClose();
            return;
        }
        Customer me = stage.me();
        Shopping shopping = me == null ? null : me.shopping();
        boolean over = shopping != null && !shopping.isRunning();
        if (away && !over) {
            onClose();
            return;
        }
        Deal mine = stage.deal();
        boolean haggles = mine != null && !mine.isOver() && !away;
        if (!haggles && turns) {
            turn(false);
        }
        list.show(shopping);
        Words said = stage.words();
        show(speech, said.isShown() && !said.soFar().isEmpty() && !isShown(receipt) && !turns && !away);
        words.setValue(Component.literal(said.soFar()));

        if (show(errands, shopping == null && !away)) {
            best(me);
        }
        if (show(goods, shopping != null && !over && !haggles && !away)) {
            board(shopping);
        }
        show(deal, haggles && !turns);
        show(turning, haggles && turns);
        show(waitsBox, !haggles && !over && !away);
        show(givesUp, shopping != null);
        if (sure > 0 && --sure == 0) {
            givesUp.setText(say("give_up"));
        }
        waits.setValue(waits(shopping));
        show(waits, !waits.getValue().getString().isEmpty());
        if (haggles) {
            haggle(mine, shopping);
        } else {
            dealt = null;
            stage.owl().tempt(0f);
        }
        receipt(shopping, over);
    }

    /** What has been reached before on each errand. */
    private void best(@Nullable Customer me) {
        for (Errand errand : Errand.values()) {
            UIElement row = errands.getChildren().get(errand.ordinal()).getChildren().getLast();
            int had = me == null ? 0 : me.best(errand);
            if (row.getChildren().isEmpty() || bests[errand.ordinal()] != had) {
                bests[errand.ordinal()] = had;
                row.clearAllChildren();
                for (int i = 0; i < 3; i++) {
                    row.addChild(picture(i < had ? "star" : "star_empty", "best_star"));
                }
            }
        }
    }

    private void board(Shopping shopping) {
        for (Map.Entry<Good, UIElement> entry : tiles.entrySet()) {
            Where where = shop.stock().where(entry.getKey());
            toggle(entry.getValue(), "wanted", shopping.wants(entry.getKey()));
            toggle(entry.getValue(), "gone", where != Where.SHELF);
            toggle(entry.getValue(), "comes", where == Where.KEEPER || where == Where.COUNTER);
        }
        named.setValue(dealtHover == null ? Component.empty() : Words.good(dealtHover.id()));
    }

    private Component waits(@Nullable Shopping shopping) {
        Deal other = shop.deal();
        if (other != null && stage.deal() == null && self().level().getEntity(other.customer()) != null) {
            return say("serves", self().level().getEntity(other.customer()).getName());
        }
        for (Good good : Good.values()) {
            if (shop.stock().where(good) == Where.KEEPER) {
                return say("fetches", Words.good(good.id()));
            }
        }
        return shopping == null ? say("choose") : Component.empty();
    }

    private void haggle(Deal now, @Nullable Shopping shopping) {
        if (dealt != now.good()) {
            dealt = now.good();
            dealPicture.clearAllChildren();
            dealPicture.addChild(picture(now.good(), "deal_good"));
            dealName.setValue(Words.good(now.good().id()));
            asked.setValue(say("asks"));
            ask = 0;
            tagged = "";
            slider.setRange(1, Math.max(1, now.ask() - 1));
            slider.setValue((float) Math.round(now.ask() * 0.5f));
        }
        if (ask != now.ask()) {
            if (ask > now.ask()) {
                ListCard.pop(asks);
            }
            ask = now.ask();
            asks.setValue(number(ask));
            pays.setText(say("pay", ask));
        }
        float from = Math.min(now.offered() + 1, now.ask() - 1);
        if (slider.getMinValue() != Math.max(1, from) || slider.getMaxValue() != Math.max(1, now.ask() - 1)) {
            slider.setRange(Math.max(1, from), Math.max(1, now.ask() - 1));
        }
        offered();
        int purse = shopping == null ? 0 : shopping.purse();
        toggle(offers, "dear", Math.round(slider.getValue()) > purse);
        toggle(pays, "dear", ask > purse);
        String tag = now.firm() + " " + now.flawShown() + " " + now.offered();
        if (!tag.equals(tagged)) {
            tagged = tag;
            tags.clearAllChildren();
            if (now.offered() > 0) {
                tags.addChild(label("tag", say("offered", now.offered())));
            }
            if (now.firm()) {
                tags.addChild(label("tag last", say("last_price")));
            }
            if (now.flawShown()) {
                tags.addChild(label("tag", say("flaw." + now.good().flaw().name().toLowerCase(Locale.ROOT))));
            }
        }
        praises.forEach((topic, button) -> toggle(button, "said", now.hasPraised(topic)));
    }

    // ---- the receipt

    private void receipt(@Nullable Shopping shopping, boolean over) {
        // the last good is paid for, and the owl says what it thinks of that, before the paper comes
        boolean seen = over && (away || isShown(receipt) || !stage.words().isSpoken());
        if (!seen) {
            show(receipt, false);
            given = 0;
            return;
        }
        if (!isShown(receipt)) {
            show(receipt, true);
            write(shopping);
            stage.effects().tell("paper", 0.8f);
        }
        given++;
        boolean[] earned = {shopping.isStarred(), shopping.isClean(), shopping.isThrifty()};
        int count = 0;
        for (int i = 0; i < stars.length; i++) {
            count += earned[i] ? 1 : 0;
            if (given == STARS[i] && earned[i]) {
                stars[i].style(style -> style.backgroundTexture(Parts.picture("star")));
                ListCard.pop(stars[i]);
                stage.effects().tell("star" + count, 0.9f);
            }
        }
        if (given == STAMPED) {
            show(title, true);
            ListCard.pop(title);
            stage.effects().tell("stamp", 0.9f);
        }
    }

    private void write(Shopping shopping) {
        String state = shopping.state().name().toLowerCase(Locale.ROOT);
        paper.clearAllChildren();
        paper.addChildren(label("receipt_shop", say("title")),
                label("receipt_errand", Component.translatable(ShopExample.NS + ".errand." + shopping.errand().id())), box("rule"));
        for (Good good : shopping.errand().list()) {
            UIElement end = !shopping.has(good) ? label("missing", Component.literal("-"))
                    : shopping.wasStolen(good) ? picture("mask", "list_mark")
                    : Parts.coins(label("paid", number(shopping.paidFor(good))), "");
            paper.addChild(box("receipt_row", picture(good, "list_icon"), label("list_name", Words.good(good.id())), end));
        }
        paper.addChildren(box("rule"),
                box("receipt_row", label("list_name", say("left")), Parts.coins(label("paid", number(shopping.purse())), "")));
        if (shopping.strikes() > 0) {
            UIElement drops = box("row");
            for (int i = 0; i < shopping.strikes(); i++) {
                drops.addChild(picture("drop", "strike"));
            }
            paper.addChild(box("receipt_row", label("list_name", say("dips")), drops));
        }
        UIElement row = box("stars");
        String[] kinds = {"goods", "clean", "thrift"};
        for (int i = 0; i < stars.length; i++) {
            stars[i].style(style -> style.backgroundTexture(Parts.picture("star_empty")));
            row.addChild(box("star_box", stars[i], label("star_name", say("star." + kinds[i]))));
        }
        paper.addChild(row);
        title.setValue(shopping.title() == null
                ? say("ended." + state)
                : Component.translatable(ShopExample.NS + ".title." + shopping.title().id()));
        toggle(title, "lost", shopping.title() == null);
        show(title, false);
        Button on = button("done", () -> {
            act(ShopAct.Action.DONE, 0);
            if (away) {
                onClose();
            }
        });
        on.addClass("main");
        paper.addChildren(box("title_box", title), on);
    }

    private static final String LSS = """
            .counter { width: 100%; height: 100%; }
            button { base-background: sdf(#f0efdcb4, 4, 1, #ff8a6038); hover-background: sdf(#fffff0cc, 4, 1, #ffb0602a);
                pressed-background: sdf(#ffd9c090, 4, 1, #ff8a6038); height: 17; padding-horizontal: 6; }
            button text { font-size: 8; text-color: #4a2e18; height: 100%; vertical-align: center; }
            .main { base-background: sdf(#ffb4472a, 4, 1, #ff6e2414); hover-background: sdf(#ffd05c38, 4, 1, #ff6e2414);
                pressed-background: sdf(#ff8e3018, 4, 1, #ff6e2414); }
            .main text { text-color: #fff3d8; }
            .dear text { text-color: #a89a86; }
            .said text { text-color: #b09a78; }
            .board { background: sdf(#f0f1e2bf, 6, 1.5, #ff7a5230); padding-all: 7; gap-all: 5; }
            .board_title { horizontal-align: center; text-color: #7a2f1c; font-size: 9; }

            .speech { position: absolute; left: 50%; top: 17%; width: 172; margin-left: 84; background: sdf(#f8fbf3dd, 8, 1.5, #ff5a3a20);
                padding-all: 7; padding-horizontal: 10; }
            .speech_words { font-size: 9; width: 100%; }
            .speech_tail { position: absolute; left: -4; top: 17; width: 9; height: 9; transform: rotate(45deg); background: rect(#ff5a3a20); }
            .speech_tail_in { position: absolute; left: -2; top: 17.5; width: 8; height: 8; transform: rotate(45deg); background: rect(#fffaf2dc); }

            .corner { position: absolute; left: 5; top: 5; }
            .bottom { position: absolute; left: 0; right: 0; bottom: 8; align-items: center; gap-all: 5; }
            .waits_box { flex-direction: row; gap-all: 8; align-items: center; justify-content: center; }
            .waits { adaptive-width: true; height: 17; padding-horizontal: 8; background: sdf(#c02a180c, 4); text-color: #fff2d2; font-size: 9; }

            .errands { position: absolute; left: 0; right: 0; bottom: 32; flex-direction: row; justify-content: center; gap-all: 8; }
            .errand { width: 112; background: sdf(#f6f3e6c6, 4, 1, #ff9a7448); padding-all: 7; gap-all: 4; align-items: center;
                transition: transform 0.14 quad_out; }
            .errand:hover { background: sdf(#fffff4d8, 4, 1.5, #ffc0602a); transform: translateY(-4) scale(1.03); }
            .errand_title { font-size: 10; height: 12; text-color: #7a2f1c; adaptive-width: true; }
            .errand_goods { gap-all: 1; }
            .errand_good { width: 19; height: 19; }
            .errand_text { font-size: 7; width: 100%; horizontal-align: center; text-color: #6a4c30; min-height: 26; }
            .errand_facts { flex-direction: row; gap-all: 12; justify-content: center; }
            .fact { adaptive-width: true; font-size: 9; }
            .small_flame { width: 7; height: 9; }
            .best { gap-all: 2; }
            .best_star { width: 11; height: 11; }

            .goods { position: absolute; right: 6; top: 50%; margin-top: -76; width: 124; }
            .grid { flex-direction: row; flex-wrap: wrap; gap-all: 3; justify-content: center; }
            .tile { width: 34; height: 38; align-items: center; justify-content: center; background: sdf(#50c9a870, 4, 1, #40805a30);
                transition: transform 0.1 quad_out; }
            .tile:hover { background: sdf(#c0fff4d4, 4, 1, #ffb0602a); transform: scale(1.08); }
            .tile.wanted { background: sdf(#c0ffe9a0, 4, 1.5, #ffd08a20); }
            .tile.gone { opacity: 0.35; }
            .tile.comes { opacity: 0.8; background: sdf(#c0d9f0b8, 4, 1, #ff6a9a40); }
            .tile_picture { width: 25; height: 25; }
            .tile_price { adaptive-width: true; font-size: 7; height: 8; }
            .tile_coins .coin { width: 7; height: 7; }
            .named { horizontal-align: center; }

            .deal { width: 312; gap-all: 6; }
            .deal_head { flex-direction: row; gap-all: 5; align-items: center; }
            .deal_picture { width: 32; height: 32; background: sdf(#60c9a870, 4); }
            .deal_good { width: 32; height: 32; }
            .deal_words { flex: 1; gap-all: 2; }
            .deal_name { font-size: 10; height: 12; }
            .deal_price { flex-direction: row; gap-all: 4; align-items: center; height: 15; }
            .asked { adaptive-width: true; text-color: #7a5a38; }
            .large .coin { width: 13; height: 13; }
            .asks { font-size: 14; height: 15; adaptive-width: true; text-color: #7a2f1c; }
            .tags { flex-direction: row; gap-all: 3; }
            .tag { adaptive-width: true; font-size: 7; background: sdf(#60c9a870, 3); padding-horizontal: 4; text-color: #6a4c30; }
            .last { background: sdf(#e0b4472a, 3); text-color: #fff3d8; }
            .deal_offer { flex-direction: row; gap-all: 6; align-items: center; }
            .slider { flex: 1; height: 17; }
            .slider .__slider_track__ { background: sdf(#70806040, 2); }
            .slider .__slider_fill__ { background: sdf(#ffd9a03a, 2); }
            .slider .__slider_handle__ { base-background: sprite(es_examples_shop:textures/gui/coin.png); hover-background: sprite(es_examples_shop:textures/gui/coin.png);
                pressed-background: sprite(es_examples_shop:textures/gui/coin.png); height: 11; padding-horizontal: 0; }
            .praise { gap-all: 4; justify-content: flex-start; }
            .praise button { height: 14; }
            .praise button text { font-size: 7; }

            .turning { flex-direction: row; align-items: center; gap-all: 10; }
            .turn_hint { adaptive-width: true; }

            .shade { position: absolute; width: 100%; height: 100%; align-items: center; justify-content: center; background: rect(#50140c06); }
            .receipt { width: 172; background: sdf(#fffbf5e4, 2, 1, #ffc8b48c); padding-all: 11; gap-all: 2; align-items: center; }
            .receipt_shop { width: 100%; horizontal-align: center; font-size: 11; height: 13; text-color: #7a2f1c; }
            .receipt_errand { width: 100%; horizontal-align: center; text-color: #8a6a48; }
            .receipt_row { flex-direction: row; height: 14; align-items: center; gap-all: 4; width: 100%; }
            .paid { adaptive-width: true; }
            .missing { width: 10; horizontal-align: center; text-color: #b0402a; }
            .stars { flex-direction: row; width: 100%; justify-content: center; margin-top: 4; }
            .star_box { align-items: center; width: 50; }
            .star { width: 26; height: 26; }
            .star_name { width: 100%; horizontal-align: center; font-size: 7; height: 9; text-color: #8a6a48; }
            .title_box { height: 20; justify-content: center; align-items: center; }
            .receipt_title { font-size: 12; height: 14; adaptive-width: true; text-color: #b4472a; }
            .receipt_title.lost { text-color: #6a6258; }
            """;
}
