package com.lowdragmc.esexamples.ai_playground.fishing.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.client.camera.ViewScreen;
import com.lowdragmc.entitystudio.runtime.camera.ViewOffset;
import com.lowdragmc.entitystudio.runtime.input.ActionSource;
import com.lowdragmc.esexamples.ai_playground.fishing.Chart;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.Keys;
import com.lowdragmc.esexamples.ai_playground.fishing.KitComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.Report;
import com.lowdragmc.esexamples.ai_playground.fishing.client.Effects.Cue;
import com.lowdragmc.esexamples.ai_playground.fishing.client.Lessons.Lesson;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * This client's player at the rod. The rod is drawn with the very view of the frame, and what is thrown flies from it at
 * once, by the same rules as on the server; from the water on, the cork is drawn to where the server has it.
 */
final class Angling implements KitComponent.View, ViewOverlays.Overlay {

    /** What the using key would do now. */
    enum Offer {
        NONE,
        BOARD,
        ASHORE,
        COUNTER,
        ALBUM,
        TWITCH,
        GIVE,
        PLUCK
    }

    /** Seconds a throw takes from the hand let go. */
    static final float THROWS = 0.42f;
    /** Seconds until a throw is as hard as it gets. */
    private static final float SWING = 1.0f;
    /** Seconds one holds a key to leave the boat out at sea, or the bottle. */
    private static final float HOLDS = 0.9f;
    private static final float REACH = 3.2f;
    /** Ticks after the message was taken until one reads how it went. */
    private static final int RESULT = 150;
    private static final int LURES = LureKind.values().length;

    @Nullable
    private static Angling mine;

    private final KitComponent kit;
    private final Map<String, Boolean> before = new HashMap<>();
    private final Tackle tackle = new Tackle();
    private boolean on;
    private boolean swings;
    private float power;
    /** The rod coming over, seconds since it was let go. */
    private float throwing = 9f;
    private boolean pulls;
    private boolean gives;
    private float leaves;
    private float sneaks;
    private int thrown = 1000;
    /** Ticks since the server has another lure on this line, or hangs it at another depth. */
    private int differs;
    private float depth = tackle.depth;
    private float wheel;
    private float toldDepth = tackle.depth;

    Angling(KitComponent kit) {
        this.kit = kit;
        if (kit.hostEntity() == Minecraft.getInstance().player) {
            mine = this;
            on = true;
            ViewOverlays.add(this);
        }
    }

    /** This client's player's, null while they are not in a bottle. */
    @Nullable
    static Angling mine() {
        return mine;
    }

    Tackle tackle() {
        return tackle;
    }

    boolean reels() {
        return pulls;
    }

    boolean gives() {
        return gives;
    }

    /** How hard the throw would be, or below 0 while there is none. */
    float power() {
        return swings ? power : -1f;
    }

    float depth() {
        return depth;
    }

    float leaving() {
        return Math.max(leaves, sneaks) / HOLDS;
    }

    /** The wheel was turned, by so many notches, up for more than 0. */
    boolean turns(double notches) {
        if (!on || Minecraft.getInstance().screen != null) {
            return false;
        }
        wheel -= (float) notches * 0.5f;
        Lessons.seen(Lesson.DEPTH);
        Effects.tell(Cue.CLICK, 0.15f, 1.3f);
        return true;
    }

    // ---- every tick

    @Override
    public void tick() {
        SeaView view = SeaView.mine();
        if (!on || view == null) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        view.notices.tick();
        if (view.notices.sinceWon() == RESULT) {
            ResultScreen.open(view);
            view.effects.sound(Cue.WON, view.tip(view.me().who()));
        }
        Chart.Sailor me = view.me();
        Report.Line latest = view.latest(me.who());
        lures(player, view, me);
        thrown++;
        Lessons.seen(Lessons.now(view, me, tackle, offer(view, me)));
        if (latest != null) {
            agrees(latest, view);
        }
        Vector3f tip = Fisher.tip(view.eye(me, 1f), view.place().rulesYaw(player.getYRot()), (float) -Math.toRadians(player.getXRot()), new Vector3f());
        boolean draws = pulls && tackle.state == Tackle.State.SWIMS;
        int reel = view.chart().step(Ware.REEL);
        tackle.depth = depth;
        boolean fell = tackle.step(tip, draws ? Voyage.draws(reel) : 0f, view.chart().gear().line(), view.clock.now(), view.weather());
        if (fell) {
            view.effects.play(Cue.PLOP, tackle.cork);
        }
        if (Math.abs(depth - toldDepth) > 0.2f) {
            toldDepth = depth;
            view.ask(Action.DEPTH, 0, depth);
        }
    }

