package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.*;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.ability.AbilitySpec;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.ai.perception.Teams;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.CourtComponent;
import com.lowdragmc.esexamples.cinderfall.CourtComponent.Stone;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;
import com.lowdragmc.esexamples.cinderfall.DragonSignatures;
import com.lowdragmc.esexamples.cinderfall.LairComponent;
import com.lowdragmc.esexamples.cinderfall.RetinueComponent;
import com.lowdragmc.esexamples.cinderfall.test.DreadmawStageGameTest.Stage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The dragon's poise, its second phase and the moves that need its arena, on the server.
 *
 * <p>The dragon on a bare floor is {@link DreadmawGameTest}'s, its arena {@link DreadmawStageGameTest}'s.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class DreadmawSignatureGameTest {

    private DreadmawSignatureGameTest() {}

    /** Nothing hurts a player in their first three seconds. */
    private static final int BEGINS = 70;

    // ---- its poise

    /** Its poise gone it goes down, does nothing for as long, is hurt the more, and gets up with all of it back. */
    @GameTest(template = "empty", batch = "dreadmaw_broken", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void itsPoiseBrokenItLiesThereAndIsHurtTheMore(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 10);
        Villager striker = striker(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        float[] hurt = {0};
        int[] at = {-1, -1};
        int[] begins = {-1};
        everyTick(helper, dragon, List.of(player, striker), middle, t -> {
            player.setHealth(player.getMaxHealth());
            if (begins[0] < 0) {
                assertTrue(helper, "it fights inside 10 seconds: " + states(dragon), t < 200);
                begins[0] = states(dragon).contains("Fight") ? t + 1 : -1;
                return false;
            }
            int since = t - begins[0];
            if (since == 0) {
                hurt[0] = struck(striker, dragon, headOf(dragon));
                wear(system, DragonMoves.POISE - 1);
            }
            if (since == 1) {
                assertTrue(helper, "⭐ worn, not broken", !system.hasTag(EsGameplayTags.STATE_POISE_BROKEN));
                wear(system, 2);
            }
            if (since < 3) {
                return false;
            }
            boolean broken = system.hasTag(EsGameplayTags.STATE_POISE_BROKEN);
            boolean down = system.isAbilityActive(DragonMoves.COLLAPSE_ID);
            if (at[0] < 0) {
                assertTrue(helper, "⭐ down it goes: " + playing(dragon), down);
                assertTrue(helper, "⭐ out of whatever it did: " + doing(system), doing(system).isEmpty());
                if (since == 60) {
                    assertTrue(helper, "⭐ stunned", system.hasTag(EsGameplayTags.STATE_CC_STUNNED));
                    assertEq(helper, "⭐ hurt half as much again", hurt[0] * DragonMoves.BROKEN_HURT,
                            struck(striker, dragon, headOf(dragon)), 0.05);
                    wear(system, 50);
                }
                if (broken) {
                    return false;
                }
                at[0] = since;
                assertEq(helper, "⭐ for as long as it is said to", DragonMoves.BROKEN_SECONDS * 20, since, 3);
                assertEq(helper, "⭐ all of its poise back", DragonMoves.POISE, system.attribute(AttributeSets.POISE), 1e-3);
                return false;
            }
            if (at[1] < 0) {
                if (!down) {
                    at[1] = since;
                }
                assertTrue(helper, "it gets up inside 4 seconds", since < at[0] + 80);
                assertTrue(helper, "⭐ and does nothing else before: " + doing(system), doing(system).isEmpty());
                return false;
            }
            assertTrue(helper, "⭐ then it fights on: " + states(dragon), since < at[1] + 300);
            if (doing(system).isEmpty()) {
                return false;
            }
            ESExamples.LOGGER.info("[dreadmaw] broken: mended after {} ticks, up after {}, at them again after {}", at[0],
                    at[1], since);
            return true;
        });
    }

    /** Broken up in the air it falls, and lies where it comes down. */
    @GameTest(template = "empty", batch = "dreadmaw_broken_aloft", timeoutTicks = 800)
    @PrefixGameTestTemplate(false)
    public static void brokenInTheAirItFallsFirst(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        int[] down = {-1};
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t == 5) {
                standsStill(dragon);
            }
            if (t == 30) {
                starts(helper, system, DragonMoves.TAKE_OFF);
            }
            if (t < 74) {
                return false;
            }
            double up = dragon.getY() - middle.y;
            if (t == 74) {
                assertTrue(helper, "up in the air: " + up, up > 4);
                wear(system, 2 * DragonMoves.POISE);
                return false;
            }
            assertTrue(helper, "⭐ broken it has its collapse: " + playing(dragon),
                    system.isAbilityActive(DragonMoves.COLLAPSE_ID) || down[0] > 0 && t > down[0] + 100);
            if (down[0] < 0) {
                assertTrue(helper, "⭐ it falls inside 3 seconds: " + up, t < 74 + 60);
                down[0] = up < 0.05 ? t : -1;
                return false;
            }
            assertTrue(helper, "⭐ and stays down: " + up, up < 0.05);
            if (system.isAbilityActive(DragonMoves.COLLAPSE_ID)) {
                return false;
            }
            ESExamples.LOGGER.info("[dreadmaw] broken in the air: down after {} ticks, up after {}", down[0] - 74, t - 74);
            assertTrue(helper, "⭐ on its feet again", !mover.isAirborne());
            return true;
        });
    }

    /** What the blade staggers others with does nothing to it. */
    @GameTest(template = "empty", batch = "dreadmaw_steady", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void nothingStaggersIt(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t < 20) {
                return false;
            }
            applied(system, StandardEffects.STAGGER, EsGameplayTags.DATA_DURATION, 2f);
            assertTrue(helper, "⭐ not staggered: " + system.ownedTags(), !system.hasTag(EsGameplayTags.STATE_CC_STAGGERED));
            return true;
        });
    }

    // ---- its second phase

    /**
     * Beaten to half of its health it catches fire, once, nothing hurting it meanwhile: quicker for it, and with others on
     * its side. Left alone and back at rest it is as it was, and they are gone.
     */
    @GameTest(template = "empty", batch = "dreadmaw_kindles", timeoutTicks = 4000)
    @PrefixGameTestTemplate(false)
    public static void atHalfItsHealthItCatchesFire(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        hostile(helper);
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        RetinueComponent retinue = ESEntityRuntime.find(dragon, RetinueComponent.class);
        List<Entity> others = new ArrayList<>(List.of(player));
        int[] at = {-1, -1, -1};
        float[] speed = {0};
        everyTick(helper, dragon, others, middle, t -> {
            player.setHealth(player.getMaxHealth());
            put(player, middle, 11 * Math.sin(t * 0.01), 11 * Math.cos(t * 0.01));
            boolean kindles = states(dragon).contains("Kindle");
            if (t < 200) {
                dragon.setHealth(DragonMoves.HEALTH * (DragonMoves.KINDLES_AT + 0.01f));
                assertTrue(helper, "⭐ not before", !kindles && !system.hasTag(DragonMoves.ABLAZE));
                speed[0] = system.attribute(AttributeSets.MOVE_SPEED);
                return false;
            }
            if (at[0] < 0) {
                dragon.setHealth(DragonMoves.HEALTH * (DragonMoves.KINDLES_AT - 0.01f));
                assertTrue(helper, "⭐ inside 35 seconds, once it is on its feet and done: " + states(dragon), t < 900);
                at[0] = kindles ? t : -1;
                return false;
            }
            if (at[1] < 0) {
                if (t == at[0] + 10) {
                    float before = dragon.getHealth();
                    dragon.hurt(dragon.damageSources().playerAttack(player), 50f);
                    assertEq(helper, "⭐ nothing hurts it meanwhile", before, dragon.getHealth(), 1e-3);
                }
                if (kindles) {
                    return false;
                }
                at[1] = t;
                ESExamples.LOGGER.info("[dreadmaw] caught fire {} ticks after it was beaten to it, in {} ticks",
                        at[0] - 200, t - at[0]);
                assertTrue(helper, "⭐ on fire", system.hasTag(DragonMoves.ABLAZE));
                assertTrue(helper, "quicker: " + speed[0] + " to " + system.attribute(AttributeSets.MOVE_SPEED),
                        system.attribute(AttributeSets.MOVE_SPEED) > 1.1f * speed[0]);
                List<Entity> present = retinue.present();
                assertEq(helper, "⭐ it has called them up", 4, present.size());
                for (Entity each : present) {
                    assertTrue(helper, "⭐ after whom it fights", ((Mob) each).getTarget() == player);
                    assertTrue(helper, "⭐ and on its side", Teams.teamOf(each).equals(Teams.teamOf(dragon)));
                    assertTrue(helper, "on the floor: " + each.position().subtract(middle),
                            Math.abs(each.getY() - middle.y) < 0.1);
                }
                others.addAll(present);
            }
            if (at[2] < 0) {
                dragon.setHealth(DragonMoves.HEALTH * 0.2f);
                assertTrue(helper, "⭐ not a second time", !kindles);
                if (t == at[1] + 200) {
                    player.setGameMode(GameType.CREATIVE);
                    at[2] = t;
                }
                return false;
            }
            assertTrue(helper, "home inside 60 seconds: " + states(dragon), t < at[2] + 1200);
            if (!lies(dragon)) {
                return false;
            }
            assertTrue(helper, "⭐ at rest it burns no more", !system.hasTag(DragonMoves.ABLAZE));
            assertTrue(helper, "⭐ and they are gone", others.stream().skip(1).allMatch(Entity::isRemoved)
                    && retinue.present().isEmpty());
            return true;
        });
    }

    /**
     * Its world saved with it on fire and come back in the middle of the fight: it begins as it does out of its sleep, with
     * those it had called gone, and calls as many again once it is on fire again.
     */
    @GameTest(template = "empty", batch = "dreadmaw_kindled_saved", timeoutTicks = 3000)
    @PrefixGameTestTemplate(false)
    public static void savedOnFireItCallsNobodyBesides(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        hostile(helper);
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 10);
        List<Entity> others = new ArrayList<>(List.of(player));
        List<Entity> called = new ArrayList<>();
        StudioLivingEntity[] now = {dragon};
        int[] at = {-1, -1};
        everyTick(helper, dragon, others, middle, t -> {
            player.setHealth(player.getMaxHealth());
            RetinueComponent retinue = ESEntityRuntime.find(now[0], RetinueComponent.class);
            boolean kindled = AbilitySystems.of(now[0]).hasTag(DragonMoves.ABLAZE)
                    && !states(now[0]).contains("Kindle");
            if (at[1] < 0) {
                now[0].setHealth(DragonMoves.HEALTH * 0.4f);
            }
            if (at[0] < 0) {
                assertTrue(helper, "on fire inside 40 seconds: " + states(now[0]), t < 800);
                if (kindled) {
                    called.addAll(retinue.present());
                    assertEq(helper, "they are there", 4, called.size());
                    others.addAll(called);
                    now[0] = saved(helper, dragon);
                    others.add(now[0]);
                    at[0] = t;
                }
                return false;
            }
            if (at[1] < 0) {
                assertTrue(helper, "on fire again inside 40 seconds: " + states(now[0]), t < at[0] + 800);
                if (kindled && t > at[0] + 20) {
                    assertTrue(helper, "⭐ those from before are gone", called.stream().allMatch(Entity::isRemoved));
                    assertEq(helper, "⭐ and as many again are there", 4, retinue.present().size());
                    called.addAll(retinue.present());
                    others.addAll(retinue.present());
                    player.setGameMode(GameType.CREATIVE);
                    at[1] = t;
                }
                return false;
            }
            assertTrue(helper, "it lies down inside 60 seconds: " + states(now[0]), t < at[1] + 1200);
            if (!lies(now[0]) || !called.stream().allMatch(Entity::isRemoved)) {
                assertTrue(helper, "⭐ as it lies down those it had called are gone", !lies(now[0]));
                return false;
            }
            assertTrue(helper, "⭐ on fire no more", !AbilitySystems.of(now[0]).hasTag(DragonMoves.ABLAZE));
            return true;
        });
    }

    /** At rest before its save has been read, it sends away those it had called all the same. */
    @GameTest(template = "empty", batch = "dreadmaw_rests_saved", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void asleepAsItComesBackItHasNobodyWithIt(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        hostile(helper);
        StudioLivingEntity dragon = dragon(helper, middle);
        List<Entity> others = new ArrayList<>();
        everyTick(helper, dragon, others, middle, t -> {
            if (t == 5) {
                standsStill(dragon);
                ESEntityRuntime.find(dragon, RetinueComponent.class).summon();
            }
            if (t == 50) {
                others.addAll(ESEntityRuntime.find(dragon, RetinueComponent.class).present());
                assertEq(helper, "they are there", 4, others.size());
                others.add(saved(helper, dragon));
            }
            if (t < 60) {
                return false;
            }
            assertTrue(helper, "it sleeps", lies((StudioLivingEntity) others.getLast()));
            assertTrue(helper, "⭐ and nobody is there", others.stream().limit(4).allMatch(Entity::isRemoved));
            return true;
        });
    }

    /**
     * One of them that is away in a chunk not loaded as the others go does so once it is; all of them do as the dragon is
     * taken away.
     */
    @GameTest(template = "empty", batch = "dreadmaw_retinue_away", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void whoWasAwayAsTheyWentGoesOnceTheyAreBack(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        hostile(helper);
        StudioLivingEntity dragon = dragon(helper, middle);
        RetinueComponent retinue = ESEntityRuntime.find(dragon, RetinueComponent.class);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        List<Entity> others = new ArrayList<>();
        CompoundTag away = new CompoundTag();
        everyTick(helper, dragon, others, middle, t -> {
            if (t == 5) {
                standsStill(dragon);
                retinue.summon();
            }
            if (t == 50) {
                others.addAll(retinue.present());
                assertEq(helper, "they are there", 4, others.size());
                assertTrue(helper, "it is saved", others.getFirst().save(away));
                others.getFirst().setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                assertEq(helper, "one of them is away", 3, retinue.present().size());
                system.addLooseTag(DragonMoves.ASLEEP);
            }
            if (t == 55) {
                assertTrue(helper, "⭐ the others are gone", others.stream().allMatch(Entity::isRemoved));
                system.removeLooseTag(DragonMoves.ASLEEP);
                retinue.summon();
            }
            if (t == 100) {
                assertEq(helper, "⭐ as many again, whoever is still to go", 4, retinue.present().size());
                others.add(back(helper, away));
            }
            if (t == 105) {
                assertTrue(helper, "⭐ back, it goes", others.getLast().isRemoved());
                assertEq(helper, "⭐ and it alone", 4, retinue.present().size());
                others.addAll(retinue.present());
                dragon.discard();
            }
            if (t < 107) {
                return false;
            }
            assertTrue(helper, "⭐ all of them with it", others.stream().allMatch(Entity::isRemoved));
            return true;
        });
    }

    /** The dragon out of its save, in the place of the one that was saved. */
    private static StudioLivingEntity saved(GameTestHelper helper, StudioLivingEntity dragon) {
        CompoundTag tag = new CompoundTag();
        assertTrue(helper, "it is saved", dragon.save(tag));
        dragon.discard();
        return (StudioLivingEntity) back(helper, tag);
    }

    private static Entity back(GameTestHelper helper, CompoundTag saved) {
        Entity back = EntityType.loadEntityRecursive(saved, helper.getLevel(), loaded -> loaded);
        helper.getLevel().addFreshEntity(back);
        return back;
    }

    /** In a peaceful world nobody comes; those who do go as it dies. */
    @GameTest(template = "empty", batch = "dreadmaw_retinue", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void nobodyComesInAPeacefulWorld(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        ServerLevel level = helper.getLevel();
        StudioLivingEntity dragon = dragon(helper, middle);
        RetinueComponent retinue = ESEntityRuntime.find(dragon, RetinueComponent.class);
        List<Entity> others = new ArrayList<>();
        everyTick(helper, dragon, others, middle, t -> {
            if (t == 5) {
                standsStill(dragon);
                level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
                retinue.summon();
                level.getServer().setDifficulty(Difficulty.NORMAL, true);
            }
            if (t == 45) {
                assertTrue(helper, "⭐ nobody: " + retinue.present(), retinue.present().isEmpty());
                retinue.summon();
            }
            if (t == 85) {
                others.addAll(retinue.present());
                assertEq(helper, "⭐ they come", 4, others.size());
                dragon.hurt(dragon.damageSources().genericKill(), Float.MAX_VALUE);
            }
            if (t < 90) {
                return false;
            }
            assertTrue(helper, "⭐ gone with it", others.stream().allMatch(Entity::isRemoved));
            return true;
        });
    }

    /**
     * Fire out of the sky, three times over, where they were: on whoever stays, and past whoever runs. Whom nothing
     * hurts it does not set alight either.
     */
    @GameTest(template = "empty", batch = "dreadmaw_ember", timeoutTicks = 900)
    @PrefixGameTestTemplate(false)
    public static void itsFireFallsWhereTheyWere(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 12);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        int second = BEGINS + 220;
        int third = second + 120;
        everyTick(helper, dragon, List.of(player), middle, t -> {
            assertTrue(helper, "⭐ off their feet with it", !isOffItsFeet(player));
            if (t == 20) {
                assertTrue(helper, "it has chosen them", lair(dragon).target() == player);
                standsStill(dragon);
                assertTrue(helper, "⭐ not before it is on fire", !may(system, DragonMoves.EMBER_RAIN));
                assertTrue(helper, "its way along the ground, though", may(system, DragonMoves.LANCE));
                applied(system, DragonMoves.ABLAZE_EFFECT, null, 0);
                assertTrue(helper, "⭐ on fire, no longer that", !may(system, DragonMoves.LANCE));
            }
            if (t == third) {
                put(player, middle, 0, 12);
                applied(system, player, StandardEffects.INVULNERABLE, EsGameplayTags.DATA_DURATION, 30);
            }
            if (t == BEGINS || t == second || t == third) {
                player.setHealth(player.getMaxHealth());
                ready(system, DragonMoves.EMBER_RAIN);
                starts(helper, system, DragonMoves.EMBER_RAIN);
            }
            if (t == BEGINS + 100) {
                float lost = player.getMaxHealth() - player.getHealth();
                ESExamples.LOGGER.info("[dreadmaw] fire out of the sky took {} of somebody who stood there", lost);
                assertTrue(helper, "⭐ thrice on who stays: " + lost, lost >= 3 * DragonMoves.EMBER_DAMAGE);
                assertTrue(helper, "⭐ and it sets them alight", BodyTags.has(player, EsGameplayTags.STATE_BURNING));
                assertTrue(helper, "⭐ they know whose it is: " + player.getLastHurtByMob(),
                        player.getLastHurtByMob() == dragon);
                assertTrue(helper, "it is over", !system.isAbilityActive(DragonMoves.EMBER_RAIN.id()));
            }
            if (t > second && t < third) {
                put(player, middle, (t - second) * 0.25 - 10, 12);
            }
            if (t == second + 100) {
                assertEq(helper, "⭐ past whoever runs", player.getMaxHealth(), player.getHealth(), 1e-3);
            }
            if (t < third) {
                return false;
            }
            assertTrue(helper, "⭐ nor alight whom it does not hurt",
                    !BodyTags.has(player, EsGameplayTags.STATE_BURNING));
            if (t < third + 100) {
                return false;
            }
            assertEq(helper, "⭐ nothing hurts them", player.getMaxHealth(), player.getHealth(), 1e-3);
            return true;
        });
    }

    // ---- in its arena

    /**
     * Its way along the ground: whoever has a stone behind them as it is settled has the dragon run into it, and its poise
     * is gone; with that stone gone it goes right across. It strikes who is still in its way, and not who has left it.
     */
    @GameTest(template = "empty", batch = "dreadmaw_lance", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void itRunsIntoTheStoneBehindThem(GameTestHelper helper) {
        int second = BEGINS + 420;
        int locked = Math.round(DragonSignatures.LANCE_LOCKS * 20) + 3;
        int landed = Math.round(DragonSignatures.LANCE_LANDS * 20) + 3;
        double[] on = {0, 0};
        boolean[] thrown = {false};
        onStage(helper, (stage, system, t) -> {
            thrown[0] |= BodyTags.has(stage.player(), EsGameplayTags.STATE_CC_AIRBORNE);
            CourtComponent court = stage.lair().court();
            Vec3 stone = court.stoneAt(0);
            Vec3 out = stone.subtract(stage.middle()).multiply(1, 0, 1).normalize();
            Vec3 there = stage.middle().add(out.scale(10));
            if (t == 20) {
                assertEq(helper, "its stones", 7, court.stoneCount());
                assertEq(helper, "⭐ all of them down", 7, count(court, Stone.SUNK));
            }
            if (t == BEGINS || t == second) {
                hangs(stage, stage.middle().add(out.scale(-17)).add(0, 9, 0), out);
                stage.player().moveTo(there.x, there.y + 0.02, there.z);
            }
            int since = t < second ? t - BEGINS - 10 : t - second - 10;
            if (since < 0) {
                return false;
            }
            String at = " (" + (t < second ? "first" : "second") + ", tick " + since + ")" + stage.told();
            if (since == 0) {
                stage.player().setHealth(stage.player().getMaxHealth());
                thrown[0] = false;
                ready(system, DragonMoves.LANCE);
                starts(helper, system, DragonMoves.LANCE);
            }

            if (since == 20) {
                assertEq(helper, "⭐ the stones that are left show themselves" + at, t < second ? 7 : 6,
                        count(court, Stone.STIRRED));
            }
            if (since == locked) {
                assertEq(helper, "⭐ the one behind them comes up, if it is there" + at,
                        t < second ? Stone.RAISED : Stone.BROKEN, court.stone(0));
                assertEq(helper, "⭐ and no other" + at, 6, count(court, Stone.SUNK));
                on[0] = stage.dragon().position().subtract(stage.middle()).dot(out);
                if (t > second) {
                    Vec3 aside = there.add(-out.z * 6, 0.02, out.x * 6);
                    stage.player().moveTo(aside.x, aside.y, aside.z);
                }
            }
            if (since == landed) {
                on[1] = stage.dragon().position().subtract(stage.middle()).dot(out);
                float lost = stage.player().getMaxHealth() - stage.player().getHealth();
                ESExamples.LOGGER.info("[dreadmaw] along the ground{}: from {} to {} out, took {}", at, on[0], on[1], lost);
                boolean broken = system.hasTag(EsGameplayTags.STATE_POISE_BROKEN);
                if (t < second) {
                    assertEq(helper, "⭐ the stone is gone" + at, Stone.BROKEN, court.stone(0));
                    assertTrue(helper, "⭐ and its poise with it" + at,
                            broken && system.isAbilityActive(DragonMoves.COLLAPSE_ID));
                    assertTrue(helper, "⭐ it strikes who stands in its way: " + lost, lost >= DragonMoves.LANCE_DAMAGE);
                } else {
                    assertTrue(helper, "⭐ nothing there to run into" + at, !broken);
                    assertEq(helper, "⭐ past who has left its way", 0f, lost, 1e-3);
                }
                assertTrue(helper, "⭐ right across: " + on[0] + " to " + on[1], on[1] - on[0] > 20 && on[1] < 21);
                assertEq(helper, "⭐ flinging off who stands in its way" + at, t < second, thrown[0]);
            }
            if (t == second - 5) {
                assertTrue(helper, "up again" + at, !system.isAbilityActive(DragonMoves.COLLAPSE_ID));
                assertTrue(helper, "on the floor, inside" + at,
                        Math.abs(stage.off().y) < 0.1 && stage.off().horizontalDistance() < 24);
            }
            if (t < second + 200) {
                return false;
            }
            assertTrue(helper, "it is over" + at, doing(system).isEmpty());
            assertEq(helper, "⭐ the stones that are left are down again" + at, 6, count(court, Stone.SUNK));
            assertTrue(helper, "on the floor, inside" + at,
                    Math.abs(stage.off().y) < 0.1 && stage.off().horizontalDistance() < 24);
            court.restore();
            assertEq(helper, "⭐ the fight over, all of them are there again", 7, count(court, Stone.SUNK));
            return true;
        });
    }

    /**
     * A stone is only at the end of its way behind somebody: one short of them stays down. One nearer than the edge of
     * the floor is worth its while. With nobody left to go at as its way is settled it comes down where it is.
     */
    @GameTest(template = "empty", batch = "dreadmaw_lance_stones", timeoutTicks = 900)
    @PrefixGameTestTemplate(false)
    public static void onlyAStoneBehindThemEndsItsWay(GameTestHelper helper) {
        int locked = Math.round(DragonSignatures.LANCE_LOCKS * 20) + 3;
        // from where along the way to the stone, and where they are, out from the middle
        double[][] rounds = {{-6, 23.5}, {1, 12}, {-17, 10}};
        onStage(helper, (stage, system, t) -> {
            CourtComponent court = stage.lair().court();
            Vec3 out = court.stoneAt(0).subtract(stage.middle()).multiply(1, 0, 1).normalize();
            // a second or so to turn that way in the air
            int round = Math.max(0, t - 20) / 240;
            int since = t - 20 - round * 240 - 50;
            if (since < -50) {
                return false;
            }
            if (since < 0) {
                hangs(stage, stage.middle().add(out.scale(rounds[round][0])).add(0, 9, 0), out);
                ESEntityRuntime.find(stage.dragon(), CharacterMovementComponent.class)
                        .setOrientationIntent(out.toVector3f());
            }
            Vec3 there = stage.middle().add(out.scale(rounds[round][1]));
            stage.player().moveTo(there.x, there.y + 0.02, there.z);
            stage.player().setHealth(stage.player().getMaxHealth());
            if (since == 0) {
                ready(system, DragonMoves.LANCE);
                assertTrue(helper, "⭐ worth its while from there, round " + round, may(system, DragonMoves.LANCE));
                starts(helper, system, DragonMoves.LANCE);
            }
            if (since == 30 && round == 2) {
                stage.player().setGameMode(GameType.CREATIVE);
                assertTrue(helper, "it has nobody left", stage.lair().choose(true) == null);
            }
            if (since < locked) {
                return false;
            }
            if (since == locked) {
                assertTrue(helper, "it took aim from where it goes that way, round " + round + stage.told(),
                        Math.abs(stage.off().dot(out) - rounds[round][0] - 4.5) < 0.5);
                assertEq(helper, "⭐ the stone behind them alone comes up, round " + round, round == 1 ? 1 : 0,
                        count(court, Stone.RAISED));
                assertEq(helper, "⭐ it goes on, with somebody there, round " + round, round < 2,
                        system.isAbilityActive(DragonMoves.LANCE.id()));
                system.cancelAllAbilities(null);
            }
            return round == 2 && since == 170 && isDown(helper, stage);
        });
    }

    private static boolean isDown(GameTestHelper helper, Stage stage) {
        assertTrue(helper, "⭐ on its feet" + stage.told(), Math.abs(stage.off().y) < 0.1
                && !ESEntityRuntime.find(stage.dragon(), CharacterMovementComponent.class).isFlying());
        return true;
    }

    /** Its arena burns with it, and no longer than it lives. The blow that kills it breaks no poise. */
    @GameTest(template = "empty", batch = "dreadmaw_court_out", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void itsArenaGoesOutAsItDies(GameTestHelper helper) {
        onStage(helper, (stage, system, t) -> {
            CourtComponent court = stage.lair().court();
            if (t == 20) {
                applied(system, DragonMoves.ABLAZE_EFFECT, null, 0);
            }
            if (t == BEGINS) {
                assertTrue(helper, "⭐ it burns with it", court.isAblaze());
                starts(helper, system, DragonMoves.PYRE);
            }
            if (t == BEGINS + 10) {
                // on its wings already, its feet still on the floor
                stage.dragon().hurt(stage.dragon().damageSources().genericKill(), Float.MAX_VALUE);
                wear(system, DragonMoves.POISE);
                assertTrue(helper, "⭐ dead, its poise does not break",
                        !system.hasTag(EsGameplayTags.STATE_POISE_BROKEN));
            }
            if (t < BEGINS + 12) {
                return false;
            }
            assertTrue(helper, "⭐ dead, it burns no more" + stage.told(),
                    !system.hasTag(DragonMoves.ABLAZE) && !court.isAblaze());
            return t == BEGINS + 40 && isDown(helper, stage);
        });
    }

    /** A stone coming up under somebody takes them up on it, or sets them down beside it: never into it. */
    @GameTest(template = "empty", batch = "dreadmaw_stone_under", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void aStoneComesUpUnderSomebody(GameTestHelper helper) {
        Pig[] on = {null, null};
        onStage(helper, (stage, system, t) -> {
            CourtComponent court = stage.lair().court();
            if (t == 20) {
                for (int i = 0; i < on.length; i++) {
                    Pig body = EntityType.PIG.create(helper.getLevel());
                    body.goalSelector.removeAllGoals(goal -> true);
                    // on the middle of it, and at its edge
                    Vec3 at = court.stoneAt(0).add(0.7 * i, 0.02, 0);
                    body.moveTo(at.x, at.y, at.z);
                    helper.getLevel().addFreshEntity(body);
                    on[i] = body;
                }
            }
            if (t == 40) {
                court.stir();
            }
            if (t == 60) {
                court.raise(0);
            }
            if (t < 110) {
                return false;
            }
            for (Pig body : on) {
                Vec3 off = body.position().subtract(court.stoneAt(0));
                ESExamples.LOGGER.info("[dreadmaw] a stone came up under somebody: they are {} off its foot", off);
                assertTrue(helper, "⭐ not in it, nor under the floor: " + off,
                        off.y > 4 || off.y > -0.1 && Math.max(Math.abs(off.x), Math.abs(off.z)) > 0.9);
                body.discard();
            }
            return true;
        });
    }

    /**
     * The great head's fire is all over the floor but behind the dragon's wings: who is there is spared, and who is on
     * its side.
     */
    @GameTest(template = "empty", batch = "dreadmaw_pyre", timeoutTicks = 900)
    @PrefixGameTestTemplate(false)
    public static void behindItsWingsTheFireSparesThem(GameTestHelper helper) {
        List<LivingEntity> bodies = new ArrayList<>();
        // how far behind the middle, how far to a side; whether it burns there
        double[][] places = {{8, 0, 0}, {14, 10, 0}, {3, -11, 0}, {6, 15, 1}, {20, 0, 1}, {-10, 4, 1}, {-10, -4, 0}};
        onStage(helper, (stage, system, t) -> {
            Vec3 toHead = stage.lair().court().fireFrom().subtract(stage.middle()).multiply(1, 0, 1).normalize();
            Vec3 player = stage.middle().add(toHead.scale(17));
            if (t == 20) {
                assertTrue(helper, "⭐ not before it is on fire", !may(system, DragonMoves.PYRE));
                applied(system, DragonMoves.ABLAZE_EFFECT, null, 0);
                assertTrue(helper, "⭐ then it may", may(system, DragonMoves.PYRE));
                for (double[] place : places) {
                    Villager body = EntityType.VILLAGER.create(helper.getLevel());
                    Vec3 at = stage.middle().add(toHead.scale(-place[0]))
                            .add(-toHead.z * place[1], 0.02, toHead.x * place[1]);
                    body.setNoAi(true);
                    body.moveTo(at.x, at.y, at.z);
                    helper.getLevel().addFreshEntity(body);
                    bodies.add(body);
                }
                // the last of them is one of its own
                Teams.setTeam(bodies.getLast(), Teams.teamOf(stage.dragon()));
            }
            int since = t - BEGINS;
            if (since < 0) {
                return false;
            }
            stage.player().moveTo(player.x, player.y + 0.02, player.z);
            if (since == 0) {
                stage.player().setHealth(stage.player().getMaxHealth());
                starts(helper, system, DragonMoves.PYRE);
            }
            assertTrue(helper, "⭐ off their feet with it" + stage.told(), !isOffItsFeet(stage.player()));
            boolean any = bodies.stream().anyMatch(body -> body.getHealth() < body.getMaxHealth());
            if (since < Math.round(DragonSignatures.PYRE_FROM * 20)) {
                assertTrue(helper, "nobody is hurt before the fire comes, " + since + stage.told(), !any);
                return false;
            }
            if (since == Math.round(DragonSignatures.PYRE_FROM * 20) + 8) {
                assertTrue(helper, "⭐ it burns first where it comes down",
                        BodyTags.has(stage.player(), EsGameplayTags.STATE_BURNING));
                LivingEntity far = bodies.get(4);
                assertTrue(helper, "⭐ and has yet to run to the other end of the floor",
                        far.getHealth() == far.getMaxHealth());
            }
            if (since == Math.round(DragonSignatures.PYRE_FROM * 20) + 30) {
                assertTrue(helper, "⭐ in the middle of the floor" + stage.told(), stage.off().length() < 0.5);
                assertTrue(helper, "⭐ facing the head", Vec3.directionFromRotation(0f, stage.dragon().yBodyRot)
                        .dot(toHead) > 0.99);
                assertTrue(helper, "⭐ who is in it burns", BodyTags.has(stage.player(), EsGameplayTags.STATE_BURNING));
            }
            if (system.isAbilityActive(DragonMoves.PYRE.id())) {
                return false;
            }
            for (int i = 0; i < places.length; i++) {
                LivingEntity body = bodies.get(i);
                String where = String.format(Locale.ROOT, "%.0f behind, %.0f aside: ", places[i][0], places[i][1])
                        + body.getHealth();
                assertEq(helper, "⭐ burnt, " + where, places[i][2] > 0, body.getHealth() < body.getMaxHealth());
                body.discard();
            }
            float lost = stage.player().getMaxHealth() - stage.player().getHealth();
            ESExamples.LOGGER.info("[dreadmaw] under the great head's fire: {} of somebody all the while in it", lost);
            assertTrue(helper, "⭐ again and again: " + lost, lost >= 4 * DragonMoves.PYRE_DAMAGE);
            return true;
        });
    }

    // ---- the fixtures

    @FunctionalInterface
    private interface Each {
        boolean test(Stage stage, AbilitySystemComponent system, int tick);
    }

    /** On the floor of its arena with somebody it has chosen to fight, and nothing of its own done from tick 15 on. */
    private static void onStage(GameTestHelper helper, Each each) {
        DreadmawStageGameTest.onStage(helper, Rotation.NONE, (stage, t) -> {
            AbilitySystemComponent system = AbilitySystems.of(stage.dragon());
            if (t == 0) {
                stage.lair().enter();
                stage.dragon().moveTo(stage.middle().x, stage.middle().y, stage.middle().z, stage.yaw(), 0f);
                stage.put(12, 0);
                canBeFought(stage.player());
            }
            if (t == 15) {
                assertTrue(helper, "it has chosen them" + stage.told(), stage.lair().target() == stage.player());
                standsStill(stage.dragon());
                system.cancelAllAbilities(null);
            }
            return each.test(stage, system, t);
        });
    }

    /** It hangs in the air there, facing {@code ahead}. */
    private static void hangs(Stage stage, Vec3 at, Vec3 ahead) {
        ESEntityRuntime.find(stage.dragon(), CharacterMovementComponent.class).queueNextMode(MovementModes.FLYING);
        float yaw = (float) Math.toDegrees(Math.atan2(-ahead.x, ahead.z));
        stage.dragon().moveTo(at.x, at.y, at.z, yaw, 0f);
        stage.dragon().setYBodyRot(yaw);
        stage.dragon().setDeltaMovement(Vec3.ZERO);
    }

    private static int count(CourtComponent court, Stone as) {
        int count = 0;
        for (int i = 0; i < court.stoneCount(); i++) {
            count += court.stone(i) == as ? 1 : 0;
        }
        return count;
    }

    private static void hostile(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
    }

    private static LairComponent lair(StudioLivingEntity dragon) {
        return ESEntityRuntime.find(dragon, LairComponent.class);
    }

    private static List<String> states(StudioLivingEntity dragon) {
        return brain(dragon).getActiveStateNames();
    }

    /** The attacks it is in. */
    private static List<String> doing(AbilitySystemComponent system) {
        return DragonMoves.ATTACK_LIST.stream()
                .filter(attack -> system.abilityNamed(attack.id()).isActive())
                .map(Attack::name)
                .toList();
    }

    private static boolean may(AbilitySystemComponent system, Attack attack) {
        return system.canActivateAbility(system.abilityNamed(attack.id()).handle());
    }

    private static void starts(GameTestHelper helper, AbilitySystemComponent system, Attack attack) {
        AbilitySpec spec = system.abilityNamed(attack.id());
        assertTrue(helper, attack.name() + " starts", system.tryActivateAbility(spec.handle()));
    }

    /** Its rest from that attack over. */
    private static void ready(AbilitySystemComponent system, Attack attack) {
        system.removeActiveEffectsWithGrantedTags(GameplayTagContainer.of(attack.cooldownTag()));
    }

    static void wear(AbilitySystemComponent system, float poise) {
        applied(system, StandardEffects.POISE_DAMAGE, EsGameplayTags.DATA_POISE_DAMAGE, poise);
    }

    /** An effect of its own on it, with a number handed over if {@code value} names one. */
    static void applied(AbilitySystemComponent system, String effect, GameplayTag value, float much) {
        applied(system, system.hostEntity(), effect, value, much);
    }

    private static void applied(
            AbilitySystemComponent system, Entity to, String effect, GameplayTag value, float much) {
        var spec = system.makeOutgoingSpec(GameplayAssets.get(ESAssetKinds.EFFECT, system, effect), 1, null);
        system.applySpecToTargets(TargetDataHandle.fromActors(List.of(to), false),
                value == null ? spec : spec.setByCaller(value, much), null);
    }
}
