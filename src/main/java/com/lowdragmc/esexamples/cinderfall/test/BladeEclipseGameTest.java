package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.WeaponYard.barePlayer;
import static com.lowdragmc.esexamples.cinderfall.test.WeaponYard.settle;
import static com.lowdragmc.esexamples.cinderfall.test.WeaponYard.stamina;
import static com.lowdragmc.esexamples.cinderfall.test.WeaponYard.wear;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.ability.PredictionKey;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.AimedOrder;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.EclipseComponent;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.test.WeaponYard.Ear;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The blade's skill on the server ({@link BladeEclipse}): whom each crescent strikes and how often, what stops them,
 * what it costs, and what is left of it broken off in the middle.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class BladeEclipseGameTest {

    private static final float PASS = BladeEclipse.PASS_DAMAGE;
    private static final float BITE = BladeEclipse.BITE_DAMAGE;
    private static final float BURST = BladeEclipse.BURST_DAMAGE;

    private BladeEclipseGameTest() {}

    private static WeaponYard yard(GameTestHelper helper) {
        WeaponYard yard = new WeaponYard(helper, HeldWeapons.ZUIJIN);
        assertTrue(helper, "the skill given", yard.system.abilityNamed(BladeEclipse.ID) != null);
        return yard;
    }

    private static int handle(AbilitySystemComponent system) {
        return system.abilityNamed(BladeEclipse.ID).handle();
    }

    private static float cooldown(AbilitySystemComponent system) {
        return system.cooldownTimeRemaining(handle(system)).remaining();
    }

    /** The first goes to who is ahead and cuts on, the second goes there too and bursts; paid for, and not again soon. */
    @GameTest(template = "empty", batch = "zuijin_eclipse", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theFirstCutsOnUntilTheSecondBursts(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        Pig target = yard.pig(6);
        Pig beside = yard.pig(6);
        beside.setPos(beside.position().add(2.7, 0, 0));
        Pig behind = yard.pig(-3);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BladeEclipse.INPUT);
                assertTrue(helper, "⭐ begun", yard.plays(BladeEclipse.MONTAGE));
                assertEq(helper, "⭐ paid for", Stamina.MAX - BladeEclipse.COST, stamina(yard.system), 1e-3);
                assertEq(helper, "⭐ not again for", BladeEclipse.COOLDOWN, cooldown(yard.system), 0.11);
            }
            if (t == 45) {
                assertTrue(helper, "⭐ over", !yard.system.isAbilityActive(BladeEclipse.ID));
                yard.tap(BladeEclipse.INPUT);
                assertTrue(helper, "⭐ not again yet", !yard.system.isAbilityActive(BladeEclipse.ID));
            }
            if (t < 60) {
                return false;
            }
            List<Float> blows = yard.blowsOn(target);
            int bites = Collections.frequency(blows, BITE);
            assertTrue(helper, "⭐ bitten a few times: " + blows, bites >= 2 && bites <= 4);
            assertEq(helper, "⭐ gone into, bitten, gone into again and the burst", 3 + bites, blows.size());
            assertEq(helper, "⭐ the first of it", PASS, blows.getFirst(), 1e-3);
            assertEq(helper, "⭐ the end of it", List.of(PASS, BURST), blows.subList(1 + bites, 3 + bites));
            assertEq(helper, "⭐ who is near, the burst alone", List.of(BURST), yard.blowsOn(beside));
            assertEq(helper, "⭐ nobody behind", List.of(), yard.blowsOn(behind));
            assertTrue(helper, "⭐ nothing left in the air", yard.flying(EclipseComponent.class) == 0);
            return true;
        });
    }

    /** Whoever stands on the way is gone through, once by each, and it goes on. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_way", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void whoIsOnTheWayIsStruckOnce(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        Pig near = yard.pig(4);
        Pig far = yard.pig(11);
        Vec3 from = yard.body.getEyePosition();
        Vec3 at = far.getBoundingBox().getCenter();
        yard.everyTick(t -> {
            if (t == 0) {
                EclipseComponent.cut(yard.body, 1, from, at, null, 0f);
            }
            if (t < 30) {
                return false;
            }
            assertEq(helper, "⭐ on the way", List.of(PASS), yard.blowsOn(near));
            assertEq(helper, "⭐ at its end", List.of(PASS, BURST), yard.blowsOn(far));
            assertEq(helper, "⭐ not who sent it", List.of(), yard.blowsOn(yard.body));
            return true;
        });
    }

    /** It follows who it was sent to, and one sent to somebody who is gone ends where they were. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_after", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void itFollowsWhoItWasSentTo(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        Pig target = yard.pig(8);
        Vec3 from = yard.body.getEyePosition();
        Vec3 aside = new Vec3(4, 0, 0);
        yard.everyTick(t -> {
            if (t == 0 || t == 40) {
                EclipseComponent.cut(yard.body, 1, from,
                        EclipseComponent.on(target, target.getBoundingBox().getCenter()), target, 0f);
            }
            if (t == 1) {
                target.setPos(target.position().add(aside));
            }
            if (t == 39) {
                assertEq(helper, "⭐ found where it went", List.of(PASS, BURST), yard.blowsOn(target));
            }
            if (t == 41) {
                target.discard();
            }
            if (t < 70) {
                return false;
            }
            assertTrue(helper, "⭐ the other one over as well", yard.flying(EclipseComponent.class) == 0);
            return true;
        });
    }

    /** They stop this side of a wall, and their burst does not reach through it. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_wall", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aWallStopsThem(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        Pig hidden = yard.pig(7);
        yard.across(5, Blocks.STONE);
        double wall = helper.absoluteVec(new Vec3(0, 0, Math.floor(WeaponYard.STAND.z + 5))).z;
        double[] farthest = {Double.NEGATIVE_INFINITY};
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BladeEclipse.INPUT);
            }
            Vec3 now = yard.where(EclipseComponent.class);
            if (now != null) {
                farthest[0] = Math.max(farthest[0], now.z);
            }
            if (t < 60) {
                return false;
            }
            yard.across(5, Blocks.AIR);
            assertTrue(helper, "one was seen to fly", farthest[0] > yard.body.getZ() - 1);
            assertTrue(helper, "⭐ this side of it: " + (wall - farthest[0]), farthest[0] < wall);
            assertEq(helper, "⭐ nobody behind it is hurt", List.of(), yard.blowsOn(hidden));
            return true;
        });
    }

    /** Dashed out of between the two cuts, the first crescent goes on alone and is gone in time; no burst. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_off", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void brokenOffTheFirstGoesOnAlone(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        Pig target = yard.pig(6);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BladeEclipse.INPUT);
            }
            if (t == 10) {
                assertTrue(helper, "the first let go", yard.flying(EclipseComponent.class) == 1);
                yard.tap(BladeMoves.DODGE_INPUT);
                assertTrue(helper, "⭐ dashed out of it", yard.plays(BladeMoves.DASH_MONTAGE)
                        && !yard.system.isAbilityActive(BladeEclipse.ID));
            }
            if (t < 50) {
                return false;
            }
            List<Float> blows = yard.blowsOn(target);
            int bites = Collections.frequency(blows, BITE);
            assertTrue(helper, "⭐ still bitten: " + blows, bites >= 2);
            assertEq(helper, "⭐ and no more than that", 1 + bites, blows.size());
            assertTrue(helper, "⭐ gone", yard.flying(EclipseComponent.class) == 0);
            assertTrue(helper, "⭐ spent all the same", cooldown(yard.system) > 0f);
            return true;
        });
    }

    /** Not in the air, and nothing is spent on trying; nor without the stamina. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_not", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void notInTheAirNorOutOfBreath(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.body.setPos(yard.body.position().add(0, 5, 0));
                yard.body.setOnGround(false);
            }
            if (t == 3) {
                yard.tap(BladeEclipse.INPUT);
                assertTrue(helper, "⭐ not in the air", !yard.system.isAbilityActive(BladeEclipse.ID));
                assertEq(helper, "⭐ nothing spent", Stamina.MAX, stamina(yard.system), 1e-3);
            }
            if (t == 50) {
                assertTrue(helper, "⭐ nor once it has landed", cooldown(yard.system) <= 0f);
                yard.system.attributes().setBase(AttributeSets.STAMINA, BladeEclipse.COST - 10f);
                yard.tap(BladeEclipse.INPUT);
                assertTrue(helper, "⭐ not without the stamina", !yard.system.isAbilityActive(BladeEclipse.ID));
            }
            return t >= 55;
        });
    }

    /** A blow of the string goes on into it, and it goes on into a blow. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_string", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theStringGoesIntoItAndOutOfIt(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BladeMoves.ATTACK_INPUT);
            }
            if (t == 7) {
                yard.tap(BladeEclipse.INPUT);
            }
            if (t == 12) {
                assertTrue(helper, "⭐ out of the blow", yard.plays(BladeEclipse.MONTAGE));
            }
            if (t == 12 + 16) {
                yard.tap(BladeMoves.ATTACK_INPUT);
            }
            if (t == 12 + 24) {
                assertTrue(helper, "⭐ and into the next", yard.plays(BladeMoves.montage(BladeMoves.REND)));
            }
            return t >= 12 + 24;
        });
    }

    /** What a client says of it: nobody it may not aim at, no farther than it flies, no more than two. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_told", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aClientIsBelievedWithinReason(GameTestHelper helper) {
        WeaponYard yard = yard(helper);
        ServerPlayer player = barePlayer(helper);
        yard.others.add(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
        player.doTick();
        settle(player);
        Pig behind = yard.pig(-6);
        AbilitySystemComponent system = AbilitySystems.of(player);
        PredictionKey key = new PredictionKey(1_400, 0, false);
        Vec3 from = player.getEyePosition();
        int[] most = {0};
        double[] farthest = {0};
        yard.everyTick(t -> {
            player.doTick();
            if (t == 0) {
                system.serverTryActivateAbility(handle(system), true, key, null);
            }
            if (t == 8 || t == 16 || t == 18) {
                assertTrue(helper, "still at it", system.isAbilityActive(BladeEclipse.ID));
                system.serverSetReplicatedTargetData(handle(system), key,
                        TargetDataHandle.of(new AimedOrder(from, from.add(0, 0, 500), 0f, 0, behind)),
                        GameplayTag.NONE, new PredictionKey(1_401 + t, 0, false));
            }
            most[0] = Math.max(most[0], yard.flying(EclipseComponent.class));
            Vec3 now = yard.where(EclipseComponent.class);
            farthest[0] = now == null ? farthest[0] : Math.max(farthest[0], now.distanceTo(from));
            if (t < 70) {
                return false;
            }
            assertEq(helper, "⭐ two at the most", BladeEclipse.CRESCENTS, most[0]);
            assertTrue(helper, "⭐ no farther than they fly: " + farthest[0], farthest[0] <= BladeEclipse.REACH + 0.1);
            assertEq(helper, "⭐ not to who is behind", List.of(), yard.blowsOn(behind));
            return true;
        });
    }

    /** The dragon, in all its parts, is struck once by each blow of it. */
    @GameTest(template = "empty", batch = "zuijin_eclipse_dragon", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void theDragonIsOneBody(GameTestHelper helper) {
        Vec3 middle = DreadmawGameTest.floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = DreadmawGameTest.dragon(helper, middle);
        Pig body = wear(helper, helper.absolutePos(BlockPos.ZERO).getCenter(), HeldWeapons.ZUIJIN);
        body.setPos(DreadmawGameTest.place(middle, 0, 20, 0));
        Ear ear = new Ear();
        DreadmawGameTest.everyTick(helper, dragon, List.<Entity>of(body), middle, t -> {
            try {
                if (t == 5) {
                    DreadmawGameTest.standsStill(dragon);
                }
                if (t == 30 || t == 70) {
                    ear.forget();
                    Vec3 head = DreadmawGameTest.headOf(dragon);
                    EclipseComponent.cut(body, t == 30 ? 0 : 1, head.add(0, 1, -7),
                            EclipseComponent.on(dragon, head), dragon, 0f);
                }

                if (t == 69) {
                    int blows = ear.blowsOn(dragon).size();
                    assertTrue(helper, "⭐ gone into and bitten: " + ear.blowsOn(dragon), blows >= 3 && blows <= 5);
                }
                if (t < 100) {
                    return false;
                }
                assertEq(helper, "⭐ gone into, and the burst: " + ear.blowsOn(dragon), 2, ear.blowsOn(dragon).size());
                ear.close();
                return true;
            } catch (RuntimeException | AssertionError e) {
                ear.close();
                throw e;
            }
        });
    }
}
