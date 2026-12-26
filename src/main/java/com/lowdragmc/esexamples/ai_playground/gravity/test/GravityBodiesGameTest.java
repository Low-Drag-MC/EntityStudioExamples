package com.lowdragmc.esexamples.ai_playground.gravity.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.awaitTicking;

import com.lowdragmc.entitystudio.core.collision.CollisionProfiles;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.physics.RigidBodyComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.Prefabs;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** What the game stands on: bodies in a room made of a prefab's colliders, falling to whichever of its sides is down. */
@GameTestHolder(ESExamples.MOD_ID)
public final class GravityBodiesGameTest {

    private static final String BATCH = "gravity_bodies";
    private static final AtomicInteger NEXT = new AtomicInteger();

    private static final List<StudioEntity> BODIES = new ArrayList<>();
    private static final List<ChunkPos> KEPT = new ArrayList<>();

    private GravityBodiesGameTest() {}

    @AfterBatch(batch = BATCH)
    public static void clear(ServerLevel level) {
        BODIES.forEach(StudioEntity::discard);
        BODIES.clear();
        KEPT.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, false));
        KEPT.clear();
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aWalkerStandsOnEverySide(GameTestHelper helper) {
        Vec3 origin = room(helper, 0);
        StudioEntity body = spawn(helper, origin.add(3, 0.1, 3), () -> {
            ESObject root = new ESObject("walker");
            root.addComponent(new CharacterMovementComponent());
            return root;
        });
        GameTestSequence sequence = helper.startSequence().thenIdle(20);
        for (Side side : new Side[] {
            Side.CEILING, Side.EAST, Side.WEST, Side.NORTH, Side.CEILING, Side.SOUTH, Side.FLOOR
        }) {
            sequence.thenExecute(() -> {
                MovementComponent mover = ESEntityRuntime.drivingMover(body);
                assertTrue(helper, "a mover", mover != null);
                mover.setGravityOverride(true, new Vector3f(side.down()).mul(32f));
            });
            for (int i = 0; i < 80; i++) {
                sequence.thenExecuteAfter(1, () -> assertTrue(
                        helper, "in the room on its way to " + side + ", at " + at(body, origin),
                        Room.contains(at(body, origin), -0.05)));
            }
            sequence.thenExecute(() -> {
                assertEq(helper, "its feet on " + side + ", at " + at(body, origin), 0, Room.over(side, at(body, origin)), 0.01);
                assertTrue(helper, "standing", body.onGround());
                Vec3 eyes = body.getEyePosition().subtract(body.position()).normalize();
                assertEq(helper, "upright on it", 1, -eyes.dot(new Vec3(new Vector3f(side.down()))), 1e-3);
            });
        }
        sequence.thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 900, batch = BATCH)
    @PrefixGameTestTemplate(false)
    public static void aCrateFallsToEverySide(GameTestHelper helper) {
        Vec3 origin = room(helper, 1);
        StudioEntity body = spawn(helper, origin.add(-3, 2, -8), () -> {
            ESObject root = new ESObject("crate");
            root.addComponent(ColliderComponent.withProfile(CollisionProfiles.PHYSICS_ACTOR, EsShape.box(0.5f, 0.5f, 0.5f), false));
            RigidBodyComponent rigid = root.addComponent(new RigidBodyComponent());
            rigid.setMassOverrideInKg(40, true);
            rigid.setEnableGravity(false);
            return root;
        });
        Side[] down = {Side.FLOOR};
        helper.onEachTick(() -> {
            RigidBodyComponent rigid = ESEntityRuntime.find(body, RigidBodyComponent.class);
            if (rigid != null) {
                rigid.addForce(new Vector3f(down[0].down()).mul(32f), true);
            }
        });
        GameTestSequence sequence = helper.startSequence().thenIdle(40);
        for (Side side : Side.values()) {
            sequence.thenExecute(() -> down[0] = side)
                    .thenIdle(80)
                    .thenExecute(() -> assertEq(
                            helper, "resting on " + side + ", at " + at(body, origin), 0.5, Room.over(side, at(body, origin)), 0.6));
        }
        sequence.thenSucceed();
    }

    private static Vector3d at(StudioEntity body, Vec3 origin) {
        return new Vector3d(body.getX() - origin.x, body.getY() - origin.y, body.getZ() - origin.z);
    }

    /** A room of solids alone, high over the test and beside the other tests' rooms. */
    private static Vec3 room(GameTestHelper helper, int index) {
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        Vec3 origin = new Vec3(corner.getX() + 0.5, 120, corner.getZ() + 0.5 + 48 * index);
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                ChunkPos chunk = new ChunkPos(BlockPos.containing(origin.add(16 * x, 0, 16 * z)));
                if (helper.getLevel().setChunkForced(chunk.x, chunk.z, true)) {
                    KEPT.add(chunk);
                }
            }
        }
        awaitTicking(helper, KEPT);
        spawn(helper, origin, () -> {
            ESObject root = new ESObject("room");
            float w = Room.WALL / 2;
            float half = Room.HALF + Room.WALL;
            for (int s : new int[] {-1, 1}) {
                solid(root, new Vector3f(0, Room.HEIGHT / 2 + s * (Room.HEIGHT / 2 + w), 0), new Vector3f(half, w, half));
                solid(root, new Vector3f(s * (Room.HALF + w), Room.HEIGHT / 2, 0), new Vector3f(w, Room.HEIGHT / 2, half));
                solid(root, new Vector3f(0, Room.HEIGHT / 2, s * (Room.HALF + w)), new Vector3f(half, Room.HEIGHT / 2, w));
            }
            return root;
        });
        return origin;
    }

    private static void solid(ESObject on, Vector3f middle, Vector3f half) {
        ColliderComponent solid = ColliderComponent.solid(EsShape.box(half.x, half.y, half.z));
        solid.offset().set(middle);
        on.addComponent(solid);
    }

    private static StudioEntity spawn(GameTestHelper helper, Vec3 at, Supplier<ESObject> build) {
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(ESExamples.MOD_ID, "test/gravity_" + NEXT.incrementAndGet());
        Prefabs.register(id, build);
        StudioEntity body = StudioEntities.spawn(
                helper.getLevel(), id, at, new Quaternionf(), StudioEntities.Options.DEFAULT, null);
        assertTrue(helper, "a body", body != null);
        BODIES.add(body);
        return body;
    }
}
