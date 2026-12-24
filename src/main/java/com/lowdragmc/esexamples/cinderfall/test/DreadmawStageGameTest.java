package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.brain;
import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.canBeFought;
import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.lies;
import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.player;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.combat.BossBarComponent;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.scene.ScenePlacement;
import com.lowdragmc.entitystudio.runtime.scene.ScenePlacing;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePayloads;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.CinderfallExample;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.DragonEntrance;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.LairComponent;
import com.lowdragmc.esexamples.cinderfall.dev.DragonStage;
import com.lowdragmc.esexamples.test.ExampleTests;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

/**
 * The dragon in its arena, the scene as it is put into a world: the first who comes in is met by its entrance, once; left,
 * it flies back up to its perch; whoever comes next it springs up for; and it fights inside the arena's walls.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class DreadmawStageGameTest {

    private DreadmawStageGameTest() {}

    /** So far over the test's area the arena's floor is: its lava is under it. */
    private static final int UP = 40;

    /** The lake's surface from the floor's. */
    private static final double LAKE = -9;

    /** The corner of the scene's box from the middle of its floor. */
    private static final BlockPos CORNER = new BlockPos(-82, -14, -86);

    /** The scene in the test's world, and who comes into it. */
    record Stage(ServerLevel level, StudioLivingEntity dragon, ServerPlayer player, Vec3 middle, float yaw) {

        /** So far ahead of the middle, the way the dragon faces at home, and to its right. */
        Vec3 at(double ahead, double right, double up) {
            Vec3 forward = Vec3.directionFromRotation(0f, yaw);
            return middle.add(forward.scale(ahead)).add(-forward.z * right, up, forward.x * right);
        }

        /** Whether their client was told of the entrance as of a view to take, not only of something to see. */
        boolean isTheirView() {
            EmbeddedChannel channel = (EmbeddedChannel) player.connection.getConnection().channel();
            return channel.outboundMessages().stream()
                    .anyMatch(sent -> sent instanceof ClientboundCustomPayloadPacket packet
                            && packet.payload() instanceof SequencePayloads.Start start
                            && start.ref().equals(DragonEntrance.SEQUENCE)
                            && start.viewer());
        }

        void put(double ahead, double right) {
            Vec3 at = at(ahead, right, 0.02);
            player.moveTo(at.x, at.y, at.z, yaw + 180f, 0f);
        }

        Vec3 off() {
            return dragon.position().subtract(middle);
        }

        List<String> states() {
            return brain(dragon).getActiveStateNames();
        }

        LairComponent lair() {
            return ESEntityRuntime.find(dragon, LairComponent.class);
        }

        boolean isUp() {
            return ESEntityRuntime.find(dragon, CharacterMovementComponent.class).isFlying();
        }

        String told() {
            Vec3 off = off();
            return String.format(Locale.ROOT, " at %.1f %.1f %.1f, %s", off.x, off.y, off.z, states());
        }
    }

    @FunctionalInterface
    interface Each {
        boolean test(Stage stage, int tick);
    }

    /**
     * The whole of a visit: asleep on its perch; its entrance, to its end in the middle of the floor; the fight; home again
     * through the air; and for whoever comes back no entrance, only itself, off its perch.
     */
    @GameTest(template = "empty", batch = "dreadmaw_stage", timeoutTicks = 4000)
    @PrefixGameTestTemplate(false)
    public static void whoComesFirstIsMetByItsEntrance(GameTestHelper helper) {
        int[] part = {0, 0};
        double[] most = {0, 0};
        int[] ended = {-1};
        onStage(helper, Rotation.CLOCKWISE_90, (stage, t) -> {
            int now = t - part[1];
            String at = " (part " + part[0] + ", tick " + now + ")" + stage.told();
            stage.player.setHealth(stage.player.getMaxHealth());
            List<SequencePlayer> playing = Sequences.playing(stage.level);
            most[0] = Math.max(most[0], stage.off().y);
            most[1] = Math.max(most[1], stage.off().horizontalDistance());
            switch (part[0]) {
                case 0 -> {
                    if (now == 0) {
                        stage.put(20, 0);
                    }
                    if (now < 40) {
                        return false;
                    }
                    assertTrue(helper, "⭐ asleep, somebody in creative before it" + at, lies(stage.dragon));
                    assertTrue(helper, "⭐ up on its perch" + at, stage.off().y > 23 && stage.off().y < 24);
                    assertTrue(helper, "⭐ its ground the scene's, not the prefab's: " + stage.lair().roamRadius()
                            + ", " + stage.lair().centre(), stage.lair().roamRadius() < 20
                            && stage.lair().centre().distanceTo(stage.middle) < 0.05);
                    assertEq(helper, "its entrance to come", DragonEntrance.SEQUENCE, stage.lair().entrance());
                    stage.put(26, 0);
                    canBeFought(stage.player);
                }
                case 1 -> {
                    if (now < 20) {
                        assertTrue(helper, "⭐ before the gate they do not wake it" + at, lies(stage.dragon));
                        return false;
                    }
                    stage.put(23, 0);
                }
                case 2 -> {
                    if (playing.isEmpty()) {
                        assertTrue(helper, "⭐ inside, its entrance" + at, now < 10);
                        return false;
                    }
                    assertEq(helper, "⭐ it has none left", "", stage.lair().entrance());
                    playing.getFirst().onFinished(whole -> ended[0] = whole ? 1 : 0);
                }
                case 3 -> {
                    if (now == 5) {
                        assertTrue(helper, "⭐ they see it through its cameras", stage.isTheirView());
                    }
                    if (now == 60) {
                        float health = stage.dragon.getHealth();
                        stage.dragon.hurt(stage.level.damageSources().playerAttack(stage.player), 50f);
                        assertEq(helper, "⭐ nothing hurts it meanwhile", health, stage.dragon.getHealth(), 1e-3f);
                        AbilitySystemComponent system = AbilitySystems.of(stage.dragon);
                        DreadmawSignatureGameTest.wear(system, 2 * DragonMoves.POISE);
                        assertTrue(helper, "⭐ nor breaks its poise",
                                !system.hasTag(EsGameplayTags.STATE_POISE_BROKEN));
                    }
                    if (!playing.isEmpty()) {
                        assertTrue(helper, "over inside 21 seconds" + at, now < 420);
                        return false;
                    }
                    ESExamples.LOGGER.info("[dreadmaw] its entrance: {} ticks, {} high, {} out at most, ends{}", now,
                            most[0], most[1], at);
                    assertEq(helper, "⭐ played to its end", 1, ended[0]);
                    assertTrue(helper, "⭐ round over the arena: " + most[0], most[0] > 30);
                    assertTrue(helper, "⭐ down in the middle of the floor" + at, stage.off().length() < 0.6);
                    assertEq(helper, "⭐ facing them", 0, Mth.wrapDegrees(stage.dragon.yBodyRot - stage.yaw), 4);
                }
                case 4 -> {
                    if (now < 100) {
                        return false;
                    }
                    assertTrue(helper, "⭐ then it fights them" + at, stage.states().contains("Fight"));
                    assertTrue(helper, "⭐ its bar up", ESEntityRuntime.find(stage.dragon, BossBarComponent.class)
                            .isVisible());
                    stage.put(48, 0);
                }
                case 5 -> {
                    if (!lies(stage.dragon) || now < 40) {
                        assertTrue(helper, "⭐ left alone, home inside 40 seconds" + at, now < 800);
                        return false;
                    }
                    double off = stage.dragon.position().distanceTo(stage.lair().home());
                    ESExamples.LOGGER.info("[dreadmaw] back on its perch after {} ticks, {} off", now, off);
                    assertTrue(helper, "⭐ on its perch" + at, off < 0.6);
                    assertEq(helper, "⭐ the way it lay", 0, Mth.wrapDegrees(stage.dragon.yBodyRot - stage.yaw), 6);
                }
                case 6 -> {
                    if (now < 60) {
                        return false;
                    }
                    stage.put(22, 3);
                }
                case 7 -> {
                    assertTrue(helper, "⭐ no entrance a second time" + at, playing.isEmpty());
                    if (!stage.states().contains("Spring Up")) {
                        assertTrue(helper, "⭐ off its perch for them" + at, now < 10);
                        return false;
                    }
                }
                default -> {
                    assertTrue(helper, "no entrance a second time" + at, playing.isEmpty());
                    if (stage.isUp() || stage.off().y > 0.1) {
                        assertTrue(helper, "⭐ down to them inside 25 seconds" + at, now < 500);
                        return false;
                    }
                    ESExamples.LOGGER.info("[dreadmaw] from its perch onto the floor in {} ticks", now);
                    return true;
                }
            }
            part[0]++;
            part[1] = t;
            return false;
        });
    }

    /** A hundred seconds of a fight all over the floor: it stays inside the walls, and has all of its ways there. */
    @GameTest(template = "empty", batch = "dreadmaw_arena_fight", timeoutTicks = 6000)
    @PrefixGameTestTemplate(false)
    public static void itFightsInsideItsArena(GameTestHelper helper) {
        Map<String, Integer> spent = new TreeMap<>();
        double[] most = {0, 0};
        float[] took = {0};
        int[] still = {0};
        Vec3[] last = {Vec3.ZERO};
        onStage(helper, Rotation.NONE, (stage, t) -> {
            if (t == 0) {
                stage.lair().enter();
                canBeFought(stage.player);
            }
            took[0] += stage.player.getMaxHealth() - stage.player.getHealth();
            stage.player.setHealth(stage.player.getMaxHealth());
            double round = t * 0.009;
            double far = 12 + 9 * Math.sin(t * 0.0083);
            stage.put(far * Math.cos(round), far * Math.sin(round));
            List<String> states = stage.states();
            if (states.size() > 2) {
                spent.merge(states.get(2), 1, Integer::sum);
            }
            Vec3 off = stage.off();
            boolean flies = states.contains("Soar") || states.contains("Come Round") || states.contains("Fire Run");
            still[0] = flies && off.distanceTo(last[0]) < 0.1 ? still[0] + 1 : 0;
            last[0] = off;
            if (!states.contains("Asleep")) {
                most[0] = Math.max(most[0], stage.isUp() && off.y < 18 ? off.horizontalDistance() : 0);
                most[1] = Math.max(most[1], off.horizontalDistance());
            }
            assertTrue(helper, "⭐ in its flight nothing holds it up" + stage.told(), still[0] < 15);
            // taking off it may go out over the gate, before it turns back in
            assertTrue(helper, "⭐ it stays in the arena" + stage.told(),
                    off.y > -1 && off.horizontalDistance() < (stage.isUp() ? 38 : 27));
            boolean all = DreadmawTacticsGameTest.WAYS.stream().allMatch(way -> spent.getOrDefault(way, 0) > 80);
            if (t < 2000 || !all && t < 5000) {
                return false;
            }
            ESExamples.LOGGER.info("[dreadmaw] in {} s of its arena: ticks {}, dealt {}, {} out in the air, {} at all",
                    t / 20, spent, took[0], most[0], most[1]);
            assertTrue(helper, "⭐ some of each of its ways: " + spent, all);
            assertTrue(helper, "⭐ it hurts them: " + took[0], took[0] > 40);
            return true;
        });
    }

    /** Killed in the middle of its entrance, with what nothing is safe from: the sequence is over, and it dies its death. */
    @GameTest(template = "empty", batch = "dreadmaw_entrance_cut", timeoutTicks = 1000)
    @PrefixGameTestTemplate(false)
    public static void killedInItsEntranceItDies(GameTestHelper helper) {
        int[] at = {-1};
        onStage(helper, Rotation.NONE, (stage, t) -> {
            if (t == 5) {
                stage.put(23, 0);
                canBeFought(stage.player);
            }
            if (at[0] < 0) {
                assertTrue(helper, "its entrance inside 20 seconds" + stage.told(), t < 400);
                if (stage.off().y > 30) {
                    stage.dragon.hurt(stage.level.damageSources().genericKill(), Float.MAX_VALUE);
                    at[0] = t;
                }
                return false;
            }
            if (t == at[0] + 3) {
                assertTrue(helper, "⭐ the sequence is over", Sequences.playing(stage.level).isEmpty());
            }
            if (t > at[0] + 1 && !stage.dragon.isRemoved()) {
                List<String> plays = DreadmawGameTest.playing(stage.dragon);
                assertTrue(helper, "⭐ its death plays, nothing over it: " + plays,
                        plays.contains("dreadmaw_death") && !plays.contains("dreadmaw_entrance"));
            }
            assertTrue(helper, "⭐ gone inside 12 seconds", t < at[0] + 240);
            return stage.dragon.isRemoved();
        });
    }

    /**
     * Its world saved and come back with somebody there, it on its perch and then down on the floor: it knows its ground,
     * and that it has made its entrance, from the first.
     */
    @GameTest(template = "empty", batch = "dreadmaw_entrance_saved", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void itsEntranceIsMadeForGood(GameTestHelper helper) {
        StudioLivingEntity[] now = {null};
        onStage(helper, Rotation.NONE, (stage, t) -> {
            if (t < 10) {
                return false;
            }
            if (t == 10 || t == 110) {
                if (t == 10) {
                    now[0] = stage.dragon;
                    stage.lair().enter();
                    stage.put(20, 0);
                    canBeFought(stage.player);
                } else {
                    now[0].moveTo(stage.middle.x, stage.middle.y, stage.middle.z, stage.yaw, 0f);
                }
                CompoundTag tag = new CompoundTag();
                assertTrue(helper, "it is saved", now[0].save(tag));
                now[0].discard();
                now[0] = (StudioLivingEntity) EntityType.loadEntityRecursive(tag, stage.level, loaded -> loaded);
                stage.level.addFreshEntity(now[0]);
                return false;
            }
            stage.player.setHealth(stage.player.getMaxHealth());
            int since = t < 110 ? t - 10 : t - 110;
            String when = " " + since + " ticks after it came back";
            assertTrue(helper, "⭐ no entrance again" + when, Sequences.playing(stage.level).isEmpty());
            if (since == 10) {
                LairComponent lair = ESEntityRuntime.find(now[0], LairComponent.class);
                assertEq(helper, "⭐ none to make" + when, "", lair.entrance());
                assertTrue(helper, "⭐ its ground still the scene's: " + lair.roamRadius() + ", " + lair.centre(),
                        lair.roamRadius() < 20 && lair.centre().distanceTo(stage.middle) < 0.05);
                assertTrue(helper, "⭐ it fights them" + when, lair.target() == stage.player);
            }
            if (t < 170) {
                return false;
            }
            now[0].discard();
            return true;
        });
    }

    /** Woken by a beast, with nobody there to see it: its entrance is kept for whoever comes. */
    @GameTest(template = "empty", batch = "dreadmaw_entrance_kept", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void itKeepsItsEntranceForSomebody(GameTestHelper helper) {
        Entity[] beast = {null};
        onStage(helper, Rotation.NONE, (stage, t) -> {
            if (t < 10) {
                return false;
            }
            if (t == 10) {
                Vec3 at = stage.at(10, 0, 0.02);
                Entity golem = EntityType.IRON_GOLEM.create(stage.level);
                golem.moveTo(at.x, at.y, at.z);
                stage.level.addFreshEntity(golem);
                beast[0] = golem;
                stage.dragon.hurt(stage.level.damageSources().mobAttack((LivingEntity) golem), 5f);
                return false;
            }
            if (!stage.states().contains("Spring Up")) {
                assertTrue(helper, "⭐ off its perch for it" + stage.told(), t < 30);
                return false;
            }
            assertTrue(helper, "⭐ no entrance for nobody", Sequences.playing(stage.level).isEmpty());
            assertEq(helper, "⭐ it still has it", DragonEntrance.SEQUENCE, stage.lair().entrance());
            beast[0].discard();
            return true;
        });
    }

    /**
     * Puts the scene over the test's area, then runs {@code each} once a tick from its dragon's first until it says it is
     * done, and takes it all away again, a failed assertion too.
     */
    /**
     * Off the floor and down on the lake one burns as in lava, jumping up and down on it as well; not on a block laid
     * over it, nor on the floor.
     */
    @GameTest(template = "empty", batch = "dreadmaw_stage_lava", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theLakeBurns(GameTestHelper helper) {
        Villager[] on = new Villager[4];
        BlockPos[] laid = {null};
        onStage(helper, Rotation.NONE, (stage, t) -> {
            if (t == 1) {
                on[0] = stands(stage, stage.at(0, 33, LAKE + 0.05));
                on[1] = stands(stage, stage.at(0, -33, LAKE + 0.9));
                on[1].setNoGravity(true);
                laid[0] = BlockPos.containing(stage.at(10, 33, LAKE + 0.5));
                stage.level.setBlockAndUpdate(laid[0], Blocks.STONE.defaultBlockState());
                on[2] = stands(stage, Vec3.atBottomCenterOf(laid[0].above()));
                on[3] = stands(stage, stage.at(0, 8, 0.05));
            }
            if (t < 25) {
                return false;
            }
            stage.level.setBlockAndUpdate(laid[0], Blocks.AIR.defaultBlockState());
            assertTrue(helper, "⭐ who stands on it burns: " + on[0].getHealth(),
                    on[0].getHealth() <= on[0].getMaxHealth() - 8 && on[0].isOnFire());
            assertTrue(helper, "⭐ and who is just over it: " + on[1].getHealth(),
                    on[1].getHealth() <= on[1].getMaxHealth() - 8 && on[1].isOnFire());
            assertTrue(helper, "⭐ not who stands on a block over it: " + on[2].getHealth() + " at " + on[2].position(),
                    on[2].getHealth() == on[2].getMaxHealth() && !on[2].isOnFire());
            assertTrue(helper, "⭐ nor on the floor", on[3].getHealth() == on[3].getMaxHealth() && !on[3].isOnFire());
            List.of(on).forEach(Entity::discard);
            return true;
        });
    }

    private static Villager stands(Stage stage, Vec3 at) {
        Villager body = EntityType.VILLAGER.create(stage.level);
        body.moveTo(at.x, at.y, at.z);
        body.setNoAi(true);
        stage.level.addFreshEntity(body);
        return body;
    }

    static void onStage(GameTestHelper helper, Rotation rotation, Each each) {
        CinderfallTypes.register();
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(2, UP, 2));
        List<ChunkPos> kept = new ArrayList<>();
        for (int x = -96; x <= 96; x += 16) {
            for (int z = -96; z <= 96; z += 16) {
                ChunkPos at = new ChunkPos(middle.offset(x, 0, z));
                if (level.setChunkForced(at.x, at.z, true)) {
                    kept.add(at);
                }
            }
        }
        ExampleTests.loadAround(level, kept);
        // the corner that is the smallest once it is turned
        BlockPos corner = rotation == Rotation.CLOCKWISE_90 ? new BlockPos(-85, CORNER.getY(), -82) : CORNER;
        CompletableFuture<ScenePlacement> placing =
                ScenePlacing.place(level, CinderfallExample.SCENE, middle.offset(corner), rotation, Mirror.NONE);
        ServerPlayer player = player(helper);
        ChannelAttributes.getOrCreateCommonChannels(player.connection.getConnection(), ConnectionProtocol.PLAY)
                .add(SequencePayloads.Start.TYPE.id());
        Vec3 above = Vec3.atBottomCenterOf(middle.above(60));
        player.moveTo(above.x, above.y, above.z);
        Stage[] stage = {null};
        int[] first = {-1};
        boolean[] done = {false};
        Runnable away = () -> {
            done[0] = true;
            level.getServer().getPlayerList().remove(player);
            if (placing.isDone() && !placing.isCompletedExceptionally()) {
                placing.join().loaded(level, object -> true).forEach(Entity::discard);
                placing.join().release();
            }
            kept.forEach(at -> level.setChunkForced(at.x, at.z, false));
        };
        helper.onEachTick(() -> {
            if (done[0] || !placing.isDone()) {
                return;
            }
            try {
                if (stage[0] == null) {
                    ScenePlacement placed = placing.join();
                    List<Entity> dragons = placed.loaded(level, object -> object instanceof StudioLivingEntity living
                            && DragonMoves.DREADMAW.equals(living.prefabRef()));
                    assertEq(helper, "one dragon in the scene", 1, dragons.size());
                    ScenePlacement.Anchor point = placed.anchor(DragonStage.MIDDLE).orElseThrow();
                    stage[0] = new Stage(level, (StudioLivingEntity) dragons.getFirst(), player, point.pos(), point.yaw());
                }
                if (stage[0].dragon.tickCount == 0 || first[0] < 0 && !ExampleTests.ticking(level, kept)) {
                    return;
                }
                if (first[0] < 0) {
                    first[0] = (int) helper.getTick();
                }
                if (each.test(stage[0], (int) helper.getTick() - first[0])) {
                    away.run();
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError e) {
                away.run();
                throw e;
            }
        });
    }
}
