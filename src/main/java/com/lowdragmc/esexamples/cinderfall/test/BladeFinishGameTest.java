package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.*;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BladeFinish;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * How the dragon dies to the blade on the server ({@link BladeFinish}): its sequence, from the last blow to the body
 * burnt away; the deaths that have none; and what ends one before its time. Whoever strikes is a player with no client:
 * where the sequence takes them is that client's to say, and {@code es_examples_cinderfall_dragon}'s to see.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class BladeFinishGameTest {

    private BladeFinishGameTest() {}

    static final int KILLED = 20;

    /** The weapon a finish is of: its item, the effect of a blow of its, and the finish's ability. */
    record Weapon(Supplier<Item> item, String damage, String finish) {}

    private static final Weapon BLADE =
            new Weapon(CinderfallItems.ZUIJIN, BladeMoves.DAMAGE, BladeFinish.ID);

    /** The dragon still on its feet facing north, whoever holds the weapon before its jaws. */
    record Scene(StudioLivingEntity dragon, ServerPlayer striker, Vec3 middle, Weapon weapon) {

        /** The last blow, with one of the weapon's effects. */
        void cut() {
            AbilitySystemComponent by = AbilitySystems.of(striker);
            AbilitySystems.of(dragon).applyEffect(
                    by.makeOutgoingSpec(GameplayAssets.get(ESAssetKinds.EFFECT, by, weapon.damage()), 1,
                                    EffectContext.from(striker, striker))
                            .setByCaller(EsGameplayTags.DATA_DAMAGE, 1e5f),
                    striker.getId());
        }

        SequencePlayer sequence() {
            List<SequencePlayer> playing = Sequences.playing(dragon.level());
            return playing.isEmpty() ? null : playing.getFirst();
        }

        boolean finishes() {
            return AbilitySystems.of(striker).isAbilityActive(weapon.finish());
        }

        void putsItAway() {
            striker.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            striker.doTick();
        }
    }

    @FunctionalInterface
    interface Each {
        boolean test(Scene scene, int sinceKilled);
    }

    private static void killed(GameTestHelper helper, BiConsumer<Scene, Integer> before, Each each) {
        killed(helper, BLADE, 5, before, each);
    }

    /** The weapon held {@code far} before the dragon; {@code before} each tick till it is killed, {@code each} from then on. */
    static void killed(
            GameTestHelper helper, Weapon weapon, double far, BiConsumer<Scene, Integer> before, Each each) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer striker = player(helper);
        put(striker, middle, 0, far);
        canBeFought(striker);
        IESEntity.of(striker).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        striker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapon.item().get()));
        striker.doTick();
        ESLevelRuntime.tick(striker);
        ESLevelRuntime.tick(striker);
        Scene scene = new Scene(dragon, striker, middle, weapon);
        everyTick(helper, dragon, List.of(striker), middle, t -> {
            if (t == 2) {
                standsStill(dragon);
                assertTrue(helper, "the weapon held", ESEntityRuntime.instance(striker, HeldWeapons.MOUNT) != null);
            }
            if (t > 2 && t <= KILLED) {
                before.accept(scene, t);
            }
            return t > KILLED && each.test(scene, t - KILLED);
        });
    }

    static void cutAt(Scene scene, int t) {
        if (t == KILLED) {
            scene.cut();
        }
    }

    /**
     * Thrown back from the last blow to its mark, facing whoever struck it, who cannot be hurt meanwhile; it plays the
     * sequence's side of it, lies there, burns away and is gone. After it whoever struck it has their moves again.
     */
    @GameTest(template = "empty", batch = "zuijin_finish", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theBladesLastBlowPlaysItsFinish(GameTestHelper helper) {
        int[] lies = {-1};
        killed(helper, BladeFinishGameTest::cutAt, (scene, t) -> {
            SequencePlayer sequence = scene.sequence();
            if (t == 3) {
                assertTrue(helper, "⭐ the sequence plays, with the two of them", sequence != null
                        && sequence.holds(scene.dragon) && sequence.holds(scene.striker));
                assertTrue(helper, "⭐ it goes along: " + playing(scene.dragon),
                        playing(scene.dragon).contains("zuijin_finish_dreadmaw"));
                assertTrue(helper, "⭐ whoever struck it does nothing else meanwhile", scene.finishes());
            }
            if (t == 60) {
                assertTrue(helper, "⭐ whoever struck it is not hurt meanwhile", !hurts(scene.striker));
                Vec3 to = scene.striker.position().subtract(scene.dragon.position());
                assertEq(helper, "⭐ thrown back so far", BladeFinish.APART, to.horizontalDistance(), 0.4);
                float facing = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
                assertTrue(helper, "⭐ facing them, " + scene.dragon.yBodyRot + " for " + facing,
                        Math.abs(Mth.wrapDegrees(scene.dragon.yBodyRot - facing)) < 5);
                assertTrue(helper, "⭐ nothing it thinks of: " + brain(scene.dragon).getActiveStateNames(), !brain(scene.dragon).isRunning());
            }
            if (scene.dragon.isRemoved()) {
                assertTrue(helper, "⭐ it lay there first, and burnt away", lies[0] > 0 && t - lies[0] >= 4.6 * 20 - 2);
                assertTrue(helper, "⭐ the sequence over by then or soon after", t > 200);
                ESExamples.LOGGER.info("[dreadmaw] finished: down after {} ticks, gone after {}", lies[0], t);
                assertTrue(helper, "⭐ whoever struck it is free again", !scene.finishes()
                        && !AbilitySystems.of(scene.striker).hasTag(EsGameplayTags.STATE_ACTING));
                assertTrue(helper, "and to be hurt", hurts(scene.striker));
                return true;
            }
            if (lies[0] < 0 && playing(scene.dragon).contains("dreadmaw_death")) {
                lies[0] = t;
                assertTrue(helper, "⭐ let go of near the sequence's end: " + t, t > 140);
            }
            assertTrue(helper, "⭐ gone inside 15 seconds", t < 300);
            return false;
        });
    }

    static boolean hurts(ServerPlayer striker) {
        float health = striker.getHealth();
        striker.hurt(striker.damageSources().lava(), 1f);
        return striker.getHealth() < health;
    }

    /** About to leap, on its wings but its feet on the ground yet, it is finished like any other. */
    @GameTest(template = "empty", batch = "zuijin_finish_leaping", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aboutToLeapItIsFinishedAllTheSame(GameTestHelper helper) {
        killed(helper, (scene, t) -> {
            if (t == KILLED - 4) {
                takesOff(helper, scene);
            }
            if (t == KILLED) {
                assertTrue(helper, "on its wings", ESEntityRuntime.find(scene.dragon,
                        CharacterMovementComponent.class).isAirborne());
                scene.cut();
            }
        }, (scene, t) -> {
            if (t < 60) {
                return false;
            }
            SequencePlayer sequence = scene.sequence();
            assertTrue(helper, "⭐ the sequence plays", sequence != null && sequence.holds(scene.dragon));
            assertEq(helper, "⭐ on the ground", scene.middle.y, scene.dragon.getY(), 0.05);
            assertEq(helper, "⭐ thrown back so far", BladeFinish.APART,
                    scene.striker.position().subtract(scene.dragon.position()).horizontalDistance(), 0.4);
            return true;
        });
    }

    static void takesOff(GameTestHelper helper, Scene scene) {
        assertTrue(helper, "it starts", AbilitySystems.of(scene.dragon).tryActivateAbilitiesByTag(
                GameplayTagContainer.of(DragonMoves.TAKE_OFF.ability()), true));
    }

    /** Killed by something else than the blade, whoever holds one standing by, it dies its own death. */
    @GameTest(template = "empty", batch = "zuijin_finish_other", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void killedByAnythingElseItDiesItsOwnDeath(GameTestHelper helper) {
        killed(helper, (scene, t) -> {
            if (t == KILLED) {
                scene.dragon.hurt(scene.striker.damageSources().playerAttack(scene.striker), 1e6f);
            }
        }, (scene, t) -> t > 4 && itsOwnDeath(helper, scene));
    }

    /** With no room to be thrown back into, walls round about, it dies where it is. */
    @GameTest(template = "empty", batch = "zuijin_finish_walls", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void withNoRoomForItItDiesItsOwnDeath(GameTestHelper helper) {
        killed(helper, (scene, t) -> {
            if (t == 3) {
                walls(helper, scene.middle, Blocks.STONE.defaultBlockState());
            }
            cutAt(scene, t);
        }, (scene, t) -> {
            boolean seen = t > 4 && itsOwnDeath(helper, scene);
            if (seen) {
                walls(helper, scene.middle, Blocks.AIR.defaultBlockState());
            }
            return seen;
        });
    }

    /** A square of them over the floor, the two inside it. */
    static void walls(GameTestHelper helper, Vec3 middle, BlockState of) {
        BlockPos at = BlockPos.containing(middle);
        for (BlockPos each : BlockPos.betweenClosed(at.offset(-11, 0, -11), at.offset(11, 4, 11))) {
            if (Math.max(Math.abs(each.getX() - at.getX()), Math.abs(each.getZ() - at.getZ())) == 11) {
                helper.getLevel().setBlock(each, of, 2);
            }
        }
    }

    /** Killed with the blade while it is up in the air, it falls. */
    @GameTest(template = "empty", batch = "zuijin_finish_aloft", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void killedInTheAirByTheBladeItFalls(GameTestHelper helper) {
        killed(helper, (scene, t) -> {
            if (t == KILLED) {
                takesOff(helper, scene);
            }
        }, (scene, t) -> {
            if (t == 44) {
                assertTrue(helper, "up in the air", ESEntityRuntime.find(scene.dragon,
                        CharacterMovementComponent.class).isAirborne());
                scene.cut();
            }
            return t > 48 && itsOwnDeath(helper, scene);
        });
    }

    /** The blade put away in the middle of it, the sequence is over, and the dragon falls where it is. */
    @GameTest(template = "empty", batch = "zuijin_finish_put_away", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void putAwayTheBladeFinishesNothing(GameTestHelper helper) {
        cutShort(helper, 4, Scene::putsItAway);
    }

    /** Whoever struck it gone from the world in the middle of it: the same. */
    @GameTest(template = "empty", batch = "zuijin_finish_left", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void leftInTheMiddleItDiesAllTheSame(GameTestHelper helper) {
        cutShort(helper, 4, scene -> scene.striker.getServer().getPlayerList().remove(scene.striker));
    }

    /** Or dead themselves, of what nothing protects from: once their body goes, a second later. */
    @GameTest(template = "empty", batch = "zuijin_finish_died", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void deadThemselvesItDiesAllTheSame(GameTestHelper helper) {
        cutShort(helper, 24, scene -> scene.striker.hurt(scene.striker.damageSources().genericKill(), Float.MAX_VALUE));
    }

    private static void cutShort(GameTestHelper helper, int over, Consumer<Scene> by) {
        int[] burns = {0};
        killed(helper, BladeFinishGameTest::cutAt, (scene, t) -> {
            if (scene.striker.isDeadOrDying() && !scene.striker.isRemoved()) {
                scene.striker.doTick();
            }
            if (t == 50) {
                assertTrue(helper, "in the middle of it", scene.sequence() != null);
                by.accept(scene);
            }
            if (scene.dragon.isRemoved()) {
                assertTrue(helper, "⭐ not before it has died its death, " + t + ", and burnt away, " + burns[0],
                        t >= 50 + 20 * (DragonMoves.DEATH_SECONDS + DragonMoves.DEATH_LINGERS) + burns[0]
                                && burns[0] >= 75);
                return true;
            }
            if (AbilitySystems.of(scene.dragon).hasTag(DragonMoves.BURNING_AWAY)) {
                burns[0]++;
            }
            if (t == 50 + over) {
                assertTrue(helper, "⭐ the sequence is over", scene.sequence() == null);
                assertTrue(helper, "⭐ it dies its own death: " + playing(scene.dragon),
                        playing(scene.dragon).contains("dreadmaw_death"));
            }
            assertTrue(helper, "⭐ and burns away: " + playing(scene.dragon), t < 260);
            return false;
        });
    }

    static boolean itsOwnDeath(GameTestHelper helper, Scene scene) {
        assertTrue(helper, "⭐ no sequence", scene.sequence() == null && !scene.finishes());
        assertTrue(helper, "⭐ its own death: " + playing(scene.dragon), playing(scene.dragon).contains("dreadmaw_death"));
        return true;
    }
}