    private void lures(LocalPlayer player, SeaView view, Chart.Sailor me) {
        var inventory = player.getInventory();
        if (inventory.selected >= LURES) {
            inventory.selected = tackle.lure.ordinal();
        }
        LureKind chosen = LureKind.at(inventory.selected);
        if (chosen != tackle.lure) {
            if (tackle.state == Tackle.State.HOME) {
                tackle.lure = chosen;
                view.effects.sound(Cue.LURE, view.tip(me.who()));
                view.ask(Action.LURE, chosen.ordinal(), 0f);
            } else {
                inventory.selected = tackle.lure.ordinal();
            }
        }
    }

    /** What the server says of the same line goes before what is thought here, but for a throw it has not heard of yet. */
    private void agrees(Report.Line latest, SeaView view) {
        Tackle.State theirs = latest.state();
        if (tackle.state == Tackle.State.FAST && theirs != Tackle.State.FAST || theirs == Tackle.State.FAST && tackle.state != Tackle.State.FAST
                || theirs == Tackle.State.GONE && tackle.state != Tackle.State.GONE) {
            if (thrown > 10 || theirs != Tackle.State.HOME) {
                tackle.become(theirs);
            }
            return;
        }
        if (thrown < 24) {
            return;
        }
        if (theirs == Tackle.State.HOME && tackle.state == Tackle.State.HOME) {
            // asked again for what they did not hear, or forgot as a new voyage began
            boolean same = latest.lure() == tackle.lure && Math.abs(latest.depth() - depth) < 0.3f;
            differs = same ? 0 : differs + 1;
            if (differs > 20) {
                differs = 0;
                view.ask(Action.LURE, tackle.lure.ordinal(), 0f);
                view.ask(Action.DEPTH, 0, depth);
            }
        }
        if (theirs != tackle.state) {
            tackle.become(theirs);
            if (theirs == Tackle.State.SWIMS) {
                tackle.cork.set(latest.cork());
                tackle.hangs = latest.hangs();
            }
        } else if (theirs == Tackle.State.SWIMS) {
            tackle.cork.lerp(latest.cork(), 0.12f);
        }
    }

    // ---- every frame

    private static boolean held(String action) {
        return Minecraft.getInstance().screen == null && ActionSource.Holder.get().state(action).value().x() != 0f;
    }

    private boolean pressed(String action) {
        boolean now = held(action);
        return !Boolean.TRUE.equals(before.put(action, now)) && now;
    }

    @Override
    public void frame(float seconds) {
        SeaView view = SeaView.mine();
        if (!on || view == null) {
            return;
        }
        Chart.Sailor me = view.me();
        ViewScreen.fade(this, view.notices.wetness(SeaView.partial()), 0xFF0A2A3A);
        throwing += seconds;
        boolean pull = pressed(Keys.PULL);
        boolean hand = pressed(Keys.HAND);
        boolean pulling = held(Keys.PULL);
        switch (tackle.state) {
            case HOME -> {
                if (pull) {
                    swings = true;
                    power = 0f;
                }
                if (swings && pulling) {
                    power = Math.min(1f, power + seconds / SWING);
                } else if (swings) {
                    swings = false;
                    cast(view, me);
                }
            }
            case SWIMS -> {
                if (pull) {
                    view.ask(Action.STRIKE, (int) Math.floor(view.show(SeaView.partial())), 0f);
                    throwing = 0.05f;
                }
            }
            default -> swings = false;
        }
        pulls = pulling && (tackle.state != Tackle.State.HOME || swings);
        gives = tackle.state == Tackle.State.FAST && held(Keys.HAND);
        if (hand) {
            does(offer(view, me), view, me);
        }
        if (pressed(Keys.ALBUM)) {
            album(view);
        }
        float lets = (held(Keys.DEEPER) ? 3f : 0f) - (held(Keys.HIGHER) ? 3f : 0f);
        depth = Math.clamp(depth + wheel + lets * seconds, Tackle.SHALLOW, Voyage.deepest(view.chart().step(Ware.REEL)));
        wheel = 0f;
        leave(view, me, seconds);
    }

