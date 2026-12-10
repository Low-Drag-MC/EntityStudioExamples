package com.lowdragmc.esexamples.vehicle;

import com.lowdragmc.entitystudio.core.movement.SharedSettings;
import com.lowdragmc.entitystudio.core.movement.sweep.BoxList;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedBox;
import com.lowdragmc.entitystudio.core.movement.sweep.OrientedMover;
import com.lowdragmc.entitystudio.core.movement.sweep.SweepHit;
import com.lowdragmc.entitystudio.runtime.movement.base.MineBox3DObstacles;
import com.lowdragmc.esexamples.vehicle.sim.BlockBoxes;
import com.lowdragmc.esexamples.vehicle.sim.ControlInputs;
import com.lowdragmc.esexamples.vehicle.sim.RawInputs;
import com.lowdragmc.esexamples.vehicle.sim.RigidBody;
import com.lowdragmc.esexamples.vehicle.sim.VehicleAeroSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleArcadeSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleChassisSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleConfig;
import com.lowdragmc.esexamples.vehicle.sim.VehicleDifferentialSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleEngineSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleInputSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSimulation;
import com.lowdragmc.esexamples.vehicle.sim.VehicleSteeringSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleTransmissionSettings;
import com.lowdragmc.esexamples.vehicle.sim.VehicleWheelsSettings;
import com.lowdragmc.esexamples.vehicle.sim.WheelHit;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * What the driving mode may ask of the world for one car, and the car's working memory on this machine: the blocks
 * around it, gathered once a tick for the wheels' probes and the body's sweeps; the simulation, built from the car's
 * settings; and the scratch a tick needs.
 *
 * <p>A mode is handed no world (its executor moves the body and says what it hit, nothing more), and holds nothing but
 * its settings. The car's mover puts this on its blackboard before every simulated tick, replays included
 * ({@link VehicleMovementComponent#onPreSimulationTick}); the mode finds it there. A copy of the mover that runs
 * without it (a prediction of where the body is going) finds none, and its car holds still.
 *
 * <p>Nothing here outlives a tick as far as the simulation is concerned: the state the next tick reads is the mover's
 * own ({@link VehicleMoveBlock}), so a rollback needs nothing from this.
 *
 * @implNote Unreal's vehicle asks the physics scene directly from its simulation (the wheel traces of
 *     {@code UChaosVehicleSimulation}, the body's collision by the rigid body solver). The blocks are gathered once a
 *     tick, as Minecraft's own movement gathers them once a move, instead of asked of the level twelve times.
 */
public final class VehicleRuntime {

    /** Where the mover's blackboard holds it. */
    public static final String KEY = "es_examples:vehicle";

    /** Vanilla's ordinary ground, which a tyre's own grip is tuned for: friction 1. */
    private static final double ORDINARY_SLIPPERINESS = 0.6;

    @Nullable
    private Level level;

    @Nullable
    private Entity entity;

    // ---- the blocks, gathered for a tick: world-space boxes and each one's friction
    private double[] boxes = new double[7 * 64];
    private int boxCount;
    private double originX;
    private double originY;
    private double originZ;
    private final BlockBoxes blocks = this::collect;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    // ---- the car as its settings stand
    @Nullable
    private VehicleSimulation simulation;

    private final Object[] built = new Object[10];

    // ---- scratch for the mode, one car's
    final RigidBody body = new RigidBody();
    final RawInputs raw = new RawInputs();
    final ControlInputs control = new ControlInputs();
    final BoxList obstacles = new BoxList();
    final OrientedBox box = new OrientedBox();
    final OrientedMover.Result moved = new OrientedMover.Result();
    final SweepHit hit = new SweepHit();
    final WheelHit wheelHit = new WheelHit();
    final Vector3d gravity = new Vector3d();
    final Vector3d start = new Vector3d();
    final Vector3d stepStart = new Vector3d();
    final Vector3d com = new Vector3d();
    final Vector3d scratch = new Vector3d();
    final Quaterniond stepRotation = new Quaterniond();
    final Quaterniond fromAngles = new Quaterniond();
    final Quaternionf rotationF = new Quaternionf();
    final Vector3f angles = new Vector3f();
    final Vector3f delta = new Vector3f();

    /** For this tick, the body the car is and the level it is in. */
    public void bind(Level level, Entity entity) {
        this.level = level;
        this.entity = entity;
    }

    boolean bound() {
        return level != null && entity != null;
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the car

    /**
     * The simulation of the car {@code settings} describe: built again when one of its bundles is another object
     * (a modifier's copy, a reload), otherwise, when {@code refresh}, refreshed, since an Inspector edits the bundles
     * in place. The mode refreshes it every tick; a read takes it as the last tick left it.
     */
    VehicleSimulation simulation(SharedSettings settings, boolean refresh) {
        VehicleChassisSettings chassis = orDefault(settings.get(VehicleChassisSettings.TYPE), Defaults.CHASSIS);
        VehicleEngineSettings engine = orDefault(settings.get(VehicleEngineSettings.TYPE), Defaults.ENGINE);
        VehicleTransmissionSettings transmission =
                orDefault(settings.get(VehicleTransmissionSettings.TYPE), Defaults.TRANSMISSION);
        VehicleDifferentialSettings differential =
                orDefault(settings.get(VehicleDifferentialSettings.TYPE), Defaults.DIFFERENTIAL);
        VehicleSteeringSettings steering = orDefault(settings.get(VehicleSteeringSettings.TYPE), Defaults.STEERING);
        VehicleArcadeSettings arcade = orDefault(settings.get(VehicleArcadeSettings.TYPE), Defaults.ARCADE);
        VehicleAeroSettings aero = orDefault(settings.get(VehicleAeroSettings.TYPE), Defaults.AERO);
        VehicleInputSettings input = orDefault(settings.get(VehicleInputSettings.TYPE), Defaults.INPUT);
        VehicleWheelsSettings wheels = orDefault(settings.get(VehicleWheelsSettings.TYPE), Defaults.WHEELS);
        Object[] now = {
            chassis, engine, transmission, differential, steering, arcade, aero, input, wheels, wheels.wheels
        };
        if (simulation == null || !sameObjects(now, built)) {
            System.arraycopy(now, 0, built, 0, built.length);
            simulation = new VehicleSimulation(new VehicleConfig(
                    chassis, engine, transmission, differential, steering, arcade, aero, input, wheels.wheels));
        } else if (refresh) {
            simulation.refresh();
        }
        return simulation;
    }

    private static <T> T orDefault(@Nullable T found, T fallback) {
        return found != null ? found : fallback;
    }

    private static boolean sameObjects(Object[] a, Object[] b) {
        for (int i = 0; i < a.length; i++) {
            if (a[i] != b[i]) {
                return false;
            }
        }
        return true;
    }

    /** What a mover that lacks a bundle reads in its place: the defaults, never edited. */
    private static final class Defaults {
        static final VehicleChassisSettings CHASSIS = new VehicleChassisSettings();
        static final VehicleEngineSettings ENGINE = new VehicleEngineSettings();
        static final VehicleTransmissionSettings TRANSMISSION = new VehicleTransmissionSettings();
        static final VehicleDifferentialSettings DIFFERENTIAL = new VehicleDifferentialSettings();
        static final VehicleSteeringSettings STEERING = new VehicleSteeringSettings();
        static final VehicleArcadeSettings ARCADE = new VehicleArcadeSettings();
        static final VehicleAeroSettings AERO = new VehicleAeroSettings();
        static final VehicleInputSettings INPUT = new VehicleInputSettings();
        static final VehicleWheelsSettings WHEELS = new VehicleWheelsSettings();
    }

    // ---------------------------------------------------------------------------------------------------------------
    // the world

    /**
     * Gathers what is solid in the box around {@code (x, y, z)} out to {@code reach}: block collision shapes as the
     * car's body sees them, each with its friction, and the shapes of the entities a body may stand on. Then lays the
     * same out for the body's sweeps, relative to that point, with the world border and the rigid bodies.
     */
    void gather(double x, double y, double z, double reach) {
        boxCount = 0;
        obstacles.clear();
        originX = x;
        originY = y;
        originZ = z;
        Level level = this.level;
        Entity entity = this.entity;
        if (level == null || entity == null) {
            return;
        }
        double minX = x - reach;
        double minY = y - reach;
        double minZ = z - reach;
        double maxX = x + reach;
        double maxY = y + reach;
        double maxZ = z + reach;
        CollisionContext context = CollisionContext.of(entity);
        // a block's shape may reach out of its cell (a fence is a block and a half tall), so one cell more each way
        int x0 = Mth.floor(minX) - 1;
        int y0 = Math.max(Mth.floor(minY) - 1, level.getMinBuildHeight());
        int z0 = Mth.floor(minZ) - 1;
        int x1 = Mth.floor(maxX) + 1;
        int y1 = Math.min(Mth.floor(maxY) + 1, level.getMaxBuildHeight() - 1);
        int z1 = Mth.floor(maxZ) + 1;
        for (int bx = x0; bx <= x1; bx++) {
            for (int bz = z0; bz <= z1; bz++) {
                // as vanilla's own collisions ask: a chunk not loaded is not loaded for this
                BlockGetter chunk = level.getChunkForCollisions(bx >> 4, bz >> 4);
                if (chunk == null) {
                    continue;
                }
                for (int by = y0; by <= y1; by++) {
                    cursor.set(bx, by, bz);
                    BlockState state = chunk.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }
                    VoxelShape shape = state.getCollisionShape(level, cursor, context);
                    if (shape.isEmpty()) {
                        continue;
                    }
                    double friction = frictionOf(state.getFriction(level, cursor, entity));
                    double ox = bx;
                    double oy = by;
                    double oz = bz;
                    shape.forAllBoxes((a, b, c, d, e, f) -> add(a + ox, b + oy, c + oz, d + ox, e + oy, f + oz,
                            friction));
                }
            }
        }
        AABB region = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        for (VoxelShape shape : level.getEntityCollisions(entity, region)) {
            shape.forAllBoxes((a, b, c, d, e, f) -> add(a, b, c, d, e, f, 1.0));
        }

        for (int i = 0; i < boxCount; i++) {
            int at = i * 7;
            obstacles.add(boxes[at] - x, boxes[at + 1] - y, boxes[at + 2] - z, boxes[at + 3] - x, boxes[at + 4] - y,
                    boxes[at + 5] - z);
        }
        WorldBorder border = level.getWorldBorder();
        if (border.isInsideCloseToBorder(entity, region)) {
            border.getCollisionShape().forAllBoxes((a, b, c, d, e, f) ->
                    obstacles.add(a - x, b - y, c - z, d - x, e - y, f - z));
        }
        obstacles.setExtra(MineBox3DObstacles.at(level, x, y, z, null, entity));
    }

    /** Done with this tick's sweeps: the rigid bodies' source holds the level only while a move is under way. */
    void releaseObstacles() {
        obstacles.setExtra(null);
        MineBox3DObstacles.release();
    }

    /** Where the body's sweeps measure from: the point {@link #gather} gathered around. */
    double originX() {
        return originX;
    }

    double originY() {
        return originY;
    }

    double originZ() {
        return originZ;
    }

    /** The gathered blocks, for the wheels' probes. */
    BlockBoxes blocks() {
        return blocks;
    }

    private void collect(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            BlockBoxes.Visitor visitor) {
        double[] b = boxes;
        for (int i = 0; i < boxCount; i++) {
            int at = i * 7;
            if (b[at] <= maxX && b[at + 3] >= minX && b[at + 1] <= maxY && b[at + 4] >= minY && b[at + 2] <= maxZ
                    && b[at + 5] >= minZ) {
                visitor.box(b[at], b[at + 1], b[at + 2], b[at + 3], b[at + 4], b[at + 5], b[at + 6]);
            }
        }
    }

    private void add(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double friction) {
        if ((boxCount + 1) * 7 > boxes.length) {
            boxes = Arrays.copyOf(boxes, boxes.length * 2);
        }
        int at = boxCount * 7;
        boxes[at] = minX;
        boxes[at + 1] = minY;
        boxes[at + 2] = minZ;
        boxes[at + 3] = maxX;
        boxes[at + 4] = maxY;
        boxes[at + 5] = maxZ;
        boxes[at + 6] = friction;
        boxCount++;
    }

    /**
     * A block's slipperiness (vanilla's: 0.6 ordinary ground, 0.98 ice) as the tyre's friction multiplier: 1 on
     * ordinary ground, in proportion to the grip vanilla's own movement keeps on anything else, so ice holds a car as
     * badly as it holds a player.
     */
    static double frictionOf(float slipperiness) {
        return Mth.clamp((1.0 - slipperiness) / (1.0 - ORDINARY_SLIPPERINESS), 0.0, 2.0);
    }
}
