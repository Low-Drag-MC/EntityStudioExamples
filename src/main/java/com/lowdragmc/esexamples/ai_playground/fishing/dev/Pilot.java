package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.client.SeaView;
import com.lowdragmc.esexamples.ai_playground.fishing.client.Sight;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Phase;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Plays the game for this client's player with the keys and the mouse, by what is shown on this client only. It sees late,
 * as people do, and nothing it does goes past the keyboard.
 */
public final class Pilot {

    /** Ticks from seeing to doing. */
    private static final int LATE = 5;
    private static final float DARES = 0.90f;

    @Nullable
    private static Pilot running;

    static {
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Pre.class, event -> {
            if (running != null && Sight.fishes()) {
                running.tick();
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Pre.class, event -> {
            if (running != null && Sight.fishes()) {
                running.frame(Minecraft.getInstance().getTimer().getRealtimeDeltaTicks() / 20f);
            }
        });
    }

    private final Random random = new Random(7);
    private final Minecraft minecraft = Minecraft.getInstance();
    /** Told of what happens, for who looks on. */
    private final Consumer<String> log;
    /** Whose mouse it moves over papers. */
    private final TestContext test;
    private SeaView view;
    private Chart.Sailor me;
    private int ticks;

    /** Where it looks: a place, and so far beside it. */
    private final Vector3f looks = new Vector3f(0f, 1f, 30f);
    private float beside;

    @Nullable
    private Kind after;
    /** Kinds that did not come, until that tick. */
    private final int[] shuns = new int[Kind.values().length];
    private final Vector3f spot = new Vector3f();
    private final Vector3f aim = new Vector3f();
    private float power = -1f;
    private int waits;
    private int bitten;
    private int used;
    private boolean eases;
    private float fishYaw;
    private float drifts;
    private int leans;
    private boolean been;
    private int screens;
    private String doing = "";
    private int landed;
    private int lost;
    /** So many kinds are enough; then it only sits. */
    private final int enough;

    private Pilot(TestContext test, int enough, Consumer<String> log) {
        this.test = test;
        this.enough = enough;
        this.log = log;
    }

    /** @param enough so many kinds in the album; then it only sits there */
    public static void start(TestContext test, int enough, Consumer<String> log) {
        stop();
        running = new Pilot(test, enough, log);
    }

    public static void stop() {
        if (running != null) {
            running = null;
            FishingStagehand.letGo();
        }
    }

    /** What it is about, in a word. */
    static String doing() {
        return running == null ? "" : running.doing;
    }

    private void does(String what) {
        if (!what.equals(doing)) {
            doing = what;
            log.accept(ticks / 20 + " s: " + what);
        }
    }

    // ---- the mouse

    private void look(Vector3f at, float beside) {
        looks.set(at);
        this.beside = beside;
    }

    private void frame(float seconds) {
        LocalPlayer player = minecraft.player;
        if (minecraft.screen != null || SeaView.mine() == null) {
            return;
        }
        Vec3 way = SeaView.mine().place().level(looks).subtract(player.getEyePosition());
        // beside: to the rules' left, which is less yaw in the game
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z) - beside);
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        float part = 1f - (float) Math.exp(-7f * seconds);
        float most = 420f * seconds;
        player.setYRot(player.getYRot() + Math.clamp(Mth.wrapDegrees(yaw - player.getYRot()) * part, -most, most));
        player.setXRot(player.getXRot() + Math.clamp((Math.clamp(pitch, -60f, 75f) - player.getXRot()) * part, -most, most));
    }

    // ---- the keys

    private static void pull(boolean down) {
        FishingStagehand.hold(FishingStagehand.ATTACK, down);
    }

    private static void hand(boolean down) {
        FishingStagehand.hold(FishingStagehand.USE, down);
    }

    /** Presses the using key once, not oftener than every so many ticks. */
    private void use() {
        if (ticks - used > 14) {
            used = ticks;
        }
        hand(ticks - used < 3);
    }

    private void walks(int ahead, int turn) {
        FishingStagehand.walks(ahead > 0, ahead < 0, turn > 0, turn < 0);
    }

    // ---- every tick

    private void tick() {
        ticks++;
        view = SeaView.mine();
        me = view.me();
        Chart chart = view.chart();
        if (chart.landed() != landed || chart.lost() != lost) {
            landed = chart.landed();
            lost = chart.lost();
            log.accept(ticks / 20 + " s: landed " + landed + ", lost " + lost + ", " + chart.found() + " kinds");
        }
        if (minecraft.screen != null) {
            screen(minecraft.screen);
            return;
        }
        screens = 0;
        button = null;
        if (ticks - used >= 3) {
            hand(false);
        }
        if (me.boat() < 0) {
            power = -1f;
            ashore();
        } else {
            boat();
        }
    }

    // ---- on the pier

    private void ashore() {
        pull(false);
        Vector3f at = view.place().rules(minecraft.player.position());
        if (!been && (me.bag() > 0 || view.chart().pearls() >= cheapest())) {
            does("to the counter");
            Vector3f before = new Vector3f(1.35f, Bottle.DECK, 3.4f);
            if (go(at, before)) {
                look(new Vector3f(Bottle.COUNTER).add(0f, 0.9f, 0f), 0f);
                if (Sight.offer().equals("COUNTER")) {
                    use();
                }
            }
            return;
        }
        does("to the boat");
        int boat = free();
        Vector3f lies = view.boat(boat, 1f);
        if (Sight.offer().equals("BOARD") && Math.hypot(at.x - lies.x, at.z - lies.z) < 2.9) {
            walks(0, 0);
            look(lies, 0f);
            use();
            been = false;
            after = null;
        } else {
            go(at, new Vector3f(Math.signum(lies.x) * 0.5f, Bottle.DECK, 10.4f));
        }
    }

    private int free() {
        return view.chart().planks().getFirst() > 0 && (view.chart().on(0, 0) == null || view.chart().on(0, 1) == null) ? 0 : 1;
    }

    private int cheapest() {
        int least = 999;
        for (Ware ware : Ware.values()) {
            int price = Voyage.price(view.chart().step(ware));
            least = price > 0 ? Math.min(least, price) : least;
        }
        return least;
    }

    /** On foot, by the middle of the jetty; whether it is there. */
    private boolean go(Vector3f at, Vector3f to) {
        Vector3f next = new Vector3f(to);
        if (at.z > 6.4f && to.z < 6f || at.z < 6f && to.z > 6.4f) {
            // the counter and the album stand at both sides of the way
            next.set(0f, Bottle.DECK, at.z > 6.4f ? 5.8f : Math.abs(at.x) > 0.6f ? 5.2f : 8f);
        }
        float far = (float) Math.hypot(next.x - at.x, next.z - at.z);
        if (far < 0.35f && next.equals(to)) {
            walks(0, 0);
            return true;
        }
        look(new Vector3f(next.x, at.y + 1.3f, next.z), 0f);
        Vec3 way = view.place().level(next).subtract(minecraft.player.position());
        float off = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - minecraft.player.getYRot());
        walks(Math.abs(off) < 25f ? 1 : 0, 0);
        return false;
    }

    // ---- papers

    /** The button the mouse is on its way to, or null, and the ticks since. */
    @Nullable
    private String button;
    private int pressing;

    private void screen(Screen screen) {
        FishingStagehand.letGo();
        screens++;
        if (!(screen instanceof ModularUIScreen paper)) {
            return;
        }
        if (button != null) {
            press(paper);
        } else if (screens % 16 == 0) {
            button = choose(paper);
            pressing = 0;
        }
    }

    /** There first, and pressed when the mouse has been seen on it. */
    private void press(ModularUIScreen paper) {
        var element = paper.modularUI.getElementById(button);
        if (element == null) {
            button = null;
            return;
        }
        float x = element.getPositionX() + element.getSizeWidth() / 2;
        float y = element.getPositionY() + element.getSizeHeight() / 2;
        switch (++pressing) {
            case 1 -> test.input().moveTo(x, y);
            case 4 -> test.input().mouseDown(x, y, 0);
            case 6 -> {
                test.input().mouseUp(x, y, 0);
                button = null;
            }
            default -> {
            }
        }
    }

    /** What to press next, or null. */
    @Nullable
    private String choose(ModularUIScreen paper) {
        if (paper.modularUI.getElementById("buy_reel") != null) {
            if (screens < 30) {
                return null;
            }
            for (Ware ware : new Ware[] {Ware.REEL, Ware.LINE, Ware.LAMP}) {
                int step = view.chart().step(ware);
                int price = Voyage.price(step);
                if (price > 0 && price <= view.chart().pearls() && step == view.chart().wares().stream().min(Integer::compare).orElse(0)) {
                    does("buys " + ware);
                    return "buy_" + ware.name().toLowerCase(Locale.ROOT);
                }
            }
            been = true;
            return "close";
        }
        return paper.modularUI.getElementById("again") == null && screens > 60 ? "close" : null;
    }

    // ---- in the boat

    private boolean rows() {
        return me.seat() == 0;
    }

    private float speed;
    private final Vector3f was = new Vector3f();

    private void boat() {
        Vector3f at = view.boat(me.boat(), 1f);
        speed += (at.distance(was.x, at.y, was.z) * 20f - speed) * 0.3f;
        was.set(at);
        Tackle.State line = Sight.line();
        OldOne.Phase old = Sight.old();
        Report.Line said = Sight.said();
        if (old == OldOne.Phase.TIRED && Sight.oldSince() > 30) {
            does("takes the message");
            pull(false);
            walks(0, 0);
            look(Sight.oldAt(), 0f);
            if (Sight.offer().equals("PLUCK")) {
                use();
            }
            return;
        }
        if (line == Tackle.State.FAST) {
            boolean big = said != null && said.fish() == Report.OLD;
            does(big ? "the Old One " + old : "fights");
            fights(said, big, old);
            if (big && rows()) {
                away(at, old);
            } else if (rows()) {
                walks(0, 0);
            }
            return;
        }
        fish(at, line);
    }

    /** The strain is watched, and which way the fish goes across one's view: against that the rod is leant. */
    private void fights(@Nullable Report.Line said, boolean big, @Nullable OldOne.Phase old) {
        waits = 0;
        bitten = 0;
        Vector3f fish = Sight.fish();
        if (said == null || fish == null) {
            return;
        }
        Vector3f eye = view.place().rules(minecraft.player.getEyePosition());
        float yaw = (float) Math.atan2(fish.x - eye.x, fish.z - eye.z);
        drifts += ((float) Math.IEEEremainder(yaw - fishYaw, 2 * Math.PI) * 20f - drifts) * 0.25f;
        fishYaw = yaw;
        if (--leans <= 0 && Math.abs(drifts) > 0.05f) {
            leans = LATE;
            beside = -Math.signum(drifts) * 0.5f;
        }
        looks.set(fish.x, Math.max(fish.y, eye.y - 2.5f), fish.z);
        if (ticks % 3 == 0) {
            if (said.strain() > DARES) {
                eases = true;
            } else if (said.strain() < DARES - 0.22f) {
                eases = false;
            }
        }
        boolean leaps = !big && fish.y > 0.1f;
        boolean gives = leaps || said.strain() > 1.08f || big && old == OldOne.Phase.DIVES && Sight.oldSince() > 10;
        hand(gives);
        pull(!gives && !eases);
        used = gives ? ticks : used;
    }

    private void choose() {
        Kind best = Kind.BREAM;
        float most = -99f;
        float deepest = Voyage.deepest(view.chart().step(Ware.REEL));
        for (Kind kind : Kind.values()) {
            float is = -kind.ordinal() * 0.22f + random.nextFloat() * 0.6f + (view.chart().album().get(kind.ordinal()) == null ? 3f : 0f);
            float needs = kind.isOnSand() ? 5f : kind.isInWreck() ? 8f : kind.high() + 0.4f;
            if (needs > deepest || kind == Kind.JELLY && view.chart().weather().at(view.shown(1f)) < 0.32f || kind == Kind.SUNFISH) {
                is -= 6f;
            }
            is -= shuns[kind.ordinal()] > ticks ? 4f : 0f;
            if (is > most) {
                most = is;
                best = kind;
            }
        }
        after = best;
        LureKind lure = LureKind.BEAD;
        for (LureKind other : LureKind.values()) {
            lure = after.likes(other) > after.likes(lure) ? other : lure;
        }
        minecraft.player.getInventory().selected = lure.ordinal();
        if (after.isInWreck()) {
            spot.set(1f, 0f, 28f);
            aim.set(3.4f, 0f, 35f);
        } else {
            float z = after.isOnSand() && deepest < 8f ? 15.5f : 21f + 10f * random.nextFloat();
            spot.set(random.nextFloat() * 6f - 3f, 0f, z);
            aim.set(random.nextFloat() * 9f - 4.5f, 0f, z + (random.nextBoolean() || z < 18f ? 7f : -5f));
        }
        does("after " + after);
        waits = 0;
    }

    private void fish(Vector3f at, Tackle.State line) {
        boolean storm = view.chart().phase() == Phase.STORM;
        if (line == Tackle.State.HOME) {
            if (view.chart().phase() == Phase.DAWN || view.chart().found() >= enough && !storm) {
                pull(false);
                walks(0, 0);
                does("rests");
                return;
            }
            if (Sight.admires() && power < 0f) {
                pull(false);
                walks(0, 0);
                return;
            }
            if (storm) {
                spot.set(0f, 0f, 30f);
                aim.set(0f, 0f, 38f);
                after = null;
                does("out into the storm");
            } else if (rows() && me.bag() + view.chart().pearls() >= cheapest() && me.bag() > 0) {
                does("home");
                // near enough is where the pier is offered, wherever the boat lies then
                spot.set(at.x > 0f ? 1.5f : -1.5f, 0f, 12.5f);
                pull(false);
                if (!Sight.offer().equals("ASHORE")) {
                    row(at);
                } else {
                    walks(0, 0);
                    if (speed < 0.7f) {
                        use();
                    }
                }
                return;
            } else if (after == null || view.chart().album().get(after.ordinal()) != null) {
                choose();
            }
        }
        switch (line) {
            case HOME -> {
                boolean there = rows() ? power >= 0f || row(at) : speed < 0.6f;
                if (!there) {
                    Vector3f to = new Vector3f(spot.x, 1f, spot.z);
                    look(to.distance(at) > 4f ? to : new Vector3f(aim.x, 0.6f, aim.z), 0f);
                    waits = 0;
                    // it may still be held from drawing the lure in
                    pull(false);
                    return;
                }
                walks(0, 0);
                look(new Vector3f(aim.x, 1.1f, aim.z), 0f);
                depth();
                if (++waits > 16) {
                    float far = at.distance(aim);
                    power = Math.clamp((far - 3f) / 13f, 0.05f, 1f);
                    pull(Sight.power() < power);
                    if (Sight.power() >= power) {
                        waits = 0;
                        power = -1f;
                    }
                }
            }
            case SWIMS -> {
                power = -1f;
                walks(0, 0);
                depth();
                Vector3f cork = Sight.cork();
                look(cork, 0f);
                bitten = Sight.bitten() >= 0 ? bitten + 1 : 0;
                boolean strikes = bitten > LATE && bitten < LATE + 4;
                waits++;
                if (after != null && after.likes(LureKind.SPOON) > 0.8f && waits % 30 == 0 && bitten == 0) {
                    use();
                }
                boolean in = waits > 700 || cork.distance(Sight.tip()) > 18f;
                if (in && after != null) {
                    shuns[after.ordinal()] = ticks + 2400;
                    after = null;
                }
                pull(strikes || after == null && !storm && bitten == 0);
            }
            default -> pull(false);
        }
    }

    /** Lets the lure down or up by its keys, to where the one lives that it is after. */
    private void depth() {
        float deepest = Voyage.deepest(view.chart().step(Ware.REEL));
        float wants = after == null ? 4f : after.isOnSand() || after.isInWreck() ? 99f : after.high() + (after.deep() - after.high()) * 0.45f;
        float off = Math.min(deepest, wants) - Sight.depth();
        FishingStagehand.hold("key.keyboard.g", off > 0.2f);
        FishingStagehand.hold("key.keyboard.r", off < -0.2f);
    }

    /** Rows to {@link #spot}; whether it is there. */
    private boolean row(Vector3f at) {
        float dx = spot.x - at.x;
        float dz = spot.z - at.z;
        float far = (float) Math.sqrt(dx * dx + dz * dz);
        if (far < 2.2f) {
            walks(0, 0);
            return speed < 0.7f;
        }
        float off = (float) Math.IEEEremainder(Math.atan2(dx, dz) - view.boatYaw(me.boat(), 1f), 2 * Math.PI);
        boolean back = Math.abs(off) > 2.2f && far < 7f;
        if (back) {
            off = (float) Math.IEEEremainder(off + Math.PI, 2 * Math.PI);
        }
        walks(Math.abs(off) < 0.9f && speed < far ? back ? -1 : 1 : 0, Math.abs(off) > 0.2f ? (int) Math.signum(off) : 0);
        return false;
    }

    /** Off the line it comes along, and off the glass. */
    private void away(Vector3f at, @Nullable OldOne.Phase old) {
        if (old == OldOne.Phase.AIMS && Sight.oldSince() > LATE * 2 || old == OldOne.Phase.RAMS) {
            Vector3f it = Sight.oldAt();
            float across = (float) Math.IEEEremainder(Math.atan2(it.x - at.x, it.z - at.z) - view.boatYaw(me.boat(), 1f), 2 * Math.PI);
            walks(1, Math.abs(Math.sin(across)) < 0.7f ? across > 0 ? -1 : 1 : 0);
        } else if (at.x * at.x > 60f || at.z > 48f || at.z < 18f) {
            spot.set(0f, 0f, 32f);
            row(at);
        } else {
            walks(0, 0);
        }
    }
}