    private static void album(SeaView view) {
        AlbumScreen.open(view);
        Effects.tell(Cue.PAGE, 0.5f, 1f);
    }

    private void leave(SeaView view, Chart.Sailor me, float seconds) {
        leaves = held(Keys.LEAVE) ? leaves + seconds : 0f;
        if (leaves > HOLDS) {
            leaves = -9f;
            view.ask(Action.LEAVE, 0, 0f);
        }
        boolean sneaks = me.boat() >= 0 && Minecraft.getInstance().screen == null && Minecraft.getInstance().options.keyShift.isDown();
        this.sneaks = sneaks ? this.sneaks + seconds : 0f;
        if (this.sneaks > HOLDS || sneaks && offer(view, me) == Offer.ASHORE) {
            this.sneaks = -9f;
            view.ask(Action.ASHORE, 0, 0f);
        }
    }

    private void cast(SeaView view, Chart.Sailor me) {
        LocalPlayer player = Minecraft.getInstance().player;
        float yaw = view.place().rulesYaw(player.getYRot());
        float pitch = (float) -Math.toRadians(player.getXRot());
        Vector3f eye = view.eye(me, SeaView.partial());
        Vector3f tip = Fisher.tip(eye, yaw, pitch, new Vector3f());
        tackle.cast(tip, (float) (Math.sin(yaw) * Math.cos(pitch)), (float) Math.sin(pitch), (float) (Math.cos(yaw) * Math.cos(pitch)), power);
        thrown = 0;
        throwing = 0f;
        view.effects.play(Cue.CAST, tip);
        view.ask(Action.CAST, 0, power);
        Lessons.did(Lesson.CAST);
    }

    /** What the using key means where one stands and looks. */
    Offer offer(SeaView view, Chart.Sailor me) {
        LocalPlayer player = Minecraft.getInstance().player;
        Report.Old old = view.old.now();
        if (old != null && old.phase() == OldOne.Phase.TIRED && me.boat() >= 0 && old.since() > 40 && me.boat() == boatOf(view, old.who())) {
            return Offer.PLUCK;
        }
        if (tackle.state == Tackle.State.FAST) {
            return Offer.GIVE;
        }
        if (tackle.state == Tackle.State.SWIMS) {
            return Offer.TWITCH;
        }
        if (swings) {
            return Offer.NONE;
        }
        Vector3f at = view.place().rules(player.getEyePosition());
        if (me.boat() >= 0) {
            float x = Math.clamp(at.x, -Bottle.JETTY_HALF, Bottle.JETTY_HALF);
            float z = Math.clamp(at.z, 2f, Bottle.JETTY_TO);
            return Math.hypot(at.x - x, at.z - z) < REACH - 0.3f ? Offer.ASHORE : Offer.NONE;
        }
        if (looksAt(view, player, at, Bottle.COUNTER)) {
            return Offer.COUNTER;
        }
        if (looksAt(view, player, at, Bottle.ALBUM)) {
            return Offer.ALBUM;
        }
        return boat(view, at) >= 0 ? Offer.BOARD : Offer.NONE;
    }

    /** The boat that sailor is in, or −1. */
    private static int boatOf(SeaView view, int who) {
        for (Chart.Sailor sailor : view.chart().crew()) {
            if (sailor.who() == who) {
                return sailor.boat();
            }
        }
        return -1;
    }

