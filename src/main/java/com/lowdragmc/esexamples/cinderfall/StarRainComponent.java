package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.camera.CameraShake;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.combat.AttackRules;
import com.lowdragmc.entitystudio.runtime.combat.AttackWindow;
import com.lowdragmc.entitystudio.runtime.combat.Attacks;
import com.lowdragmc.entitystudio.runtime.fx.FxPlayer;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The rain once its arrow is on its way up: the sky opens over a circle on the ground, {@value #WAVES} waves of arrows
 * come down in it, and last a great spear, the verdict. The server's hurts whoever is in the circle as each wave lands;
 * the one every client makes of the rain's cue is seen and heard. Both go by the same times ({@link #WAVES_FROM}…).
 */
public class StarRainComponent extends ESComponent {

    public static final String TYPE = CinderfallExample.NS + ":star_rain";

    // ---- the prefab's objects, an FX Player each

    /** The arrow sent up, from the bow it left. */
    public static final String ASCENT = "ascent";

    public static final String ZONE = "zone";
    public static final String HEAVEN = "heaven";
    public static final String OMEN = "omen";
    public static final String SPEAR = "spear";
    public static final String VERDICT = "verdict";
    /** The arrows falling, used over and over: as many as are ever on their way at once. */
    public static final String DROP = "drop";

    public static final int DROPS = 32;

    // ---- the times, ticks from the arrow's leaving the string

    private static final float ASCENT_FROM = 1;
    private static final float ASCENT_TO = 9;
    private static final float HEAVEN_AT = 9;
    static final int WAVES_FROM = 18;
    static final int WAVES_APART = 3;
    public static final int WAVES = 18;
    private static final int A_WAVE = 9;
    /** From a wave's start to where the server has it land. */
    static final int FALLS_FOR = 5;

    private static final float OMEN_AT = 75;
    private static final float SPEAR_AT = 82;
    /** The spear hangs in the gate so long, and is down so long after. */
    private static final float SPEAR_SINKS = 24;

    private static final float SPEAR_FALLS = 7;
    static final int VERDICT_AT = 113;
    private static final float SPEAR_GONE = 118;
    private static final float ENDS = 160;

    /** Ticks into its sound at which an arrow is down, and the spear. */
    private static final float ARROW_HEARD_DOWN = 10;

    private static final float SPEAR_HEARD_DOWN = 24;

    // ---- the places, blocks over the circle's middle

    private static final float SKY = 12.4f;
    private static final float OMEN_UP = 8.3f;
    private static final float SPEAR_SINKS_BY = 5.61f;
    /** Projected on the ground: a little over it. */
    private static final float OVER_GROUND = 0.05f;

    /** Blocks a tick the arrow goes up at. */
    private static final float ASCENDS = 2.04f;
    /** Under the circle's own height a body still counts as standing in it. */
    private static final float BELOW = 0.6f;
    /** Drops on uneven ground come down on it, this far over and under the middle's. */
    private static final double UNEVEN = 3;

    /** The verdict felt by everybody near it: in full this far off, and nothing further than that, blocks. */
    private static final float FELT = 8f;

    private static final float UNFELT = 30f;

    private static final CameraShake BLOW = CameraShake.builder()
            .duration(0.7f)
            .blend(0.02f, 0.55f)
            .frequency(11f)
            .position(0.03f, 0.09f, 0.03f)
            .rotation(1.1f, 0.4f, 0.8f)
            .build();

    private static final float TICK = 0.05f;

    /** One arrow of the waves: when it starts, ticks, how long it falls, where it lands, and from which side. */
    private record Drop(int start, int lasts, float x, float z, float driftX, float driftZ) {}

    private static final List<Drop> ART = drops();

    private static List<Drop> drops() {
        // the art's own numbers, by which its arrows spread evenly over the circle
        Random random = new Random(1717);
        List<Drop> drops = new ArrayList<>();
        for (int i = 0; i < WAVES * A_WAVE; i++) {
            float angle = i * 2.39996f;
            float r = 0.5f + 5.81f * (float) Math.sqrt(random.nextFloat());
            int start = WAVES_FROM + i / A_WAVE * WAVES_APART + random.nextInt(3);
            int lasts = 5 + random.nextInt(2);
            float drift = r * (0.48f + 0.22f * random.nextFloat());
            float from = angle + 3.34f;
            drops.add(new Drop(
                    start,
                    lasts,
                    Mth.cos(angle) * r,
                    Mth.sin(angle) * r,
                    Mth.cos(from) * drift,
                    Mth.sin(from) * drift));
        }
        return List.copyOf(drops);
    }

    @Nullable
    private transient Entity caster;

    private transient Vec3 middle = Vec3.ZERO;
    /** Where the arrow sent up left the bow, from the middle. */
    private transient Vector3f left = new Vector3f();

    private transient boolean falling;
    private transient float ticks;
    /** The server's own count, by which it hurts. */
    private transient int tick;

    private final transient ESObject[] flying = new ESObject[ART.size()];
    private final transient float[] grounds = new float[ART.size()];
    private final transient Deque<ESObject> free = new ArrayDeque<>();

    @Override
    public String type() {
        return TYPE;
    }

    /** The rain that hurts, on the server. */
    public static void fall(Entity caster, Vec3 middle) {
        ESObject root = Projectiles.send(caster, BowMoves.RAINING, middle, new Quaternionf());
        StarRainComponent rain = root == null ? null : root.getComponent(StarRainComponent.class);
        if (rain != null) {
            rain.begin(caster, middle, middle);
        }
    }

    /** The rain that is seen, on a client; the arrow goes up from {@code tip}. */
    public static void show(Entity caster, Vec3 middle, Vec3 tip) {
        LocalPrefabs.spawn(caster.level(), BowMoves.RAINING, middle, new Quaternionf(), tree -> {
            StarRainComponent rain = tree.root().getComponent(StarRainComponent.class);
            if (rain != null) {
                rain.begin(caster, middle, tip);
            }
        });
    }

    private void begin(Entity caster, Vec3 middle, Vec3 tip) {
        this.caster = caster;
        this.middle = middle;
        left = tip.subtract(middle).toVector3f();
        ticks = 0f;
        tick = 0;
        falling = true;
    }

    @Override
    public void onBeginPlay() {
        Level level = level();
        if (level == null || !level.isClientSide() || !falling) {
            return;
        }
        for (int i = 0; i < DROPS; i++) {
            ESObject drop = child(DROP + i);
            if (drop != null) {
                free.add(drop);
            }
        }
        for (int i = 0; i < grounds.length; i++) {
            Drop drop = ART.get(i);
            Vec3 lands = middle.add(drop.x(), 0, drop.z());
            double off = caster == null ? 0 : WeaponAim.settled(caster, lands.add(0, UNEVEN, 0)).y - middle.y;
            grounds[i] = Math.abs(off) > UNEVEN ? 0f : (float) off;
        }
        put(child(ZONE), 0f, OVER_GROUND, 0f);
        put(child(HEAVEN), 0f, SKY, 0f);
        put(child(OMEN), 0f, OMEN_UP, 0f);
        put(child(VERDICT), 0f, OVER_GROUND, 0f);
        play(ZONE);
    }

    // ---- the server's

    @Override
    public void updateTick(float deltaSeconds) {
        Level level = level();
        if (level == null || level.isClientSide() || !falling) {
            return;
        }
        if (!Projectiles.isIn(level, caster) || tick > VERDICT_AT) {
            leave();
            return;
        }
        int since = tick - WAVES_FROM - FALLS_FOR;
        if (since >= 0 && since % WAVES_APART == 0 && since / WAVES_APART < WAVES) {
            strike(BowMoves.Shot.RAIN);
        }
        if (tick == VERDICT_AT) {
            strike(BowMoves.Shot.VERDICT);
        }
        tick++;
    }

    /** Everybody in the circle, once. */
    private void strike(BowMoves.Shot shot) {
        Attacks.Attack attack = Attacks.by(caster)
                .named("xingqi_rain")
                .rules(new AttackRules().lineOfSight(false).sweep(false))
                .actions(StarArrowComponent.actions(shot, BowMoves.blowFor(shot, 0f)))
                .authority(true);
        // an attack's shapes have no upright cylinder: three slabs across the circle make one, near enough
        for (int i = 0; i < 3; i++) {
            attack.source(new Slab(middle, i));
        }
        attack.overlap();
    }

    /** One of three boxes in the circle, from the ground to the sky. */
    private record Slab(Vec3 middle, int which) implements AttackWindow.Source {
        private static final float[] WIDE = {0.94f, 0.707f, 0.34f};

        @Override
        public boolean sample(AttackWindow.Sample dest) {
            float up = (SKY + BELOW) / 2f;
            dest.x = middle.x;
            dest.y = middle.y - BELOW + up;
            dest.z = middle.z;
            dest.rotation.identity();
            dest.shape.kind = EsShape.Kind.BOX;
            dest.shape.halfExtents.set(
                    WIDE[which] * BowMoves.RAIN_RADIUS, up, WIDE[WIDE.length - 1 - which] * BowMoves.RAIN_RADIUS);
            return true;
        }

        @Override
        @Nullable
        public ColliderComponent collider() {
            return null;
        }

        @Override
        public String bone() {
            return "";
        }
    }

    // ---- a client's

    @Override
    public void updateFrame(float deltaSeconds) {
        Level level = level();
        if (level == null || !level.isClientSide() || !falling) {
            return;
        }
        float before = ticks;
        ticks += deltaSeconds / TICK;
        ascent(before);
        if (passed(before, HEAVEN_AT)) {
            play(HEAVEN);
            PlacedFx.sound(level, middle.add(0, SKY, 0), BowSounds.RAIN_OPEN);
        }
        for (int i = 0; i < flying.length; i++) {
            drop(level, i, before);
        }
        if (passed(before, OMEN_AT)) {
            play(OMEN);
        }
        spear(level, before);
        if (passed(before, VERDICT_AT)) {
            play(VERDICT);
            PlacedFx.sound(level, middle, BowSounds.RAIN_VERDICT);
            PlacedFx.felt(middle, BLOW, FELT, UNFELT);
        }
        if (ticks > ENDS) {
            leave();
        }
    }

    private boolean passed(float before, float at) {
        return before < at && ticks >= at;
    }

    private void ascent(float before) {
        ESObject arrow = child(ASCENT);
        if (ticks < ASCENT_FROM || before >= ASCENT_TO) {
            return;
        }
        float up = (Math.min(ticks, ASCENT_TO) - ASCENT_FROM) * ASCENDS;
        put(arrow, left.x, left.y + up, left.z);
        if (passed(before, ASCENT_FROM)) {
            play(ASCENT);
        }
        if (ticks >= ASCENT_TO) {
            stop(ASCENT, false);
        }
    }

    private void drop(Level level, int index, float before) {
        Drop drop = ART.get(index);
        // one for its wave
        boolean heard = index % A_WAVE == 0;
        if (heard && passed(before, drop.start() + drop.lasts() - ARROW_HEARD_DOWN)) {
            PlacedFx.sound(level, middle.add(drop.x(), SKY / 2, drop.z()), BowSounds.RAIN_ARROW);
        }
        if (passed(before, drop.start())) {
            ESObject taken = free.poll();
            flying[index] = taken;
            fall(taken, index, 0f);
            FxPlayer player = taken == null ? null : taken.getComponent(FxPlayer.class);
            if (player != null) {
                PlacedFx.start(player);
            }
        }
        if (ticks < drop.start() || before >= drop.start() + drop.lasts()) {
            return;
        }
        float fallen = Mth.clamp((ticks - drop.start()) / drop.lasts(), 0f, 1f);
        ESObject arrow = flying[index];
        fall(arrow, index, fallen);
        if (fallen < 1f) {
            return;
        }
        if (arrow != null) {
            FxPlayer player = arrow.getComponent(FxPlayer.class);
            if (player != null) {
                player.stop(true);
            }
            free.add(arrow);
            flying[index] = null;
        }
        Vec3 lands = middle.add(drop.x(), grounds[index], drop.z());
        PlacedFx.play(owner(), BowMoves.fx("rain/land"), lands, new Quaternionf());
        if (heard) {
            PlacedFx.sound(level, lands, BowSounds.RAIN_LAND);
        }
    }

    /** An arrow {@code fallen} of its way: tip down, aslant. */
    private void fall(@Nullable ESObject arrow, int index, float fallen) {
        if (arrow == null) {
            return;
        }
        Drop drop = ART.get(index);
        float left = 1f - fallen;
        put(arrow, drop.x() + drop.driftX() * left, Mth.lerp(fallen, SKY, grounds[index]), drop.z()
                + drop.driftZ() * left);
        Quaternionf turn = new Quaternionf()
                .rotationTo(new Vector3f(0f, 1f, 0f),
                        new Vector3f(drop.driftX(), SKY - grounds[index], drop.driftZ()).normalize());
        arrow.transform().setLocalRotationDegrees(ESTransform.degrees(turn), true);
    }

    /** The great spear: it sinks out of the gate, hangs, and is down at once. */
    private void spear(Level level, float before) {
        if (ticks < SPEAR_AT || before >= SPEAR_GONE) {
            return;
        }
        float sunk = Mth.clamp((ticks - SPEAR_AT) / SPEAR_SINKS, 0f, 1f);
        float fallen = Mth.clamp((ticks - SPEAR_AT - SPEAR_SINKS) / SPEAR_FALLS, 0f, 1f);
        put(child(SPEAR), 0f,
                (SKY - SPEAR_SINKS_BY * (1f - (1f - sunk) * (1f - sunk))) * (1f - fallen * fallen * fallen), 0f);
        if (passed(before, SPEAR_AT)) {
            play(SPEAR);
        }
        if (passed(before, VERDICT_AT - SPEAR_HEARD_DOWN)) {
            PlacedFx.sound(level, middle.add(0, SKY, 0), BowSounds.RAIN_SPEAR);
        }
        if (ticks >= SPEAR_GONE) {
            stop(SPEAR, true);
        }
    }

    private void leave() {
        falling = false;
        ESObject self = owner();
        if (self != null) {
            self.destroyPrefab();
        }
    }

    // ---- the objects

    private static void put(@Nullable ESObject object, float x, float y, float z) {
        if (object != null) {
            object.transform().setLocalPosition(new Vector3f(x, y, z), true);
        }
    }

    private void play(String name) {
        FxPlayer player = player(name);
        if (player != null) {
            PlacedFx.start(player);
        }
    }

    private void stop(String name, boolean force) {
        FxPlayer player = player(name);
        if (player != null) {
            player.stop(force);
        }
    }

    @Nullable
    private FxPlayer player(String name) {
        ESObject object = child(name);
        return object == null ? null : object.getComponent(FxPlayer.class);
    }

    @Nullable
    private ESObject child(String name) {
        ESObject self = owner();
        return self == null ? null : self.findByName(name);
    }
}
