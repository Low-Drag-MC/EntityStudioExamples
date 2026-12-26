package com.lowdragmc.esexamples.ai_playground.claw.sim;

import com.lowdragmc.minebox3d.physics.Body;
import com.lowdragmc.minebox3d.physics.BodyDef;
import com.lowdragmc.minebox3d.physics.BodyType;
import com.lowdragmc.minebox3d.physics.ContactPoints;
import com.lowdragmc.minebox3d.physics.Geometry;
import com.lowdragmc.minebox3d.physics.PhysicsWorld;
import com.lowdragmc.minebox3d.physics.Shape;
import com.lowdragmc.minebox3d.physics.ShapeDef;
import com.lowdragmc.minebox3d.physics.WorldDef;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What is behind the glass: a world of physics of its own with the walls, the heap and the claw. It knows nothing of
 * coins or players; {@link Program} drives it and the game asks what fell into the chute.
 */
public final class Cabinet implements AutoCloseable {
    private static final Quaternionf STRAIGHT = new Quaternionf();
    private static final float THICK = 0.5f;
    private static final float POUR_HEIGHT = 1.3f;
    private static final int CALM_TICKS = 40;
    /** The round piece of the floor: as large as the chute's corner lets it be. */
    public static final float TABLE_AT = 0.13f;
    public static final float TABLE_RADIUS = 0.58f;
    private static final int TABLE_SIDES = 32;
    /** What walls, glass and floor are to the filters. */
    static final long WALLS = 4L;
    /** A toy over the chute that has not fallen through it after so many ticks, and is no higher than this, is stuck there. */
    private static final int STUCK_TICKS = 16;
    private static final float STUCK_BELOW = 0.75f;
    /** After so many more its limbs give way too. */
    private static final int FOLDS_TICKS = 24;
    /** How hard it is drawn in at most, times its weight. */
    private static final float SLURP_MOST = 6f;

    public final Tuning tuning;
    public final Crane crane;
    private final float scale;
    private final PhysicsWorld world;
    private final Body turntable;
    private final List<ToyBody> toys = new ArrayList<>();
    private final ContactPoints touching = new ContactPoints();
    private int nextId = 2;
    private int ticks;
    private int escapes;
    private float shakeX;
    private float shakeZ;
    private int shakeTicks;
    private float turning;
    private float magnet;
    private float grip = 1f;
    /** Ticks for which a toy has lain on the chute's edge. */
    private final Map<ToyBody, Integer> stuck = new HashMap<>();
    private int slurps;

    public Cabinet(Tuning tuning) {
        this.tuning = tuning;
        scale = tuning.scale;
        WorldDef def = new WorldDef().gravity(0f, -tuning.gravity * scale, 0f);
        def.contactHertz = tuning.contactHertz;
        def.contactDampingRatio = tuning.contactDamping;
        def.contactSpeed = tuning.contactSpeed * scale;
        def.restitutionThreshold = 0.6f * scale;
        world = PhysicsWorld.create(def);
        Body walls = world.createBody(new BodyDef());
        float half = Machine.HALF;
        float top = Machine.TOP;
        float deep = -0.8f;
        // the floor in two pieces that leave the chute's corner open
        float backZ = (Machine.CHUTE_Z - half) / 2f;
        box(walls, half, THICK / 2, (Machine.CHUTE_Z + half) / 2f, 0f, -THICK / 2, backZ, 0.6f);
        box(walls, (half - Machine.CHUTE_X) / 2f, THICK / 2, (half - Machine.CHUTE_Z) / 2f,
                (half + Machine.CHUTE_X) / 2f, -THICK / 2, (Machine.CHUTE_Z + half) / 2f, 0.6f);
        // the glass, as thick as may be so that nothing is pressed through it
        float middle = (top + deep) / 2f;
        float tall = (top - deep) / 2f + THICK;
        for (int side = -1; side <= 1; side += 2) {
            box(walls, THICK / 2, tall, half + THICK, side * (half + THICK / 2), middle, 0f, 0.2f);
            box(walls, half + THICK, tall, THICK / 2, 0f, middle, side * (half + THICK / 2), 0.2f);
        }
        box(walls, half + THICK, THICK / 2, half + THICK, 0f, top + THICK / 2, 0f, 0.2f);
        // the chute's own low walls
        float wall = Machine.WALL_THICK / 2f;
        float high = Machine.CHUTE_WALL / 2f;
        box(walls, wall, high, (half - Machine.CHUTE_Z) / 2f, Machine.CHUTE_X + wall, high, (Machine.CHUTE_Z + half) / 2f, 0.1f);
        box(walls, (half + Machine.CHUTE_X) / 2f, high, wall, (Machine.CHUTE_X - half) / 2f, high, Machine.CHUTE_Z - wall, 0.1f);
        // a disc let into the floor, higher than it by less than one sees
        turntable = world.createBody(new BodyDef().type(BodyType.KINEMATIC)
                .position(TABLE_AT * scale, 0, -TABLE_AT * scale));
        turntable.createShape(new ShapeDef().friction(0.9f), table());
        crane = new Crane(world, tuning);
    }