    private static boolean looksAt(SeaView view, Player player, Vector3f eye, Vector3f what) {
        Vector3f way = new Vector3f(what.x - eye.x, 0f, what.z - eye.z);
        if (way.length() > Bottle.COUNTER_REACH) {
            return false;
        }
        float off = view.place().rulesYaw(player.getYRot()) - (float) Math.atan2(way.x, way.z);
        return Math.cos(off) > 0.55;
    }

    /** The nearest boat with a free seat one may step into from here, or −1. */
    private static int boat(SeaView view, Vector3f at) {
        int best = -1;
        double nearest = REACH;
        for (int i = 0; i < 2; i++) {
            BoatLook boat = view.boats[i];
            boolean free = view.chart().planks().get(i) > 0 && (view.chart().on(i, 0) == null || view.chart().on(i, 1) == null);
            double far = Math.hypot(boat.now.x - at.x, boat.now.z - at.z);
            if (boat.isKnown() && free && far < nearest) {
                nearest = far;
                best = i;
            }
        }
        return best;
    }

    private void does(Offer offer, SeaView view, Chart.Sailor me) {
        switch (offer) {
            case BOARD -> view.ask(Action.BOARD, boat(view, view.place().rules(Minecraft.getInstance().player.getEyePosition())), 0f);
            case ASHORE -> view.ask(Action.ASHORE, 0, 0f);
            case COUNTER -> {
                CounterScreen.open(view);
                Effects.tell(Cue.PAGE, 0.35f, 0.9f);
            }
            case ALBUM -> album(view);
            case TWITCH -> {
                tackle.twitch();
                throwing = 0.12f;
                view.ask(Action.TWITCH, 0, 0f);
            }
            case PLUCK -> view.ask(Action.PLUCK, 0, 0f);
            default -> {
            }
        }
    }

    // ---- the view

    @Override
    public boolean add(float partialTicks, ViewOffset dest) {
        if (!on) {
            return false;
        }
        SeaView view = SeaView.mine();
        LocalPlayer player = Minecraft.getInstance().player;
        if (view == null || player == null || view.isOutside()) {
            return true;
        }
        float passed = Math.min(0.1f, Minecraft.getInstance().getTimer().getGameTimeDeltaTicks() / 20f);
        Chart.Sailor me = view.me();
        float yaw = view.place().rulesYaw(player.getViewYRot(partialTicks));
        float pitch = (float) -Math.toRadians(player.getViewXRot(partialTicks));
        if (me.boat() >= 0 && view.boats[me.boat()].isKnown()) {
            // the picture leans with the boat, less than the boat does: one's head keeps level
            BoatLook boat = view.boats[me.boat()];
            float off = yaw - boat.yaw(partialTicks);
            float roll = boat.roll(partialTicks) * (float) Math.cos(off) + boat.pitch(partialTicks) * (float) Math.sin(off);
            float nod = boat.pitch(partialTicks) * (float) Math.cos(off) - boat.roll(partialTicks) * (float) Math.sin(off);
            dest.rotation.rotateZ(roll * 0.55f).rotateX(nod * 0.35f);
        }
        view.draw(me.who(), view.place().rules(player.getEyePosition(partialTicks)), yaw, pitch, back(), tackle, null, view.show(partialTicks), passed);
        return true;
    }

    /** How far the rod is swung back. */
    private float back() {
        if (swings) {
            float swung = power;
            return 0.25f + 0.75f * swung * (2f - swung);
        }
        return throwing(throwing) * (thrown < 20 ? 1f : 0.5f);
    }

    /** The same, so many seconds after it was let go: over and down, and back to where it is held. */
    static float throwing(float seconds) {
        float t = seconds / THROWS;
        return t >= 1f ? 0f : t < 0.3f ? 1f - t / 0.3f * 1.45f : -0.45f * (1f - (t - 0.3f) / 0.7f);
    }

    @Override
    public void close() {
        on = false;
        if (mine == this) {
            mine = null;
        }
        ViewOverlays.remove(this);
        ViewScreen.release(this);
    }
}
