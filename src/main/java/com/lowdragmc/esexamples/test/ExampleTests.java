package com.lowdragmc.esexamples.test;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityTicker;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.prefab.Prefabs;
import com.lowdragmc.esexamples.ESExamples;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * What this mod's GameTests share: assertions, a floor, a pig that stays put, and a body made of a prefab built in
 * code — the way any mod would give an entity a body: a prefab registered by name ({@link Prefabs}) worn as the
 * entity's body.
 */
public final class ExampleTests {

    private static final AtomicInteger NEXT = new AtomicInteger();
    private static final long LOADS_WITHIN = 10_000;

    private ExampleTests() {}

    public static void assertEq(GameTestHelper helper, String label, @Nullable Object expected, @Nullable Object actual) {
        if (!Objects.equals(expected, actual)) {
            helper.fail(label + ": expected " + expected + ", got " + actual);
        }
    }

    /** Negated, so a NaN fails rather than passes. */
    public static void assertEq(GameTestHelper helper, String label, double expected, double actual, double epsilon) {
        if (!(Math.abs(expected - actual) <= epsilon)) {
            helper.fail(label + ": expected " + expected + " (±" + epsilon + "), got " + actual);
        }
    }

    public static void assertTrue(GameTestHelper helper, String label, boolean condition) {
        if (!condition) {
            helper.fail(label + ": expected true");
        }
    }

    /**
     * Loads the chunks about the test, so that what it puts beside its corner goes on from the first tick. By itself the game
     * loads only the one the corner is in. It lets all of them go when the batch is over.
     */
    public static void load(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(helper.absolutePos(BlockPos.ZERO)), 1).toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        awaitTicking(helper, chunks);
    }

    /** Waits, within this very tick, until what stands in {@code forced} chunks goes on: on a busy machine that may take seconds. */
    public static void awaitTicking(GameTestHelper helper, Collection<ChunkPos> forced) {
        ServerLevel level = helper.getLevel();
        long until = Util.getMillis() + LOADS_WITHIN;
        while (!ticking(level, forced)) {
            assertTrue(helper, "the chunks about the test are loaded", Util.getMillis() < until);
            if (!level.getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
    }

    /** Stone under the test's corner, as far as its bodies travel. */
    public static void buildFloor(GameTestHelper helper, int sizeX, int sizeZ) {
        for (int x = -1; x <= sizeX; x++) {
            for (int z = -1; z <= sizeZ; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /**
     * Has {@code forced} chunks tick what stands in them from the start: a forced chunk does only once those two out
     * from it are loaded, which on a busy machine a new world's worker threads take hundreds of a test's ticks over.
     */
    public static void loadAround(ServerLevel level, Collection<ChunkPos> forced) {
        Set<ChunkPos> around = new HashSet<>();
        for (ChunkPos each : forced) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    around.add(new ChunkPos(each.x + x, each.z + z));
                }
            }
        }
        around.forEach(each -> level.getChunk(each.x, each.z));
    }

    /** Whether each of {@code chunks} ticks what stands in it. */
    public static boolean ticking(ServerLevel level, Collection<ChunkPos> chunks) {
        return chunks.stream().allMatch(each -> level.isPositionEntityTicking(each.getWorldPosition()));
    }

    /** A pig with nothing to do, so it stays where a test puts it and vanilla's physics still run on it. */
    public static Pig pig(GameTestHelper helper, BlockPos at) {
        if (helper.getBlockState(at.below()).isAir()) {
            helper.setBlock(at.below(), Blocks.STONE);
        }
        Pig pig = helper.spawn(EntityType.PIG, at);
        pig.goalSelector.removeAllGoals(goal -> true);
        return pig;
    }

    /**
     * Gives {@code entity} the prefab {@code build} makes as its body, built at once rather than on its next tick. It
     * goes as the test ends: left behind, a car stands, or is still driving, in the ground of the tests after it.
     *
     * @return the body's tree, or null if it did not build
     */
    @Nullable
    public static PrefabInstance giveBody(GameTestHelper helper, Entity entity, Supplier<ESObject> build) {
        helper.testInfo.addListener(new Leaves(entity));
        ResourceLocation id =
                ResourceLocation.fromNamespaceAndPath(ESExamples.MOD_ID, "test/body_" + NEXT.incrementAndGet());
        Prefabs.register(id, build);
        IESEntity.of(entity).addESMount(new ESMount(ESMount.BODY, id, ESMountFlags.CONTROL_ONLY));
        ESLevelRuntime.tick(entity);
        return ESEntityRuntime.instance(entity, ESMount.BODY);
    }

    /**
     * A player who leaves the server as the test ends. Left behind, they have the game take away the monsters of a later
     * test that stand too far from them.
     */
    public static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.testInfo.addListener(new Leaves(player));
        return player;
    }

    /** Takes {@code body} away as the test is over. */
    private record Leaves(Entity body) implements GameTestListener {
        @Override
        public void testStructureLoaded(GameTestInfo test) {}

        @Override
        public void testPassed(GameTestInfo test, GameTestRunner runner) {
            leave();
        }

        @Override
        public void testFailed(GameTestInfo test, GameTestRunner runner) {
            leave();
        }

        @Override
        public void testAddedForRerun(GameTestInfo test, GameTestInfo again, GameTestRunner runner) {}

        private void leave() {
            if (body instanceof ServerPlayer player) {
                player.getServer().getPlayerList().remove(player);
            } else {
                body.discard();
            }
        }
    }

    /** One tick of an entity and of the prefabs on it, as the level runs them: the entity, then its trees. */
    public static void tick(Entity entity) {
        entity.tick();
        ESEntityTicker.tickTrees(entity);
    }
}