    private Geometry table() {
        float[] points = new float[TABLE_SIDES * 6];
        for (int i = 0; i < TABLE_SIDES * 2; i++) {
            double angle = Math.PI * 2 * (i % TABLE_SIDES) / TABLE_SIDES;
            points[i * 3] = (float) Math.cos(angle) * TABLE_RADIUS * scale;
            points[i * 3 + 1] = (i < TABLE_SIDES ? 0.004f : -0.05f) * scale;
            points[i * 3 + 2] = (float) Math.sin(angle) * TABLE_RADIUS * scale;
        }
        return new Geometry.Hull(points);
    }

    private void box(Body body, float hx, float hy, float hz, float x, float y, float z, float friction) {
        body.createShape(new ShapeDef().friction(friction).filter(WALLS, ~0L, 0), Geometry.Box.of(hx * scale, hy * scale, hz * scale,
                x * scale, y * scale, z * scale));
    }

    // ---- toys ----------------------------------------------------------------------------------

    public ToyBody add(ToyKind kind, Vector3d at, Quaternionf turned) {
        ToyBody toy = new ToyBody(world, nextId++, kind, scale, at, turned);
        toy.setGripOfAll(grip);
        toys.add(toy);
        return toy;
    }

    /** Lets one fall in from above, turned about its middle as given. */
    public ToyBody pour(ToyKind kind, double x, double z, Quaternionf turned) {
        Vector3f middle = turned.transform(new Vector3f(kind.trunk().at()));
        // no longer than this from its trunk's middle in any direction, so it touches neither glass nor lid
        double free = Machine.HALF - 0.3;
        double at = Math.clamp(x, -free, free);
        double back = Math.clamp(z, -free, free);
        return add(kind, new Vector3d(at - middle.x, POUR_HEIGHT - middle.y, back - middle.z), turned);
    }

    public void remove(ToyBody toy) {
        if (toys.remove(toy)) {
            toy.destroy();
        }
    }

    public List<ToyBody> toys() {
        return toys;
    }

    @Nullable
    public ToyBody toy(int id) {
        for (ToyBody toy : toys) {
            if (toy.id == id) {
                return toy;
            }
        }
        return null;
    }

    /** The toys whose trunk has fallen through the chute. The caller takes them out. */
    public List<ToyBody> fallen() {
        List<ToyBody> fallen = new ArrayList<>();
        Vector3d at = new Vector3d();
        for (ToyBody toy : toys) {
            if (toy.position(0, at).y < Machine.WON_BELOW) {
                fallen.add(toy);
            }
        }
        return fallen;
    }

