package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySystemSettings;
import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.util.Subscription;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.target.PlayerViewPoints;
import com.lowdragmc.entitystudio.runtime.audio.AudioComponent;
import com.lowdragmc.entitystudio.runtime.camera.SpringArmComponent;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.combat.DamageEvents;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.FrameTime;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The bow itself, on the root of its prefab: what its abilities keep between one arrow and the next, and what is seen on
 * it. What is seen follows the montage the wielder's body plays — an arrow being nocked, drawn, held — which every
 * client has, so nothing is sent for it; FX Players sit on the bow where each effect belongs, and are turned on and off.
 *
 * <p>For the wielder's own client it also says what the view is on ({@link #aimedAt}), how far the string is
 * ({@link #drawnFor}), and brings the camera closer while they focus.
 */
public class StarBowComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":star_bow";

    // ---- the prefab's objects, by name

    /** The bow's mesh, whose arrow is shown while one is nocked. */
    public static final String BOW = "bow";

    public static final String NOCKED_MESH = "Stellar_Geo";
    /** Where a nocked arrow's head is, its front the way the arrow goes; the nocking and drawing effects are on it. */
    public static final String TIP = "arrow_tip";

    /** The bow's grip, its front the way the arrow goes: where an arrow let go flashes. */
    public static final String GRIP = "grip";
    /** Where the string is held. */
    public static final String STRING = "string";
    /** The bow's two ends, each with an effect running along the string to the arrow. */
    public static final String[] LIMBS = {"limb_upper", "limb_lower"};

    public static final String[] CURRENTS = {"current_upper", "current_lower"};
    public static final String[] NOCKS = {"nock1", "nock2", "nock3"};
    public static final String DRAW = "draw";
    public static final String HOLD = "hold";
    public static final String CAMERA_BOOM = "camera_boom";

    /** Heard while the bow is held drawn in full. */
    public static final String DRAW_SOUND = "draw_sound";
    public static final String HOLD_SOUND = "hold_sound";
    /** Follows the body it is worn on, through a perfect dodge. */
    public static final String PHASE_WAKE = "phase_wake";

    /** The hunt's: at both of the bow's ends, and on the arrow as it is nocked and as it is drawn. */
    public static final String[] HUNT_TIPS = {"hunt_tip_upper", "hunt_tip_lower"};

    public static final String HUNT_DRAW = "hunt_draw";
    public static final String HUNT_HOLD = "hunt_hold";

    /** The rain's: at both of the bow's ends, and on the arrow. */
    public static final String[] RAIN_TIPS = {"rain_tip_upper", "rain_tip_lower"};

    public static final String RAIN_CAST = "rain_cast";

    // ---- the view

    public static final float ARM = 5f;
    public static final float FOCUS_ARM = 3.4f;
    public static final Vector3f SHOULDER = new Vector3f(0.9f, 0.15f, 0f);
    public static final Vector3f FOCUS_SHOULDER = new Vector3f(0.75f, 0.1f, 0f);
    /** Seconds the view takes to come close, and to go back. */
    private static final float FOCUS_SECONDS = 0.2f;

    /** Seconds the circle stays on once the rain is called: the cue's own shows a moment after. */
    private static final double CIRCLE_STAYS = 0.2;

    /** The trunk turns to nothing nearer than this, blocks ahead: the view goes past the shoulder, far off to the side. */
    private static final double LEAST_AHEAD = 2.5;

    /** How quickly the trunk is let follow the crosshair from near to far: a share a second. */
    private static final float DISTANCE_RATE = 14f;

    /** Something seen or heard of the bow while the wielder's body plays {@code montage}, between two of its seconds. */
    private record Shown(String object, String montage, float from, float until) {}

    private static final float ON = Float.MAX_VALUE;
    /** Seconds into the hunt's montage: its light is lit on the arrow, and drawn into it. */
    private static final float HUNT_GATHERS = 0.3f;

    private static final float HUNT_SHRINKS = 0.68f;

    /**
     * What is seen and heard when. The arrow on the string is an object like the rest; the draw's sound is one rather
     * than the montage's for the string to fall silent as it is let go.
     */
    private static final List<Shown> SHOWN = List.of(
            new Shown(NOCKS[0], BowMoves.QUICK_MONTAGES[0], 0f, BowMoves.QUICK_LOOSES),
            new Shown(NOCKS[1], BowMoves.QUICK_MONTAGES[1], 0f, BowMoves.QUICK_LOOSES),
            new Shown(NOCKS[2], BowMoves.QUICK_MONTAGES[2], 0f, BowMoves.QUICK_LOOSES),
            new Shown(NOCKED_MESH, BowMoves.QUICK_MONTAGES[0], 0f, BowMoves.QUICK_LOOSES),
            new Shown(NOCKED_MESH, BowMoves.QUICK_MONTAGES[1], 0f, BowMoves.QUICK_LOOSES),
            new Shown(NOCKED_MESH, BowMoves.QUICK_MONTAGES[2], 0f, BowMoves.QUICK_LOOSES),
            new Shown(NOCKED_MESH, BowMoves.DRAW_MONTAGE, 0f, ON),
            new Shown(DRAW, BowMoves.DRAW_MONTAGE, 0f, BowMoves.DRAW_LASTS),
            new Shown(HOLD, BowMoves.DRAW_MONTAGE, BowMoves.DRAW_LASTS, ON),
            new Shown(DRAW_SOUND, BowMoves.QUICK_MONTAGES[0], 0f, BowMoves.QUICK_LOOSES),
            new Shown(DRAW_SOUND, BowMoves.QUICK_MONTAGES[1], 0f, BowMoves.QUICK_LOOSES),
            new Shown(DRAW_SOUND, BowMoves.QUICK_MONTAGES[2], 0f, BowMoves.QUICK_LOOSES),
            new Shown(DRAW_SOUND, BowMoves.DRAW_MONTAGE, 0f, BowMoves.DRAW_LASTS),
            new Shown(DRAW_SOUND, BowMoves.RAIN_MONTAGE, BowMoves.RAIN_NOCKS, BowMoves.RAIN_LOOSES),
            new Shown(HOLD_SOUND, BowMoves.DRAW_MONTAGE, BowMoves.DRAW_LASTS, ON),
            // once the string is far enough back for something to run along it
            new Shown(CURRENTS[0], BowMoves.DRAW_MONTAGE, 0.2f, ON),
            new Shown(CURRENTS[1], BowMoves.DRAW_MONTAGE, 0.2f, ON),
            new Shown(PHASE_WAKE, BowMoves.PHASE_MONTAGE, 0f, ON),
            new Shown(NOCKED_MESH, BowMoves.HUNT_MONTAGE, BowMoves.HUNT_NOCKS, BowMoves.HUNT_LOOSES),
            new Shown(HUNT_TIPS[0], BowMoves.HUNT_MONTAGE, 0f, BowMoves.HUNT_LOOSES),
            new Shown(HUNT_TIPS[1], BowMoves.HUNT_MONTAGE, 0f, BowMoves.HUNT_LOOSES),
            new Shown(HUNT_DRAW, BowMoves.HUNT_MONTAGE, BowMoves.HUNT_NOCKS, BowMoves.HUNT_LOOSES),
            new Shown(HUNT_HOLD, BowMoves.HUNT_MONTAGE, HUNT_GATHERS, BowMoves.HUNT_LOOSES),
            new Shown(NOCKED_MESH, BowMoves.RAIN_MONTAGE, BowMoves.RAIN_NOCKS, BowMoves.RAIN_LOOSES),
            new Shown(RAIN_TIPS[0], BowMoves.RAIN_MONTAGE, 0f, BowMoves.RAIN_LOOSES),
            new Shown(RAIN_TIPS[1], BowMoves.RAIN_MONTAGE, 0f, BowMoves.RAIN_LOOSES),
            new Shown(RAIN_CAST, BowMoves.RAIN_MONTAGE, BowMoves.RAIN_NOCKS, BowMoves.RAIN_LOOSES),
            // the finish's last arrow is the rain's once more
            new Shown(NOCKED_MESH, BowFinish.STRIKER_MONTAGE, BowFinish.NOCKS, BowFinish.LOOSES),
            new Shown(DRAW_SOUND, BowFinish.STRIKER_MONTAGE, BowFinish.NOCKS, BowFinish.LOOSES),
            new Shown(RAIN_TIPS[0], BowFinish.STRIKER_MONTAGE, BowFinish.NOCKS - 0.3f, BowFinish.LOOSES),
            new Shown(RAIN_TIPS[1], BowFinish.STRIKER_MONTAGE, BowFinish.NOCKS - 0.3f, BowFinish.LOOSES),
            new Shown(RAIN_CAST, BowFinish.STRIKER_MONTAGE, BowFinish.NOCKS, BowFinish.LOOSES));

    /** Seconds two orders may come closer together, or later, than they were given. */
    private static final float UNEVEN = 0.15f;
    /** Seconds between two blows its wielder flinches at, and the least one that makes them. */
    private static final float FLINCHES_APART = 0.6f;

    private static final float FLINCHES_AT = 1f;
    /** Seconds the sound of a string takes to be gone once it is let go. */
    private static final float SILENT_IN = 0.08f;
    /** Seconds within which another skill refused says nothing of its own. */
    private static final float REFUSED_AGAIN = 0.35f;

    // ---- what the abilities keep

    private transient int string;
    private transient long stringTick = Long.MIN_VALUE;
    /** From when, in the level's ticks, another arrow may leave. */
    private transient long looseFrom;

    /** Whether the string is taken for an arrow. */
    private transient boolean pulling;

    private transient double dodgedAt = Double.NEGATIVE_INFINITY;
    private transient int dodgeWay;

    /** Until when an arrow is a counter, and where the echo it shoots along with was left. */
    private transient double counterUntil = Double.NEGATIVE_INFINITY;

    private transient Vec3 echoAt = Vec3.ZERO;
    /** Until when a skill has the bow. */
    private transient double occupiedUntil = Double.NEGATIVE_INFINITY;

    private transient double flinchedAt = Double.NEGATIVE_INFINITY;

    @Nullable
    private transient Subscription blows;

    /** On the wielder's own client: whose refusals are listened for, and when the last one was heard. */
    @Nullable
    private transient AbilitySystemComponent asked;

    @Nullable
    private transient Subscription refusals;

    private transient double refusedAt = Double.NEGATIVE_INFINITY;

    /** For the wielder's own client: when the string was taken, in the world's seconds; NaN for a slack one. */
    private transient double takenAt = Double.NaN;

    /** For the wielder's own client: whether the rain's place is being chosen, and the circle there. */
    private transient boolean choosing;

    @Nullable
    private transient PrefabInstance circle;

    private transient double circleUntil;

    /** On a client, the echo a perfect dodge left. */
    @Nullable
    private transient StarEchoComponent echo;

    // ---- what is seen

    private transient float focus;
    private transient double aimDistance = BowAim.RANGE;
    private transient double aimWanted = BowAim.RANGE;
    private transient boolean onTarget;
    private transient boolean drawn;

    /** The montages the wielder's body plays, by their file, and how far each is. */
    private final transient Map<String, Float> playing = new HashMap<>();
    /** What is being shown, by its object. */
    private final transient Set<String> shown = new HashSet<>();

    private final transient Set<String> wanted = new HashSet<>();
    /** What is turned off but still fading; a player stopped for good later does not reach it any more. */
    private final transient List<FxHandle> fading = new ArrayList<>();

    private transient boolean wasNocked;

    @Override
    public String type() {
        return TYPE;
    }

    /** The bow {@code wielder} holds, or null. */
    @Nullable
    public static StarBowComponent of(@Nullable Entity wielder) {
        return wielder == null ? null : ESEntityRuntime.findCached(wielder, StarBowComponent.class);
    }

    // ---- the string of quick arrows

    /** Which of the three a quick arrow let go now would be: the one after the last, unless that is a while ago. */
    int nextOfTheString() {
        Level level = level();
        boolean forgotten = level == null
                || stringTick == Long.MIN_VALUE
                || (level.getGameTime() - stringTick) / 20f > BowMoves.STRING_FORGOTTEN;
        return forgotten ? 0 : string;
    }

    /** The string has been taken, for the next arrow. */
    void pressed() {
        pulling = true;
        takenAt = FrameTime.worldSeconds();
    }

    /** An arrow has gone: a quick one is followed by the next of the string, a drawn one by the first. */
    void loosed(boolean quick, int number) {
        pulling = false;
        takenAt = Double.NaN;
        Level level = level();
        string = quick ? (number + 1) % BowMoves.QUICK_MONTAGES.length : 0;
        stringTick = level == null ? Long.MIN_VALUE : level.getGameTime();
    }

    /** Let down, no arrow gone. */
    void letDown() {
        pulling = false;
        takenAt = Double.NaN;
    }

    boolean isPulling() {
        return pulling;
    }

    /**
     * Whether an arrow may leave now, {@code ticks} after the last, or {@code atOnce}; the next is counted from it then.
     * A server lets one come early, as orders arrive unevenly, but counts from when it was due: not each of them.
     */
    boolean mayLoose(int ticks, boolean atOnce) {
        Level level = level();
        long now = level == null ? 0 : level.getGameTime();
        if (!atOnce && now < looseFrom - Math.round(uneven() * 20f)) {
            return false;
        }
        looseFrom = Math.max(now, looseFrom) + ticks;
        return true;
    }

    /** The dodge has begun, {@code way} by {@link BowMoves#WAYS}. */
    void dodges(int way) {
        dodgedAt = seconds();
        dodgeWay = way;
    }

    int dodgeWay() {
        return dodgeWay;
    }

    /** Whether the last dodge began long enough ago for another, a server allowing for how unevenly orders arrive. */
    boolean mayDodge() {
        return seconds() - dodgedAt >= BowMoves.DODGE_CHAIN - uneven();
    }

    /** A client's own waits end within a tick, which is as fine as the level's time goes. */
    private float uneven() {
        Level level = level();
        return level != null && level.isClientSide() ? 1 / 20f : UNEVEN;
    }

    /** A blow has been dodged as it landed: the next arrow is a counter. */
    void phases() {
        counterUntil = seconds() + BowMoves.COUNTER_WINDOW;
    }

    /** The echo a perfect dodge leaves stands {@code at} there, to shoot along with the counter. */
    void leavesEcho(Vec3 at) {
        echoAt = at;
    }

    /** Whether an arrow let go now is a counter. */
    public boolean mayCounter() {
        return seconds() < counterUntil + uneven();
    }

    /** Where the echo stands. */
    Vec3 echoAt() {
        return echoAt;
    }

    /** The counter has been let go. */
    void countered() {
        counterUntil = Double.NEGATIVE_INFINITY;
    }

    /** A skill has the bow for so many seconds, 0 for no more. */
    void occupied(float seconds) {
        occupiedUntil = seconds > 0f ? seconds() + seconds : Double.NEGATIVE_INFINITY;
    }

    boolean isOccupied() {
        return seconds() < occupiedUntil - uneven();
    }

    private double seconds() {
        Level level = level();
        return level == null ? 0 : level.getGameTime() / 20.0;
    }

    // ---- for the crosshair and the stance

    /** Whether the string is drawn for a charged arrow, as every client sees it. */
    public boolean isDrawn() {
        return drawn;
    }

    /** Seconds since the wielder's own player took the string; 0 while it is slack. */
    public float drawnFor() {
        return Double.isNaN(takenAt) ? 0f : (float) (FrameTime.worldSeconds() - takenAt);
    }

    /** 0 to 1, how close the view is. */
    public float focus() {
        return focus;
    }

    /** Whether the crosshair is on somebody. */
    public boolean isOnTarget() {
        return onTarget;
    }

    /** What the crosshair of this client's own player is on, this frame; null for anybody else's bow. */
    @Nullable
    Vec3 aimedAt() {
        Entity host = hostEntity();
        if (!isOwn(host)) {
            return null;
        }
        PlayerViewPoints.ViewPoint view = PlayerViewPoints.of(host);
        return view.origin().add(view.direction().scale(aimDistance));
    }

    /** Where the nocked arrow's head is, in the level. */
    public Vec3 arrowTip() {
        ESObject tip = child(TIP);
        Entity host = hostEntity();
        if (tip != null) {
            return tip.levelPosition(FrameTime.partialTicks());
        }
        return host == null ? Vec3.ZERO : host.getEyePosition();
    }

    /** The flash of an arrow let go, at the grip and turned as the bow is; it stays where it was. */
    public void flash(String fx) {
        ESObject grip = child(GRIP);
        if (grip != null) {
            float partialTicks = FrameTime.partialTicks();
            BowFx.play(grip, fx, grip.levelPosition(partialTicks), grip.levelRotation(partialTicks));
        }
    }

    /** On a client: the echo a perfect dodge left, standing where the server says. */
    public void leaves(@Nullable StarEchoComponent echo, Vec3 at) {
        this.echo = echo;
        leavesEcho(at);
    }

    /** On a client: the echo shoots as well, along {@code way}. */
    public void echoShoots(Vec3 way) {
        if (echo != null) {
            echo.shoots(way);
            echo = null;
        }
    }

    /** The place for the rain is being chosen: a circle follows the crosshair on the wielder's own client. */
    void choosesPlace(boolean on) {
        if (choosing && !on) {
            circleUntil = FrameTime.worldSeconds() + CIRCLE_STAYS;
        }
        choosing = on && isOwn(hostEntity());
    }

    private void circle(Entity host) {
        if (!choosing) {
            if (circle != null && FrameTime.worldSeconds() >= circleUntil) {
                dropCircle();
            }
            return;
        }
        Vec3 at = BowAim.ground(host, BowMoves.RAIN_REACH);
        if (circle == null || circle.isDestroyed()) {
            circle = LocalPrefabs.spawn(host.level(), BowMoves.CIRCLE, at, new Quaternionf(), null);
        } else {
            circle.place(at, new Quaternionf());
        }
    }

    private void dropCircle() {
        LocalPrefabs.destroy(circle);
        circle = null;
    }

    // ---- every tick and frame

    @Override
    public void onEnable() {
        Entity host = hostEntity();
        if (host == null || host.level().isClientSide()) {
            return;
        }
        blows = Body.of(host).onAnyDamage(this::hurt);
    }

    @Override
    public void onDisable() {
        if (blows != null) {
            blows.close();
            blows = null;
        }
        hearsRefusals(null);
        choosing = false;
        dropCircle();
    }

    /**
     * On the server: the wielder has been hurt, which is seen on it when it is much, now and then. The event's number is
     * the side the blow comes from ({@link BowMoves#HURT_SIDES}): where the striker stands differs from client to client.
     */
    private void hurt(DamageEvents.Info blow) {
        AbilitySystemComponent system = AbilitySystems.of(hostEntity());
        if (system == null || blow.amount() < FLINCHES_AT || seconds() - flinchedAt < FLINCHES_APART) {
            return;
        }
        flinchedAt = seconds();
        system.handleGameplayEvent(GameplayEventData.of(
                BowMoves.HURT_TAKEN,
                blow.attacker(),
                blow.victim(),
                fromRight(blow.victim(), blow.attacker()) ? 1f : 0f));
    }

    private void hearsRefusals(@Nullable AbilitySystemComponent system) {
        if (system == asked) {
            return;
        }
        if (refusals != null) {
            refusals.close();
        }
        asked = system;
        refusals = system == null ? null : system.onAbilityFailed(this::refused);
    }

    /** A skill still cooling down, or that cannot be paid for, says so to whoever pressed its key. */
    private void refused(AbilitySystemComponent.AbilityFailed failed) {
        Entity host = hostEntity();
        if (host == null
                || seconds() - refusedAt < REFUSED_AGAIN
                || !failed.spec().def().settings().assetTags().hasTag(EsGameplayTags.ABILITY_SKILL)
                || !failed.failureReason().hasTag(AbilitySystemSettings.activateFailCostTag)
                        && !failed.failureReason().hasTag(AbilitySystemSettings.activateFailCooldownTag)) {
            return;
        }
        refusedAt = seconds();
        BowFx.sound(level(), host.getEyePosition(), BowSounds.DENY);
    }

    private static boolean fromRight(Entity body, @Nullable Entity striker) {
        if (striker == null) {
            return false;
        }
        Vec3 off = striker.position().subtract(body.position());
        float yaw = (float) Math.toDegrees(Math.atan2(-off.x, off.z));
        return Mth.wrapDegrees(yaw - body.getYRot()) > 0f;
    }

    @Override
    public void updateTick(float deltaSeconds) {
        Entity host = hostEntity();
        if (!isOwn(host)) {
            return;
        }
        hearsRefusals(AbilitySystems.of(host));
        PlayerViewPoints.ViewPoint view = PlayerViewPoints.of(host);
        BowAim aim = BowAim.along(host, view);
        double beside = host.getEyePosition().subtract(view.origin()).dot(view.direction());
        aimWanted = Math.max(aim.point().distanceTo(view.origin()), beside + LEAST_AHEAD);
        onTarget = aim.target() != null;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        Entity host = hostEntity();
        if (host == null || !host.level().isClientSide()) {
            return;
        }
        listen(host);
        drawn = playing.containsKey(BowMoves.DRAW_MONTAGE);
        wanted.clear();
        for (Shown each : SHOWN) {
            Float at = playing.get(each.montage());
            if (at != null && at >= each.from() && at < each.until()) {
                wanted.add(each.object());
            }
        }
        boolean nocked = wanted.contains(NOCKED_MESH);
        for (Shown each : SHOWN) {
            show(each.object(), wanted.contains(each.object()), nocked);
        }
        if (wasNocked && !nocked) {
            goesWithTheArrow();
        }
        wasNocked = nocked;
        for (int i = 0; i < CURRENTS.length; i++) {
            if (wanted.contains(CURRENTS[i])) {
                alongTheString(CURRENTS[i], LIMBS[i]);
            }
        }
        if (wanted.contains(HUNT_HOLD)) {
            gathers(playing.get(BowMoves.HUNT_MONTAGE));
        }
        if (isOwn(host)) {
            look(host, deltaSeconds);
            circle(host);
        }
    }

    /** What the wielder's body plays now. */
    private void listen(Entity host) {
        playing.clear();
        PrefabInstance body = ESEntityRuntime.instance(host, ESMount.BODY);
        AnimationBlueprintComponent animation = body == null ? null : MontagePlays.blueprintOf(body.root());
        if (animation == null) {
            return;
        }
        for (MontageInstance each : animation.montages().instances()) {
            if (each.isActive()) {
                playing.put(each.assetRef(), each.position());
            }
        }
    }

    /** The hunt's light on its arrow grows as the string comes back, and is drawn into the arrow just before it goes. */
    private void gathers(float at) {
        ESObject light = child(HUNT_HOLD);
        if (light != null) {
            float grown = Mth.clamp((at - HUNT_GATHERS) / (HUNT_SHRINKS - HUNT_GATHERS), 0f, 1f);
            float gone = Mth.clamp((at - HUNT_SHRINKS) / (BowMoves.HUNT_LOOSES - HUNT_SHRINKS), 0f, 1f);
            float size = Mth.lerp(gone, Mth.lerp(grown * grown * (3f - 2f * grown), 0.48f, 1f), 0.18f);
            light.transform().localScale(size, size, size);
        }
    }

    /** An effect from one end of the bow turned along the string, to the arrow: its front there, its up to the string. */
    private void alongTheString(String current, String limb) {
        ESObject effect = child(current);
        ESObject end = child(limb);
        ESObject tip = child(TIP);
        ESObject string = child(STRING);
        if (effect == null || end == null || tip == null || string == null) {
            return;
        }
        float partialTicks = FrameTime.partialTicks();
        Vec3 from = end.levelPosition(partialTicks);
        Vector3f ahead = tip.levelPosition(partialTicks).subtract(from).toVector3f();
        Vector3f up = string.levelPosition(partialTicks).subtract(from).toVector3f();
        if (ahead.lengthSquared() < 1e-6f) {
            return;
        }
        ahead.normalize();
        up.sub(new Vector3f(ahead).mul(ahead.dot(up)));
        if (up.lengthSquared() < 1e-6f) {
            return;
        }
        up.normalize();
        Quaternionf inLevel =
                new Quaternionf().setFromNormalized(new Matrix3f(new Vector3f(up).cross(ahead), up, ahead));
        Quaternionf inEnd = end.levelRotation(partialTicks).invert().mul(inLevel);
        effect.transform().setLocalRotationDegrees(ESTransform.degrees(inEnd), true);
    }

    /** The camera, for the player whose own it is. */
    private void look(Entity host, float deltaSeconds) {
        AbilitySystemComponent system = AbilitySystems.of(host);
        boolean focusing = system != null && system.hasTag(BowMoves.FOCUSING);
        float step = deltaSeconds / FOCUS_SECONDS;
        focus = Mth.clamp(focus + (focusing ? step : -step), 0f, 1f);
        ESObject boom = child(CAMERA_BOOM);
        SpringArmComponent arm = boom == null ? null : boom.getComponent(SpringArmComponent.class);
        if (arm != null) {
            float eased = focus * focus * (3f - 2f * focus);
            arm.targetArmLength = Mth.lerp(eased, ARM, FOCUS_ARM);
            arm.socketOffset.set(SHOULDER).lerp(FOCUS_SHOULDER, eased);
        }
        aimDistance = Mth.lerp(1f - (float) Math.exp(-DISTANCE_RATE * deltaSeconds), aimDistance, aimWanted);
    }

    /** What was still fading on the arrow, an earlier part of its draw, does not stay behind as it goes. */
    private void goesWithTheArrow() {
        for (FxHandle each : fading) {
            each.stop(true);
        }
        fading.clear();
    }

    private void fades(FxPlayer player) {
        FxHandle left = player.instance();
        fading.removeIf(each -> !each.isAlive());
        if (left != null) {
            fading.add(left);
        }
        player.stop(false);
    }

    /** Turns one of {@link #SHOWN} on or off: faded out while an arrow is {@code nocked}, gone as it goes. */
    private void show(String name, boolean on, boolean nocked) {
        if (on ? !shown.add(name) : !shown.remove(name)) {
            return;
        }
        ESObject at = child(name);
        if (at == null) {
            return;
        }
        if (NOCKED_MESH.equals(name)) {
            at.setVisible(on);
            return;
        }
        FxPlayer player = at.getComponent(FxPlayer.class);
        if (player != null && on) {
            player.play();
        } else if (player != null && PHASE_WAKE.equals(name)) {
            player.stop(false);
        } else if (player != null && nocked) {
            fades(player);
        } else if (player != null) {
            player.stop(true);
        }
        AudioComponent sound = at.getComponent(AudioComponent.class);
        if (sound != null && on) {
            sound.play();
        } else if (sound != null) {
            sound.fadeOut(SILENT_IN, 0f);
        }
    }

    private static boolean isOwn(@Nullable Entity host) {
        return host instanceof Player player && player.level().isClientSide() && player.isLocalPlayer();
    }

    @Nullable
    private ESObject child(String name) {
        ESObject self = owner();
        return self == null ? null : self.findByName(name);
    }
}