    /** How many of the claw's fingers touch the toy. */
    public int fingersOn(ToyBody toy) {
        int count = 0;
        for (int i = 0; i < Crane.FINGERS; i++) {
            int points = crane.finger(i).contactPoints(touching);
            for (int p = 0; p < points; p++) {
                Shape other = touching.otherShape(p);
                if (other != null && touching.totalNormalImpulse(p) > 0f && belongs(toy, other.body())) {
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private static boolean belongs(ToyBody toy, Body body) {
        for (int i = 0; i < toy.parts(); i++) {
            if (toy.body(i) == body) {
                return true;
            }
        }
        return false;
    }

    // ---- what happens to the machine -----------------------------------------------------------

    /** A shove from outside: everything inside is thrown the other way, blocks/s², for so many ticks. */
    public void shake(float x, float z, int ticks) {
        shakeX = x;
        shakeZ = z;
        shakeTicks = ticks;
        toys.forEach(ToyBody::wake);
    }

    /** How rough everything is, times what it is dry. */
    public void grip(float times) {
        grip = times;
        toys.forEach(toy -> toy.setGripOfAll(times));
    }

    /** How strongly the claw pulls what is of metal, blocks/s² near by; 0 for no magnet. */
    public void magnet(float pull) {
        magnet = pull;
    }

    /** Turns the round piece of the floor, radians a second; 0 stops it. */
    public void turntable(float speed) {
        turning = speed;
        turntable.setAngularVelocity(0f, speed, 0f);
        toys.forEach(ToyBody::wake);
    }

    /** How far the round piece has turned, radians. */
    public float turned() {
        Quaternionf now = turntable.rotation(new Quaternionf());
        return (float) (2 * Math.atan2(now.y, now.w));
    }

    // ---- time ----------------------------------------------------------------------------------

    /** A twentieth of a second. */
    public void tick() {
        float seconds = Rail.TICK / tuning.stepsPerTick;
        float shove = shakeTicks > 0 ? 1f : 0f;
        world.setGravity(shakeX * shove * scale, -tuning.gravity * scale, shakeZ * shove * scale);
        findStuck();
        for (int i = 0; i < tuning.stepsPerTick; i++) {
            crane.beforeStep(i, tuning.stepsPerTick, seconds);
            slurp();
            if (magnet > 0f) {
                pull();
            }
            world.step(seconds, tuning.subSteps);
        }
        crane.afterTick();
        if (shakeTicks > 0) {
            shakeTicks--;
        }
        keepInside();
        if (++ticks % CALM_TICKS == 0) {
            letSleep();
        }
    }

    /**
     * A heap whose springs still tremble by less than one can see is put to sleep: what sleeps costs no time and is not
     * sent. All or none, for toys that touch sleep together.
     */
    private void letSleep() {
        boolean calm = turning == 0f;
        for (ToyBody toy : toys) {
            calm &= toy.hasRested() | !toy.isAwake();
        }
        if (calm) {
            toys.stream().filter(ToyBody::isAwake).forEach(ToyBody::sleep);
        }
    }

    private void pull() {
        Vector3d claw = crane.position(new Vector3d()).sub(0, 0.25, 0);
        Vector3d way = new Vector3d();
        for (ToyBody toy : toys) {
            if (toy.kind.metal()) {
                claw.sub(toy.position(0, way), way);
                double far = way.length();
                if (far < 0.6) {
                    way.mul(magnet * (1 - far / 0.6) / Math.max(far, 0.05));
                    toy.wake();
                    toy.accelerate((float) way.x, (float) way.y, (float) way.z);
                }
            }
        }
    }

    /** What has come over the chute and hangs on its walls, as the Big One does, is as good as won: see {@link #slurp}. */
    private void findStuck() {
        Vector3d at = new Vector3d();
        for (ToyBody toy : toys) {
            toy.position(0, at);
            if (Machine.overChute(at.x, at.z) && at.y > Machine.WON_BELOW && at.y < STUCK_BELOW && fingersOn(toy) == 0) {
                int since = stuck.merge(toy, 1, Integer::sum) - STUCK_TICKS;
                if (since == 0) {
                    slurps++;
                } else if (since == FOLDS_TICKS) {
                    toy.folds(true);
                }
            } else {
                Integer since = stuck.remove(toy);
                if (since != null && since >= STUCK_TICKS + FOLDS_TICKS) {
                    toy.folds(false);
                }
            }
        }
        stuck.keySet().retainAll(toys);
    }

    /** The chute draws in what is stuck in it, harder the longer it takes. */
    private void slurp() {
        Vector3d way = new Vector3d();
        stuck.forEach((toy, ticks) -> {
            if (ticks >= STUCK_TICKS) {
                toy.wake();
                float pull = tuning.gravity * Math.min(SLURP_MOST, 1f + (ticks - STUCK_TICKS) / 20f);
                for (int i = 0; i < toy.parts(); i++) {
                    way.set(Machine.HOME_X, -0.5, Machine.HOME_Z).sub(toy.position(i, new Vector3d())).normalize(pull);
                    toy.accelerate(i, (float) way.x, (float) way.y, (float) way.z);
                }
            }
        });
    }

    /** How often the chute has begun to draw something in. */
    public int slurps() {
        return slurps;
    }

    /** What got out all the same is dropped in again from above. */
    private void keepInside() {
        Vector3d at = new Vector3d();
        for (ToyBody toy : toys) {
            // what is on its way down the chute is won, wherever its limbs flutter
            toy.position(0, at);
            int counts = Machine.overChute(at.x, at.z) && at.y < STUCK_BELOW ? 1 : toy.parts();
            for (int i = 0; i < counts; i++) {
                toy.position(i, at);
                boolean gone = !at.isFinite() || Math.abs(at.x) > Machine.HALF + 0.06 || Math.abs(at.z) > Machine.HALF + 0.06
                        || at.y > Machine.TOP + 0.06 || at.y < -0.06 && !Machine.overChute(at.x, at.z) || at.y < -1.0;
                if (gone) {
                    toy.place(new Vector3d(0.2, 1.0, -0.2), STRAIGHT);
                    escapes++;
                    break;
                }
            }
        }
    }

    /** How often something had to be put back. */
    public int escapes() {
        return escapes;
    }

    public PhysicsWorld world() {
        return world;
    }

    @Override
    public void close() {
        world.close();
    }
}
