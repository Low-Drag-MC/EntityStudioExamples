package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.attributes.AttributeContainer;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.warp.WarpTarget;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.StandardEffects;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BladeAim;
import com.lowdragmc.esexamples.cinderfall.BladeEclipse;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
// a constant, inlined: the class, which builds the assets on the client, is not loaded here
import com.lowdragmc.esexamples.cinderfall.dev.BladeMoveAssets;
import com.lowdragmc.esexamples.test.ExampleTests;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;

/**
 * The blade's moves on the server ({@link BladeMoves}), tick by tick: which blow a press starts with, the string's
 * windows and where each blow goes, the charge and the crack a full one splits the ground with, what may cut what, the
 * guard's share of a blow, its parry and the riposte after it, the dash's untouchable start and its stamina, a blow
 * landing once a body; on a player, the blade giving its moves and taking them back, and Minecraft's own click dealing
 * nothing.
 *
 * <p>The moves are played by a body no player steers wearing the built-in player and the blade, its keys pressed as the
 * input tags their actions carry: a player's moves start on the player's client, which a GameTest has none of, and a
 * press of a player's key on the server starts nothing. The moves, their files and their rules are the same; the
 * player's own path, its client playing ahead of the server, is {@code es_examples_cinderfall_combat}'s and the
 * multiplayer scenarios'. Times are server ticks from the press, a twentieth of a second each, by which the montages
 * advance. Not covered here: the keys themselves, the hold of a blow in what it strikes, what is seen and heard.
 *
 * <p>Each test in a batch of its own: a swing reaches three blocks, and a neighbouring test's body would be in it.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class BladeMovesGameTest {

    /** Where the body stands in the test's area, facing south (+Z): its front. */
    private static final Vec3 STAND = new Vec3(2.5, 2, 1.5);

    private static final float TICK = 0.05f;

    /** A blow on the body, from a pig: no difficulty scales it, as it does a blow on a player. */
    private static final float BLOW = 10f;

    // as in the montages, seconds into each: from when the next blow goes on, and the last a press for it counts
    private static final float REND_CANCEL = 0.40f;
    private static final float REND_NEXT_TO = 0.72f;
    private static final float REVERSE_CANCEL = 0.39f;
    private static final float WHIRL_CANCEL = 0.66f;
    private static final float WHIRL_NEXT_FROM = 0.20f;
    private static final float CRASH_CANCEL = 0.86f;
    private static final float DROP_CANCEL = 0.74f;
    /** Until when the rend's blade goes through, and from when. */
    private static final float REND_CUTS = 0.17f;

    private static final float REND_THROUGH = 0.30f;

    private BladeMovesGameTest() {}

    // ---- holding it

    private static final List<String> ALL_MOVES =
            List.of(BladeMoves.MOVES, BladeMoves.GUARD, BladeMoves.GUARD_HIT, BladeMoves.DODGE, BladeMoves.DRAW);

    /**
     * Held, the blade gives the player its five moves and its keys, the stamina they spend beside it ({@link Fighters},
     * which outlasts it); given away, its moves are taken back.
     */
    @GameTest(template = "empty", batch = "zuijin_grants")
    @PrefixGameTestTemplate(false)
    public static void theBladeGivesItsMovesAndTakesThemBackPutAway(GameTestHelper helper) {
        ServerPlayer player = wield(helper);
        AbilitySystemComponent system = AbilitySystems.of(player);
        for (String move : ALL_MOVES) {
            assertTrue(helper, "⭐ held: " + move + " given", system.abilityNamed(move) != null);
        }
        assertEq(helper, "⭐ stamina full", Stamina.MAX, stamina(system), 1e-4);
        PrefabInstance blade = ESEntityRuntime.instance(player, HeldWeapons.MOUNT);
        InputContextComponent keys = blade == null ? null : blade.root().getComponent(InputContextComponent.class);
        assertTrue(helper, "⭐ its keys with it", keys != null
                && keys.contextRef().endsWith("input/zuijin.es_input_context.nbt)"));

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.doTick();
        settle(player);
        assertTrue(helper, "put away", ESEntityRuntime.instance(player, HeldWeapons.MOUNT) == null);
        for (String move : ALL_MOVES) {
            assertTrue(helper, "⭐ put away: " + move + " taken back", system.abilityNamed(move) == null);
        }
        leave(helper, player);
        helper.succeed();
    }

    /**
     * Taken off in the middle of a move — the guard, held — the blade takes the move back with everything else, and
     * what the move held with it: the body is not left guarding.
     */
    @GameTest(template = "empty", batch = "zuijin_taken_off", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void takenOffMidMoveTheMoveGoesWithIt(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 20) {
                assertTrue(helper, "the guard up", system.isAbilityActive(BladeMoves.GUARD)
                        && system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING)
                        && system.hasTag(EsGameplayTags.STATE_ACTING));
                IESEntity.of(body).removeESMount(HeldWeapons.MOUNT);
            }
            if (t == 21) {
                assertTrue(helper, "taken off", ESEntityRuntime.instance(body, HeldWeapons.MOUNT) == null);
                for (String move : ALL_MOVES) {
                    assertTrue(helper, "⭐ taken off: " + move + " taken back", system.abilityNamed(move) == null);
                }
                assertTrue(helper, "⭐ the guard over", !system.hasTag(EsGameplayTags.STATE_ACTING));
                assertTrue(helper, "its montage going", active(body) == null);
            }
            // a montage's windows stay open as it blends out, its 0.25 s
            if (t == 21 + 10) {
                assertTrue(helper, "⭐ nothing it held left: " + system.ownedTags(),
                        !system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
                return true;
            }
            return false;
        });
    }

    /** Given, the blade is drawn without being asked; the first press is a blow all the same, the drawing cut. */
    @GameTest(template = "empty", batch = "zuijin_draw")
    @PrefixGameTestTemplate(false)
    public static void theBladeIsDrawnByItselfAndAPressCutsIt(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        everyTick(helper, body, t -> {
            if (t == 0) {
                assertEq(helper, "⭐ drawn by itself", BladeMoves.DRAW_MONTAGE, ref(body));
                assertTrue(helper, "not a move that keeps others back", !system.hasTag(EsGameplayTags.STATE_ACTING));
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 1) {
                assertEq(helper, "⭐ the press: the first blow, at once", rend(), ref(body));
                return true;
            }
            return false;
        });
    }

    // ---- the string

    /**
     * Pressed inside a blow's window, the next comes at the blow's cancel point, not before; four blows, and round
     * again.
     */
    @GameTest(template = "empty", batch = "zuijin_string", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void pressedInTimeTheStringGoesOnAtTheCancelPoint(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        List<String> string = Stream.of(BladeMoves.REND, BladeMoves.REVERSE, BladeMoves.WHIRL, BladeMoves.CRASH,
                BladeMoves.REND).map(BladeMoves::montage).toList();
        float[] cancels = {REND_CANCEL, REVERSE_CANCEL, WHIRL_CANCEL, CRASH_CANCEL};
        Seen seen = new Seen();
        everyTick(helper, body, t -> {
            seen.look(body, t);
            // a third of a second into each: in its window, before its cancel point
            if (t == 0 || seen.since(t) == 7 && seen.names.size() < string.size()) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (seen.names.size() < string.size()) {
                return false;
            }
            assertEq(helper, "⭐ the string, and round again", string, seen.names);
            for (int i = 0; i < cancels.length; i++) {
                int took = seen.from.get(i + 1) - seen.from.get(i);
                int cancel = (int) (cancels[i] / TICK + 1e-3);
                assertTrue(helper, "⭐ blow " + (i + 1) + " goes on at its cancel point, " + cancel + " ticks in: "
                        + took, took >= cancel && took <= cancel + 2);
            }
            return true;
        });
    }

    /** Pressed before the blow's window, nothing: a double click is not two blows ahead. */
    @GameTest(template = "empty", batch = "zuijin_early", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void pressedBeforeTheWindowIsNothing(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Seen seen = new Seen();
        everyTick(helper, body, t -> {
            seen.look(body, t);
            boolean toWhirl = seen.names.size() < 3 && seen.since(t) == 4;
            boolean early = seen.names.size() == 3 && seen.since(t) == 1;
            if (t == 0 || toWhirl || early) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (seen.names.size() == 3 && seen.since(t) == 1) {
                assertEq(helper, "the whirl", BladeMoves.montage(BladeMoves.WHIRL), ref(body));
                assertTrue(helper, "before its window", active(body).position() < WHIRL_NEXT_FROM);
            }
            if (seen.names.size() == 3 && !system.isAbilityActive(BladeMoves.MOVES)) {
                return true;
            }
            assertTrue(helper, "⭐ nothing after the whirl: " + seen.names, seen.names.size() <= 3);
            return false;
        });
    }

    /** Pressed after a blow's window, still in its recovery: the string starts over, at once. */
    @GameTest(template = "empty", batch = "zuijin_late", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void pressedLateTheStringStartsOver(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        int late = ticks(REND_NEXT_TO) + 3;
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == late) {
                assertTrue(helper, "past its window, in its recovery",
                        rend().equals(ref(body)) && active(body).position() > REND_NEXT_TO);
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == late + 2) {
                assertTrue(helper, "⭐ the first blow from its start",
                        rend().equals(ref(body)) && active(body).position() < 0.2f);
                return true;
            }
            return false;
        });
    }

    /** Pressed once: the blow, its recovery, over; the body free to act again. */
    @GameTest(template = "empty", batch = "zuijin_one", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void pressedOnceItIsOneBlow(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 18) {
                assertEq(helper, "the recovery, long after its cancel point", rend(), ref(body));
            }
            if (t == ticks(1.30f) + 3) {
                assertTrue(helper, "⭐ over", !system.isAbilityActive(BladeMoves.MOVES)
                        && active(body) == null
                        && !system.hasTag(EsGameplayTags.STATE_ACTING));
                return true;
            }
            return false;
        });
    }

    /**
     * The string's four blows on one body in front of it: each lands once, the whirl once a round, at its own number,
     * however many ticks its blade sweeps through the body.
     */
    @GameTest(template = "empty", batch = "zuijin_once", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void eachBlowLandsOnceABody(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Blows blows = new Blows(target(helper, 2.25));
        Seen seen = new Seen();
        everyTick(helper, body, t -> {
            blows.look();
            seen.look(body, t);
            if (t == 0 || seen.names.size() < 4 && seen.since(t) == 5) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (seen.names.size() == 4 && seen.since(t) == ticks(1.2f)) {
                assertEq(helper, "⭐ five blows, one a swing", List.of(BladeMoves.REND_DAMAGE, BladeMoves.REVERSE_DAMAGE,
                        BladeMoves.WHIRL_DAMAGE, BladeMoves.WHIRL_DAMAGE, BladeMoves.CRASH_DAMAGE), blows.rounded());
                return true;
            }
            return false;
        });
    }

    /** A zombie at arm's length strikes; from the string's first blow to the end of what its last leaves, it does not. */
    @GameTest(template = "empty", batch = "zuijin_stagger", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void whatTheStringStrikesDoesNotStrikeBack(GameTestHelper helper) {
        Difficulty before = helper.getLevel().getDifficulty();
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, STAND.add(0, 0, 1.6));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        zombie.setHealth(100);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setTarget(body);
        Blows dealt = new Blows(zombie);
        Seen seen = new Seen();
        int begins = 60;
        int[] at = {-1, -1};
        int[] taken = {0, 0, 0};
        everyTick(helper, body, t -> {
            dealt.look();
            if (t >= begins) {
                seen.look(body, t);
            }
            if (dealt.seen.isEmpty()) {
                // it walks about them otherwise, and out of the blade's way
                zombie.moveTo(body.getX(), body.getY(), body.getZ() + 1.4, 180f, 0f);
            }
            if (body.getHealth() < body.getMaxHealth()) {
                body.setHealth(body.getMaxHealth());
                boolean staggered = at[1] < 0 || BodyTags.has(zombie, EsGameplayTags.STATE_CC_STAGGERED);
                taken[at[0] < 0 ? 0 : staggered ? 1 : 2]++;
            }
            if (t == begins || t > begins && seen.names.size() < 4 && seen.since(t) == 5) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (!dealt.seen.isEmpty() && at[0] < 0) {
                at[0] = t;
            }
            if (dealt.seen.size() == 5 && at[1] < 0) {
                at[1] = t;
            }
            if (t < begins + 220) {
                return false;
            }
            zombie.discard();
            helper.getLevel().getServer().setDifficulty(before, true);
            assertEq(helper, "the string lands: " + dealt.seen, 5, dealt.seen.size());
            assertTrue(helper, "it strikes, left alone: " + taken[0], taken[0] > 0);
            assertEq(helper, "⭐ struck, it does not", 0, taken[1]);
            assertTrue(helper, "⭐ and then does again: " + taken[2], taken[2] > 0);
            return true;
        });
    }

    // ---- which blow, and where it goes

    /** Pressed running, or in the end of a dash: the lunge. */
    @GameTest(template = "empty", batch = "zuijin_lunge", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void runningOrOutOfADashItLunges(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 from = body.position();
        int dash = 40;
        everyTick(helper, body, t -> {
            if (t == 0) {
                body.setSprinting(true);
                tap(system, BladeMoves.ATTACK_INPUT);
                body.setSprinting(false);
            }
            if (t == 1) {
                assertEq(helper, "⭐ running: the lunge", BladeMoves.montage(BladeMoves.LUNGE), ref(body));
                assertTrue(helper, "⭐ no longer held as running", !system.hasTag(BladeMoves.RUNNING));
            }
            if (t == 9) {
                assertEq(helper, "⭐ which goes far", BladeMoves.STEPS.get(BladeMoves.LUNGE).way(),
                        body.getZ() - from.z, 0.25);
            }
            if (t == dash - 5) {
                assertTrue(helper, "over", !system.isAbilityActive(BladeMoves.MOVES));
                Vec3 back = helper.absoluteVec(STAND);
                body.moveTo(back.x, back.y, back.z, 0f, 0f);
            }
            if (t == dash) {
                tap(system, BladeMoves.DODGE_INPUT);
            }
            if (t == dash + 2) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == dash + 5) {
                assertEq(helper, "⭐ in its start the dash is not cut", BladeMoves.DASH_MONTAGE, ref(body));
            }
            if (t == dash + ticks(BladeMoveAssets.DASH_CUT_FROM) + 2) {
                assertEq(helper, "⭐ then the lunge out of it", BladeMoves.montage(BladeMoves.LUNGE), ref(body));
                return true;
            }
            return false;
        });
    }

    /** Pressed off the ground: the cut in the air. A step up from the ground is not off it. */
    @GameTest(template = "empty", batch = "zuijin_air", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void offTheGroundItCutsInTheAir(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Vec3 at = helper.absoluteVec(STAND);
        everyTick(helper, body, t -> {
            if (t == 0) {
                body.moveTo(at.x, at.y + 0.5, at.z, 0f, 0f);
                body.setOnGround(false);
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 1) {
                assertEq(helper, "⭐ half a block up: still the string's", rend(), ref(body));
            }
            if (t == 40) {
                assertTrue(helper, "over", !system.isAbilityActive(BladeMoves.MOVES));
                body.moveTo(at.x, at.y + 2, at.z, 0f, 0f);
                body.setOnGround(false);
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 41) {
                assertEq(helper, "⭐ off the ground: the air's", BladeMoves.montage(BladeMoves.AIR), ref(body));
                assertTrue(helper, "no longer held as off it", !system.hasTag(BladeMoves.AIRBORNE));
                return true;
            }
            return false;
        });
    }

    /**
     * An enemy a little aside of the way: the blow turns to it and steps up to where the blade reaches it. A body that
     * means no harm there is not turned to.
     */
    @GameTest(template = "empty", batch = "zuijin_aim", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aBlowTurnsToAnEnemyNearTheWayAndStepsUpToIt(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 start = body.position();
        // to the left of straight ahead, and near enough to be stepped up to
        Vec3 aside = Vec3.directionFromRotation(0f, -35f).scale(3.2);
        Pig harmless = steady(helper.spawn(EntityType.PIG, STAND.add(aside)));
        Blows onHarmless = new Blows(harmless);
        Zombie[] zombie = {null};
        Blows[] onZombie = {null};
        everyTick(helper, body, t -> {
            onHarmless.look();
            if (onZombie[0] != null) {
                onZombie[0].look();
            }
            if (t == 0) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == ticks(REND_CANCEL)) {
                assertEq(helper, "⭐ not to one that means no harm", 0f, aimed(body, start), 1f);
                assertTrue(helper, "and not struck: " + onHarmless.seen, onHarmless.seen.isEmpty());
                assertEq(helper, "⭐ its own step", BladeMoves.STEPS.get(BladeMoves.REND).way(),
                        body.getZ() - start.z, 0.15);
            }
            if (t == 40) {
                harmless.discard();
                body.moveTo(start.x, start.y, start.z, 0f, 0f);
                zombie[0] = helper.spawn(EntityType.ZOMBIE, STAND.add(aside));
                zombie[0].setNoAi(true);
                zombie[0].getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
                zombie[0].getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
                zombie[0].setHealth(100);
                zombie[0].setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                onZombie[0] = new Blows(zombie[0]);
            }
            if (t == 42) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 44) {
                assertEq(helper, "⭐ aimed at the enemy", -35f, aimed(body, start), 4f);
            }
            if (t == 42 + ticks(REND_CANCEL)) {
                assertEq(helper, "⭐ stepped up to where the blade reaches it", 1.5,
                        zombie[0].position().distanceTo(body.position()) - zombie[0].getBbWidth() / 2, 0.35);
                assertEq(helper, "⭐ and struck it", 1, onZombie[0].seen.size());
                zombie[0].discard();
                return true;
            }
            return false;
        });
    }

    /** The yaw its Turn Window is told, asked from {@code from}: a body nothing steers, as these, is not turned by it. */
    private static float aimed(Entity body, Vec3 from) {
        WarpTarget aim = ESEntityRuntime.find(body, MotionWarpingComponent.class).findWarpTarget(BladeAim.AIM);
        return (float) Math.toDegrees(Mth.atan2(from.x - aim.x(), aim.z() - from.z));
    }

    /** What no blow would strike is not turned to: an enemy behind a wall, and one of its own side. */
    @GameTest(template = "empty", batch = "zuijin_aim_past", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aBlowIsNotAimedThroughAWallNorAtAFriend(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 start = body.position();
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, STAND.add(Vec3.directionFromRotation(0f, -35f).scale(4)));
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        BlockPos wall = BlockPos.containing(STAND.add(0, 0, 2));
        Scoreboard board = helper.getLevel().getScoreboard();
        PlayerTeam side = board.addPlayerTeam("zuijin_aim_past");
        Runnable clear = () -> {
            zombie.discard();
            board.removePlayerTeam(side);
        };
        for (int x = -1; x <= 4; x++) {
            for (int y = 0; y < 3; y++) {
                helper.setBlock(wall.offset(x, y, 0), Blocks.STONE);
            }
        }
        everyTick(helper, body, t -> {
            try {
                if (t == 0 || t == 40 || t == 80) {
                    body.moveTo(start.x, start.y, start.z, 0f, 0f);
                    tap(system, BladeMoves.ATTACK_INPUT);
                }
                if (t == 1) {
                    assertEq(helper, "⭐ not through the wall", 0f, aimed(body, start), 1f);
                }
                if (t == 30) {
                    for (int x = -1; x <= 4; x++) {
                        for (int y = 0; y < 3; y++) {
                            helper.setBlock(wall.offset(x, y, 0), Blocks.AIR);
                        }
                    }
                    board.addPlayerToTeam(body.getScoreboardName(), side);
                    board.addPlayerToTeam(zombie.getScoreboardName(), side);
                }
                if (t == 41) {
                    assertEq(helper, "⭐ not to one of its own side", 0f, aimed(body, start), 1f);
                }
                if (t == 70) {
                    board.removePlayerFromTeam(zombie.getScoreboardName(), side);
                }
                if (t == 81) {
                    assertEq(helper, "to it, neither hidden nor a friend", -35f, aimed(body, start), 4f);
                    clear.run();
                    return true;
                }
                return false;
            } catch (GameTestAssertException e) {
                clear.run();
                throw e;
            }
        });
    }

    // ---- the charge

    /** The key kept down is a blow, then a charge; let go before it is full, the drop, the ground whole. */
    @GameTest(template = "empty", batch = "zuijin_charge_short", timeoutTicks = 160)
    @PrefixGameTestTemplate(false)
    public static void aShortChargeIsADrop(GameTestHelper helper) {
        charged(helper, 4, false);
    }

    /** Kept down for longer than a full charge takes, and on: charging the while; let go, the full drop, at once. */
    @GameTest(template = "empty", batch = "zuijin_charge_long", timeoutTicks = 220)
    @PrefixGameTestTemplate(false)
    public static void aLongChargeSplitsTheGround(GameTestHelper helper) {
        charged(helper, 60, true);
    }

    /**
     * Kept down {@code held} ticks into the charge, let go: the drop, once, on the body in front; a full one splits the
     * ground, and any other does not.
     */
    private static void charged(GameTestHelper helper, int held, boolean full) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Blows blows = new Blows(target(helper, 2.5));
        String drop = BladeMoves.montage(full ? BladeMoves.FULL_DROP : BladeMoves.DROP);
        Seen seen = new Seen();
        int[] letGo = {-1};
        boolean[] split = {false};
        everyTick(helper, body, t -> {
            blows.look();
            seen.look(body, t);
            split[0] |= rift(helper) != null;
            if (t == 0) {
                hold(system, BladeMoves.ATTACK_INPUT);
            }
            int charge = seen.at(BladeMoves.montage(BladeMoves.CHARGE));
            if (charge < 0) {
                assertTrue(helper, "⭐ the charge, as the first blow could go on: " + seen.names, t <= 11);
                return false;
            }
            int dropped = seen.at(drop);
            if (dropped < 0) {
                if (t > charge + 1) {
                    assertTrue(helper, "⭐ charging the while, at " + (t - charge),
                            system.hasTag(EsGameplayTags.STATE_CHARGING));
                }
                if (t == charge + held) {
                    system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
                    letGo[0] = t;
                }
                // short of the wind-up's end the drop waits for the pose it starts in
                int waits = full ? 1 : Math.max(1, ticks(BladeMoveAssets.CHARGE_WINDUP) - held);
                assertTrue(helper, "⭐ the drop as it is let go: " + seen.names,
                        letGo[0] < 0 || t <= letGo[0] + waits + 1);
                assertTrue(helper, "nothing split before", !split[0]);
                return false;
            }
            if (t == dropped + ticks(DROP_CANCEL)) {
                assertTrue(helper, "no longer charging", !system.hasTag(EsGameplayTags.STATE_CHARGING));
                assertEq(helper, "⭐ the first blow, then the drop",
                        List.of(BladeMoves.REND_DAMAGE, full ? BladeMoves.FULL_DROP_DAMAGE : BladeMoves.DROP_DAMAGE),
                        blows.rounded());
                assertTrue(helper, full ? "⭐ the ground split" : "⭐ the ground whole", split[0] == full);
                return true;
            }
            return false;
        });
    }

    /** Kept down out of any blow of the string, it is a charge; and again out of the drop. */
    @GameTest(template = "empty", batch = "zuijin_charge_again", timeoutTicks = 260)
    @PrefixGameTestTemplate(false)
    public static void anyBlowTurnsToAChargeWithTheKeyKeptDown(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        String charge = BladeMoves.montage(BladeMoves.CHARGE);
        String drop = BladeMoves.montage(BladeMoves.DROP);
        Seen seen = new Seen();
        everyTick(helper, body, t -> {
            seen.look(body, t);
            int count = seen.names.size();
            int since = seen.since(t);
            if (t == 0) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t > 0 && count == 1 && since == 4) {
                hold(system, BladeMoves.ATTACK_INPUT); // the reverse cut, and on: a charge out of that
            }
            if (count == 3 && since == 3) {
                system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
            }
            if (count == 4 && since == 2) {
                assertEq(helper, "⭐ out of the second blow", List.of(rend(), BladeMoves.montage(BladeMoves.REVERSE),
                        charge, drop), seen.names);
                hold(system, BladeMoves.ATTACK_INPUT);
            }
            if (count == 5) {
                assertEq(helper, "⭐ and out of the drop", charge, seen.names.getLast());
                system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
                return true;
            }
            return false;
        });
    }

    // ---- the crack

    /** The middles of the crack's three parts, blocks from where it starts: they run 5.5 on, 1.83 each. */
    private static final double CRACK_FIRST_PART = 0.9;

    private static final double CRACK_SECOND_PART = 2.75;
    private static final double CRACK_THIRD_PART = 4.6;

    /** Seconds each part of the crack stays, and between one part opening and the next: as its FX. */
    private static final float CRACK_PART_LIFE = 2.15f;

    private static final float CRACK_STEP = 0.1f;

    /**
     * A full drop splits the ground where the blade lands: the crack's parts open one after another along it, its
     * first, then its third two steps later; a body standing on it is hurt as it comes in and every half second while
     * it stays, until its part of the crack is gone; whoever split it is not, standing on it; then it goes.
     */
    @GameTest(template = "empty", batch = "zuijin_rift", timeoutTicks = 260)
    @PrefixGameTestTemplate(false)
    public static void aFullDropSplitsTheGroundHurtingWhoStandsOnIt(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        TimedBlows near = new TimedBlows(target(helper, 0));
        TimedBlows far = new TimedBlows(target(helper, 0));
        aside(helper, near.blows.struck);
        aside(helper, far.blows.struck);
        TimedBlows wielder = new TimedBlows(body);
        int[] split = {-1};
        Vec3[] from = {null};
        everyTick(helper, body, t -> {
            near.look(t);
            far.look(t);
            wielder.look(t);
            if (t == 0) {
                hold(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == FULLY_CHARGED) {
                system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
            }
            if (split[0] < 0) {
                Entity crack = rift(helper);
                if (crack == null) {
                    assertTrue(helper, "the ground split as the drop's blade lands", t < FULLY_CHARGED + 12);
                    return false;
                }
                split[0] = t;
                from[0] = crack.position();
                assertEq(helper, "⭐ split by the full drop", BladeMoves.montage(BladeMoves.FULL_DROP), ref(body));
                assertEq(helper, "⭐ where its blade lands", -BladeMoves.RIFT_AT.z(), from[0].z - body.getZ(), 0.25);
                onTheCrack(near.blows.struck, from[0], CRACK_FIRST_PART);
                onTheCrack(far.blows.struck, from[0], CRACK_THIRD_PART);
            }
            int since = t - split[0];
            if (since == 12) {
                // the drop past its swing: whoever split it, standing on it from here
                onTheCrack(body, from[0], CRACK_SECOND_PART);
            }
            if (since == 22) {
                double ground = helper.absoluteVec(STAND).y;
                assertTrue(helper, "all three standing on the crack", Math.abs(body.getY() - ground) < 0.1
                        && Math.abs(body.getZ() - from[0].z - CRACK_SECOND_PART) < 0.7
                        && Math.abs(near.blows.struck.getY() - ground) < 0.1
                        && Math.abs(far.blows.struck.getY() - ground) < 0.1);
            }
            int lasts = ticks(2 * CRACK_STEP + CRACK_PART_LIFE);
            if (since == lasts + 3) {
                assertTrue(helper, "⭐ the crack gone with its last part", rift(helper) == null);
            }
            if (since == lasts + 20) {
                assertTrue(helper, "⭐ the first part hurts at once, and each half second on: " + near,
                        near.seen.size() >= 4
                                && near.allOf(BladeMoves.RIFT_DAMAGE)
                                && near.ticks.get(0) - split[0] <= 3
                                && near.apartAtLeast(ticks(BladeMoves.RIFT_PERIOD)));
                assertTrue(helper, "⭐ the third two steps after: " + far + " after " + near,
                        far.seen.size() >= 4
                                && far.allOf(BladeMoves.RIFT_DAMAGE)
                                && far.ticks.get(0) - near.ticks.get(0) >= ticks(2 * CRACK_STEP) - 2
                                && far.ticks.get(0) - near.ticks.get(0) <= ticks(2 * CRACK_STEP) + 1
                                && far.apartAtLeast(ticks(BladeMoves.RIFT_PERIOD)));
                assertTrue(helper, "⭐ none once the crack faded: " + near + ", " + far,
                        near.ticks.getLast() - split[0] <= lasts && far.ticks.getLast() - split[0] <= lasts);
                assertTrue(helper, "⭐ the one who split it, on it a second and more, untouched: " + wielder,
                        wielder.seen.isEmpty());
                return true;
            }
            return false;
        });
    }

    /** The crack spares the side of whoever split it, as their blade does: a teammate standing on it is not hurt. */
    @GameTest(template = "empty", batch = "zuijin_rift_side", timeoutTicks = 260)
    @PrefixGameTestTemplate(false)
    public static void theCrackSparesTheWieldersSide(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Pig mate = target(helper, 0);
        Pig stranger = target(helper, 0);
        aside(helper, mate);
        aside(helper, stranger);
        Blows onMate = new Blows(mate);
        Blows onStranger = new Blows(stranger);
        Scoreboard board = helper.getLevel().getScoreboard();
        String name = "zuijin_rift_side";
        PlayerTeam side = board.getPlayerTeam(name) != null ? board.getPlayerTeam(name) : board.addPlayerTeam(name);
        board.addPlayerToTeam(body.getScoreboardName(), side);
        board.addPlayerToTeam(mate.getScoreboardName(), side);
        int[] split = {-1};
        everyTick(helper, body, t -> {
            onMate.look();
            onStranger.look();
            if (t == 0) {
                hold(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == FULLY_CHARGED) {
                system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
            }
            Entity crack = split[0] < 0 ? rift(helper) : null;
            if (crack != null) {
                split[0] = t;
                onTheCrack(mate, crack.position(), CRACK_FIRST_PART);
                onTheCrack(stranger, crack.position(), CRACK_THIRD_PART);
            }
            if (split[0] >= 0 && t == split[0] + ticks(2 * CRACK_STEP + CRACK_PART_LIFE) + 10) {
                board.removePlayerTeam(side);
                assertTrue(helper, "⭐ a stranger on it hurt: " + onStranger.seen, onStranger.seen.size() >= 4);
                assertTrue(helper, "⭐ a teammate on it not: " + onMate.seen, onMate.seen.isEmpty());
                return true;
            }
            assertTrue(helper, "the ground split", split[0] >= 0 || t < FULLY_CHARGED + 12);
            return false;
        });
    }

    /** Ticks from the press by which the charge is full, and a few to spare. */
    private static final int FULLY_CHARGED = ticks(REND_CANCEL + BladeMoves.FULL_CHARGE_SECONDS) + 6;

    /** Out of the blade's way, until the crack is there to be put on. */
    private static void aside(GameTestHelper helper, Entity body) {
        Vec3 at = helper.absoluteVec(STAND.add(0, 0, -2));
        body.moveTo(at.x, at.y, at.z, 0f, 0f);
    }

    private static void onTheCrack(Entity body, Vec3 crack, double along) {
        body.moveTo(crack.x, crack.y, crack.z + along, 0f, 0f);
    }

    /** The floor on ahead, past the test's own: the moves carry a body along it, and the crack runs there. */
    private static void floorOn(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            for (int z = 6; z <= 16; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /** The crack, if one stands around the test's area. */
    @Nullable
    private static Entity rift(GameTestHelper helper) {
        Vec3 at = helper.absoluteVec(STAND);
        List<Entity> found = helper.getLevel().getEntities((Entity) null, new AABB(at, at).inflate(16), each -> {
            PrefabInstance prefab = ESEntityRuntime.instance(each, ESMount.BODY);
            return prefab != null && BladeMoves.RIFT.equals(prefab.prefabRef());
        });
        return found.isEmpty() ? null : found.get(0);
    }

    /** What a body lost, blow by blow, and the tick of each. */
    private static final class TimedBlows {
        final Blows blows;
        final List<Float> seen;
        final List<Integer> ticks = new ArrayList<>();

        TimedBlows(LivingEntity struck) {
            blows = new Blows(struck);
            seen = blows.seen;
        }

        void look(int t) {
            int before = seen.size();
            blows.look();
            if (seen.size() > before) {
                ticks.add(t);
                // whole for the next: no blow lost to its health running out
                blows.struck.setHealth(blows.struck.getMaxHealth());
                blows.last = blows.struck.getHealth();
            }
        }

        boolean allOf(float damage) {
            return seen.stream().allMatch(each -> Math.abs(each - damage) < 1e-3);
        }

        boolean apartAtLeast(int gap) {
            for (int i = 1; i < ticks.size(); i++) {
                if (ticks.get(i) - ticks.get(i - 1) < gap) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public String toString() {
            return seen + " at " + ticks;
        }
    }

    // ---- what cuts what

    /** The guard cuts any blow at any time, the blade going through or not: at a blow's start, in a charge, in a drop. */
    @GameTest(template = "empty", batch = "zuijin_guard_cuts", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theGuardCutsAnyBlowAtOnce(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 start = body.position();
        // which move, how many ticks into it, and how long its key is kept down before
        record Cut(String move, int at) {}
        List<Cut> cuts = List.of(new Cut(BladeMoves.REND, 1), new Cut(BladeMoves.REND, 5),
                new Cut(BladeMoves.CHARGE, 6), new Cut(BladeMoves.DROP, 6));
        int[] which = {0};
        int[] from = {0};
        Seen[] seen = {new Seen()};
        everyTick(helper, body, now -> {
            int t = now - from[0];
            Cut cut = cuts.get(which[0]);
            seen[0].look(body, t);
            if (t == 0) {
                hold(system, BladeMoves.ATTACK_INPUT);
                if (cut.move().equals(BladeMoves.REND)) {
                    system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
                }
            }
            int charge = seen[0].at(BladeMoves.montage(BladeMoves.CHARGE));
            if (cut.move().equals(BladeMoves.DROP) && charge >= 0 && t == charge + 2) {
                system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
            }
            int began = seen[0].at(BladeMoves.montage(cut.move()));
            assertTrue(helper, cut + " begins: " + seen[0].names, began >= 0 || t < 40);
            if (began < 0) {
                return false;
            }
            if (t == began + cut.at()) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == began + cut.at() + 1) {
                assertEq(helper, "⭐ the guard cut " + cut, BladeMoves.GUARD_MONTAGE, ref(body));
                assertTrue(helper, "⭐ the blow over, guarding", !system.isAbilityActive(BladeMoves.MOVES)
                        && system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING)
                        && !system.hasTag(EsGameplayTags.STATE_CHARGING));
                system.abilityInputTagReleased(BladeMoves.ATTACK_INPUT);
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
            }
            if (t == began + cut.at() + 16) {
                assertTrue(helper, "the guard lowered and over", !system.isAbilityActive(BladeMoves.GUARD));
                body.moveTo(start.x, start.y, start.z, 0f, 0f);
                from[0] = now + 1;
                seen[0] = new Seen();
                return ++which[0] == cuts.size();
            }
            return false;
        });
    }

    /** The dash cuts a blow before its blade goes through and after; pressed while it does, it waits for the end of it. */
    @GameTest(template = "empty", batch = "zuijin_dash_cuts", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theDashCutsABlowButWhileItsBladeGoesThrough(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 start = body.position();
        int again = 40;
        int pressed = again + ticks(REND_CUTS) + 1;
        everyTick(helper, body, t -> {
            if (t == 0 || t == again) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 1) {
                tap(system, BladeMoves.DODGE_INPUT);
            }
            if (t == 2) {
                assertEq(helper, "⭐ before the blade goes through, cut at once", BladeMoves.DASH_MONTAGE, ref(body));
                assertTrue(helper, "the blow over", !system.isAbilityActive(BladeMoves.MOVES));
            }
            if (t == again - 5) {
                assertTrue(helper, "over", !system.isAbilityActive(BladeMoves.DODGE));
                body.moveTo(start.x, start.y, start.z, 0f, 0f);
            }
            if (t == pressed) {
                tap(system, BladeMoves.DODGE_INPUT);
            }
            if (t == again + ticks(REND_THROUGH) - 1) {
                assertEq(helper, "⭐ while it does, not", rend(), ref(body));
            }
            if (t == again + ticks(REND_THROUGH) + 2) {
                assertEq(helper, "⭐ and as it has, the dash that was waiting", BladeMoves.DASH_MONTAGE, ref(body));
                return true;
            }
            return false;
        });
    }

    /** The guard's key kept down through a blow, and through a dash: the guard is up again as they let it. */
    @GameTest(template = "empty", batch = "zuijin_guard_again", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theGuardKeptHeldComesUpAgain(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        int dash = 40;
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 6) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 7) {
                assertEq(helper, "a blow out of the guard", rend(), ref(body));
            }
            if (t == 6 + ticks(REND_CANCEL) + 4) {
                assertEq(helper, "⭐ the guard up again after it", BladeMoves.GUARD_MONTAGE, ref(body));
                assertTrue(helper, "blocking", system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
            }
            if (t == dash) {
                tap(system, BladeMoves.DODGE_INPUT);
            }
            if (t == dash + 1) {
                assertEq(helper, "a dash out of the guard", BladeMoves.DASH_MONTAGE, ref(body));
            }
            if (t == dash + ticks(BladeMoveAssets.DASH_CUT_FROM) + 4) {
                assertEq(helper, "⭐ and after that", BladeMoves.GUARD_MONTAGE, ref(body));
                return true;
            }
            return false;
        });
    }

    // ---- the guard

    /**
     * Raised, the guard parries for four ticks, then blocks: a fifth of a blow from in front lands, and held it reels;
     * from behind, all of it; lowered, all of it.
     */
    @GameTest(template = "empty", batch = "zuijin_guard", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theGuardBlocksFromTheFrontOnly(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        Pig behind = attacker(helper, 0.2);
        everyTick(helper, body, t -> {
            if (t == 0) {
                assertEq(helper, "the blow lands whole on a body with no guard", BLOW, blow(body, front), 1e-3);
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 6) {
                assertTrue(helper, "⭐ the parry over after its 0.2 s",
                        !system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW));
                assertEq(helper, "⭐ raised, in a fifth of a second", BladeMoves.GUARD_LOOP, section(body));
                assertEq(helper, "⭐ blocked: a fifth", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
            }
            if (t == 7) {
                assertEq(helper, "⭐ held, it reels in its hit", BladeMoves.GUARD_HIT_SECTION, section(body));
                assertEq(helper, "⭐ blocking in it too", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
            }
            if (t == 10) {
                assertEq(helper, "⭐ from behind: all of it", BLOW, blow(body, behind), 1e-3);
            }
            if (t == 30) {
                assertEq(helper, "back to holding after the hit", BladeMoves.GUARD_LOOP, section(body));
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
            }
            if (t == 31) {
                assertEq(helper, "⭐ let go: lowered", BladeMoves.GUARD_OUT, section(body));
                assertTrue(helper, "⭐ blocking no more", !system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
                assertEq(helper, "⭐ lowering, the blow lands whole", BLOW, blow(body, front), 1e-3);
            }
            if (t == 31 + 8) {
                assertTrue(helper, "⭐ and the guard is over", !system.isAbilityActive(BladeMoves.GUARD));
                return true;
            }
            return false;
        });
    }

    /**
     * Just raised, a blow from in front is parried, none of it landing, and so is one right after; for a second the
     * left button is then the riposte, whether the guard is still held or not.
     */
    @GameTest(template = "empty", batch = "zuijin_riposte", timeoutTicks = 260)
    @PrefixGameTestTemplate(false)
    public static void aParryOpensTheRiposte(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 start = body.position();
        Pig front = steady(attacker(helper, 3.5));
        Blows blows = new Blows(front);
        int again = 60;
        everyTick(helper, body, t -> {
            blows.look();
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 2) {
                assertEq(helper, "⭐ parried, just raised: none of it", 0f, blow(body, front), 1e-4);
            }
            if (t == 3) {
                assertEq(helper, "⭐ struck aside", BladeMoves.GUARD_PARRY, section(body));
                assertTrue(helper, "⭐ the riposte open", BladeMoves.ripostes(system));
            }
            if (t == 5) {
                assertEq(helper, "⭐ a second one right after, parried too", 0f, blow(body, front), 1e-4);
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
            }
            if (t == 12) {
                assertTrue(helper, "⭐ let go, still open", BladeMoves.ripostes(system));
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 13) {
                assertEq(helper, "⭐ the riposte", BladeMoves.montage(BladeMoves.RIPOSTE), ref(body));
            }
            if (t == 12 + 9) {
                assertEq(helper, "⭐ as hard as it is", List.of(BladeMoves.RIPOSTE_DAMAGE), blows.rounded());
            }

            if (t == again - 5) {
                assertTrue(helper, "over", !system.isAbilityActive(BladeMoves.MOVES));
                body.moveTo(start.x, start.y, start.z, 0f, 0f);
            }
            if (t == again) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == again + 2) {
                assertEq(helper, "parried", 0f, blow(body, front), 1e-4);
            }
            int closed = again + 2 + ticks(BladeMoves.RIPOSTE_SECONDS) + 3;
            if (t == closed) {
                assertTrue(helper, "⭐ closed after its time, the guard still up", !BladeMoves.ripostes(system)
                        && BladeMoves.GUARD_LOOP.equals(section(body)));
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == closed + 1) {
                assertEq(helper, "⭐ and the press is the string's", rend(), ref(body));
                return true;
            }
            return false;
        });
    }

    /**
     * Tapped, the guard is raised all the same, parrying for as long as held; then it is lowered; and raised afresh. A
     * parry from a tap is lowered once the riposte is no longer open.
     */
    @GameTest(template = "empty", batch = "zuijin_guard_tap", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void aTapOfTheGuardParries(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 3) {
                assertTrue(helper, "⭐ let go long ago, still raised", BladeMoves.GUARD_IN.equals(section(body))
                        && system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW));
            }
            if (t == 6) {
                assertEq(helper, "⭐ then lowered", BladeMoves.GUARD_OUT, section(body));
                tap(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 8) {
                assertEq(helper, "⭐ pressed as it is lowered: raised afresh", BladeMoves.GUARD_IN, section(body));
                assertEq(helper, "⭐ and parries", 0f, blow(body, front), 1e-4);
            }
            int closes = 9 + ticks(BladeMoves.RIPOSTE_SECONDS);
            if (t == closes - 3) {
                assertTrue(helper, "⭐ let go before the blow, the riposte still open", BladeMoves.ripostes(system));
            }
            if (t == closes + 1) {
                assertEq(helper, "⭐ then lowered, nobody holding it up", BladeMoves.GUARD_OUT, section(body));
            }
            if (t == closes + 12) {
                assertTrue(helper, "⭐ and over", !system.isAbilityActive(BladeMoves.GUARD));
                return true;
            }
            return false;
        });
    }

    /**
     * Held long, the guard blocks the whole while, its loop coming round again and again; and parries no more after its
     * raising, neither as the loop comes round nor as it comes back from a blow it blocked.
     */
    @GameTest(template = "empty", batch = "zuijin_guard_long", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aGuardHeldLongBlocksTheWholeWhile(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t > 1 && t <= 160) {
                assertTrue(helper, "⭐ blocking at " + t + " (" + section(body) + ")",
                        system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
            }
            if (t > 6) {
                assertTrue(helper, "⭐ parrying nothing at " + t + " (" + section(body) + ")",
                        !system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW) && !BladeMoves.ripostes(system));
            }
            if (t == 70) {
                assertEq(helper, "blocked", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
            }
            if (t == 72) {
                assertEq(helper, "⭐ reeling from it", BladeMoves.GUARD_HIT_SECTION, section(body));
            }
            if (t == 160) {
                assertTrue(helper, "the guard still up", system.isAbilityActive(BladeMoves.GUARD));
                return true;
            }
            return false;
        });
    }

    /**
     * What a blow brings besides its damage: parried it does nothing to the body, blocked it only pushes it, and from
     * behind it lays it down, the guard over with it.
     */
    @GameTest(template = "empty", batch = "zuijin_guard_stands", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aGuardedBlowTakesNobodyOffTheirFeet(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        body.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        Pig front = attacker(helper, 3.5);
        Pig behind = attacker(helper, 0.2);
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 2) {
                assertEq(helper, "parried", 0f, blow(body, front), 1e-4);
                WeaponYard.knocksDown(body, front);
                assertTrue(helper, "⭐ parried, on its feet", !WeaponYard.isDown(body));
                assertEq(helper, "⭐ and where it is", 0, body.getDeltaMovement().horizontalDistance(), 1e-3);
            }
            if (t == 12) {
                assertEq(helper, "blocked", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
                Vec3 before = body.getDeltaMovement();
                WeaponYard.knocksDown(body, front);
                assertTrue(helper, "⭐ blocked, on its feet", !WeaponYard.isDown(body));
                assertTrue(helper, "⭐ pushed, " + body.getDeltaMovement(),
                        body.getDeltaMovement().subtract(before).z < -0.1);
            }
            if (t == 20) {
                assertTrue(helper, "holding the guard", system.isAbilityActive(BladeMoves.GUARD));
                assertEq(helper, "from behind", BLOW, blow(body, behind), 1e-3);
                WeaponYard.knocksDown(body, behind);
                assertTrue(helper, "⭐ laid down", WeaponYard.isDown(body));
                assertTrue(helper, "⭐ the guard over", !system.isAbilityActive(BladeMoves.GUARD));
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
                return true;
            }
            return false;
        });
    }

    /**
     * Knocked down in the middle of any move, the move is over and nothing of it left; none starts while it lies there,
     * and up again the next goes as ever.
     */
    @GameTest(template = "empty", batch = "zuijin_knocked_down", timeoutTicks = 700)
    @PrefixGameTestTemplate(false)
    public static void knockedDownMidMoveNothingOfItStays(GameTestHelper helper) {
        record Cut(String move, GameplayTag input, int after) {}
        // a blow, a charge held, the guard held, a dash past where it is out of reach, the skill
        List<Cut> cuts = List.of(
                new Cut(BladeMoves.MOVES, BladeMoves.ATTACK_INPUT, 3),
                new Cut(BladeMoves.MOVES, BladeMoves.ATTACK_INPUT, 24),
                new Cut(BladeMoves.GUARD, BladeMoves.GUARD_INPUT, 12),
                new Cut(BladeMoves.DODGE, BladeMoves.DODGE_INPUT, 8),
                new Cut(BladeEclipse.ID, BladeEclipse.INPUT, 6));
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Vec3 start = body.position();
        Pig front = attacker(helper, 3.5);
        int each = 100;
        everyTick(helper, body, t -> {
            if (t == cuts.size() * each) {
                return true;
            }
            Cut cut = cuts.get(t / each);
            int since = t % each;
            String what = cut.move() + " cut after " + cut.after() + ": ";
            if (since == 0) {
                body.moveTo(start.x, start.y, start.z, 0f, 0f);
                hold(system, cut.input());
            }
            if (since == cut.after()) {
                assertTrue(helper, what + "going on", system.isAbilityActive(cut.move()));
                WeaponYard.knocksDown(body, front);
                assertTrue(helper, "⭐ " + what + "down", WeaponYard.isDown(body));
                assertTrue(helper, "⭐ " + what + "over", !system.isAbilityActive(cut.move()));
                assertTrue(helper, "⭐ " + what + "not acting", !system.hasTag(EsGameplayTags.STATE_ACTING));
                system.abilityInputTagReleased(cut.input());
            }
            if (since == cut.after() + 10) {
                assertTrue(helper, "⭐ " + what + "lying there, " + ref(body), ref(body).contains("knocked_down"));
                tap(system, BladeMoves.ATTACK_INPUT);
                assertTrue(helper, "⭐ " + what + "nothing starts", !system.isAbilityActive(BladeMoves.MOVES));
            }
            if (since == cut.after() + 40) {
                assertTrue(helper, "⭐ " + what + "up again", !WeaponYard.isDown(body));
                assertTrue(helper, "⭐ " + what + "nothing of it left: " + system.ownedTags(),
                        !system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING)
                                && !system.hasTag(EsGameplayTags.STATE_INVULNERABLE)
                                && !system.hasTag(EsGameplayTags.STATE_MOVEMENT_STOPPED)
                                && !system.hasTag(BladeMoves.DASHING));
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (since == cut.after() + 41) {
                assertEq(helper, "⭐ " + what + "the next goes as ever", rend(), ref(body));
            }
            return false;
        });
    }

    /** Fire comes past the raised guard, from in front and just raised. */
    @GameTest(template = "empty", batch = "zuijin_guard_fire", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void noGuardStopsFire(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        DamageSource fire = body.damageSources().source(ResourceKey.create(
                Registries.DAMAGE_TYPE, ResourceLocation.parse(StandardEffects.BURNING_DAMAGE_TYPE)), front);
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 2 || t == 20) {
                assertTrue(helper, "the guard is up", system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
                assertEq(helper, "⭐ all of it at " + t, BLOW, blow(body, fire), 1e-3);
            }
            return t == 20;
        });
    }

    /** A blow parried wears the poise of whoever struck; one blocked does not. */
    @GameTest(template = "empty", batch = "zuijin_parry_poise", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void aParryWearsTheStrikersPoise(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        IESEntity.of(front).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        settle(front);
        AttributeContainer poise = AbilitySystems.of(front).attributes();
        poise.grant(AttributeSets.get(AttributeSets.POISE_SET));
        poise.setBase(AttributeSets.MAX_POISE, 50f);
        poise.setBase(AttributeSets.POISE, 50f);

        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }

            if (t == 2) {
                assertEq(helper, "parried", 0f, blow(body, front), 1e-4);
                assertEq(helper, "⭐ and worn for it", 50f - BladeMoves.PARRY_POISE,
                        poise.current(AttributeSets.POISE), 1e-3);
                poise.setBase(AttributeSets.POISE, 50f);
            }
            if (t == 12) {
                assertEq(helper, "blocked", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
                assertEq(helper, "⭐ and not worn for that", 50f, poise.current(AttributeSets.POISE), 1e-3);
                leave(helper, front);
                return true;
            }
            return false;
        });
    }

    // ---- the dash

    /** How far it goes: well out of a claw's way, in under two thirds of a second. */
    @GameTest(template = "empty", batch = "zuijin_dash_far", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theDashGoesFar(GameTestHelper helper) {
        Pig body = wearer(helper);
        floorOn(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Vec3 from = body.position();
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.DODGE_INPUT);
            }
            if (t == 3) {
                assertTrue(helper, "⭐ off at once: " + (body.getZ() - from.z), body.getZ() - from.z > 1);
            }
            if (t < 3 || system.isAbilityActive(BladeMoves.DODGE)) {
                return false;
            }
            Vec3 went = body.position().subtract(from);
            ESExamples.LOGGER.info("[zuijin] a dash goes {} in {} ticks", went, t);
            assertTrue(helper, "⭐ ahead, " + went, went.z > 4.5 && Math.abs(went.x) < 0.2);
            assertTrue(helper, "⭐ and is over soon: " + t, t <= 15);
            return true;
        });
    }

    /** A dash costs its stamina as it starts; from its start it is out of reach of blows, then in reach again. */
    @GameTest(template = "empty", batch = "zuijin_dash", timeoutTicks = 140)
    @PrefixGameTestTemplate(false)
    public static void theDashsStartIsOutOfReach(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        floorOn(helper);
        Pig front = attacker(helper, 3.5);
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.DODGE_INPUT);
                assertTrue(helper, "dashing", system.isAbilityActive(BladeMoves.DODGE));
                assertEq(helper, "⭐ paid for", Stamina.MAX - Stamina.DODGE_COST,
                        system.attributes().current(AttributeSets.STAMINA), 1e-3);
            }
            if (t >= 1 && t <= 5) {
                assertEq(helper, "⭐ at " + t + " ticks a blow does nothing", 0f, blow(body, front), 1e-4);
                WeaponYard.knocksDown(body, front);
                assertTrue(helper, "⭐ nor what comes with it", !WeaponYard.isDown(body));
            }
            if (t == 7) {
                assertTrue(helper, "⭐ in reach again", !system.hasTag(EsGameplayTags.STATE_INVULNERABLE));
                assertEq(helper, "⭐ at 0.35 s it lands", BLOW, blow(body, front), 1e-3);
                WeaponYard.knocksDown(body, front);
                assertTrue(helper, "⭐ and all of it", WeaponYard.isDown(body));
                return true;
            }
            return false;
        });
    }

    /**
     * A dash pressed in another's start waits for its tail and cuts in there; dashes spend stamina until there is not
     * enough for another, which then does not start; stamina comes back after its pause, at its rate.
     */
    @GameTest(template = "empty", batch = "zuijin_stamina", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void dashesSpendStaminaUntilThereIsNotEnough(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        int tail = ticks(BladeMoveAssets.DASH_CUT_FROM);
        int third = 24;
        int fourth = 36;
        int fifth = 48;
        float[] left = new float[1];
        everyTick(helper, body, t -> {
            float stamina = system.attributes().current(AttributeSets.STAMINA);
            if (t == 0) {
                tap(system, BladeMoves.DODGE_INPUT);
                assertEq(helper, "⭐ dash 1 paid for", paidFor(1), stamina(system), 1e-3);
            }
            if (t == 6) {
                tap(system, BladeMoves.DODGE_INPUT); // 0.3 s: in its start, which nothing cuts
            }
            if (t == tail - 1) {
                assertEq(helper, "⭐ pressed in the start: not yet", paidFor(1), stamina, 1e-3);
            }
            if (t == tail + 2) {
                assertEq(helper, "⭐ dash 2 cut in at the tail", paidFor(2), stamina, 1e-3);
                assertTrue(helper, "dashing again from its start", system.hasTag(EsGameplayTags.STATE_INVULNERABLE)
                        || active(body) != null && active(body).position() < 0.2f);
            }
            if (t == third || t == fourth) {
                tap(system, BladeMoves.DODGE_INPUT);
                int dash = t == third ? 3 : 4;
                assertEq(helper, "⭐ dash " + dash + " paid for", paidFor(dash), stamina(system), 1e-3);
            }
            if (t == fifth) {
                left[0] = stamina;
                String why = system.whyNotActivate(system.abilityNamed(BladeMoves.DODGE).handle());
                tap(system, BladeMoves.DODGE_INPUT);
                assertTrue(helper, "⭐ " + stamina + " left: no fifth dash (" + why + ")",
                        !why.isEmpty() && stamina(system) == stamina);
            }
            if (t == fourth + ticks(Stamina.REGEN_DELAY - 0.1f)) {
                assertEq(helper, "⭐ held back after the last spend", paidFor(4), stamina, 1e-3);
            }
            if (t == fourth + ticks(Stamina.REGEN_DELAY + 1.5f)) {
                float back = stamina - left[0];
                float whole = 1.5f * Stamina.REGEN;
                assertTrue(helper, "⭐ then back at " + Stamina.REGEN + " a second: " + back + " in about 1.5 s",
                        back >= whole - 8f && back <= whole + 8f);
                return true;
            }
            return false;
        });
    }

    private static float paidFor(int dashes) {
        return Stamina.MAX - dashes * Stamina.DODGE_COST;
    }

    private static float stamina(AbilitySystemComponent system) {
        return system.attributes().current(AttributeSets.STAMINA);
    }

    // ---- Minecraft's own click

    /** A body struck by Minecraft's own attack with the blade in hand loses nothing; with an empty hand it does. */
    @GameTest(template = "empty", batch = "zuijin_click")
    @PrefixGameTestTemplate(false)
    public static void minecraftsClickDealsNothingWithTheBlade(GameTestHelper helper) {
        ServerPlayer player = wield(helper);
        Pig target = target(helper, 1.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.doTick();
        float before = target.getHealth();
        player.attack(target);
        assertTrue(helper, "an empty hand's punch lands (the attack does reach it)", target.getHealth() < before);

        target.invulnerableTime = 0;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
        player.doTick();
        assertEq(helper, "the blade's attack damage", 0.0, player.getAttributeValue(Attributes.ATTACK_DAMAGE), 1e-6);
        before = target.getHealth();
        player.attack(target);
        assertEq(helper, "⭐ the blade's click: nothing", before, target.getHealth(), 1e-6);
        over(helper, player);
        helper.succeed();
    }

    // ---- the fixtures

    private static String rend() {
        return BladeMoves.montage(BladeMoves.REND);
    }

    /** The montages a body has played, in their order, and the tick each was first seen playing. */
    private static final class Seen {
        final List<String> names = new ArrayList<>();
        final List<Integer> from = new ArrayList<>();
        private int last = -1;

        void look(Entity body, int t) {
            MontageInstance now = active(body);
            if (now == null || now.assetRef().equals(BladeMoves.DRAW_MONTAGE) || now.instanceId() == last) {
                return;
            }
            last = now.instanceId();
            names.add(now.assetRef());
            from.add(t);
        }

        /** Ticks since the last of them was first seen; -1 with none. */
        int since(int t) {
            return from.isEmpty() ? -1 : t - from.getLast();
        }

        /** The tick {@code montage} was last seen to start at; -1 for never. */
        int at(String montage) {
            int i = names.lastIndexOf(montage);
            return i < 0 ? -1 : from.get(i);
        }
    }

    /** A player wearing the built-in player, standing in the test's area facing south, the blade in hand and worn. */
    private static ServerPlayer wield(GameTestHelper helper) {
        CinderfallTypes.register();
        ground(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        Vec3 at = helper.absoluteVec(STAND);
        player.moveTo(at.x, at.y, at.z, 0f, 0f);
        IESEntity.of(player).addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.ZUIJIN.get()));
        player.doTick();
        settle(player);
        assertTrue(helper, "the blade worn", ESEntityRuntime.instance(player, HeldWeapons.MOUNT) != null);
        return player;
    }

    /**
     * The floor, and its chunks ticking what stands on it: the test's own template forces one chunk, and a body standing
     * over the line in the next ticks nothing; a forced chunk ticks its entities only once the chunks two out from it
     * are loaded, which a new world's worker threads may not have done within the test.
     */
    private static void ground(GameTestHelper helper) {
        ExampleTests.buildFloor(helper, 5, 5);
        BlockPos a = helper.absolutePos(BlockPos.ZERO);
        BlockPos b = helper.absolutePos(new BlockPos(5, 0, 5));
        int cx0 = Math.min(a.getX(), b.getX()) >> 4;
        int cx1 = Math.max(a.getX(), b.getX()) >> 4;
        int cz0 = Math.min(a.getZ(), b.getZ()) >> 4;
        int cz1 = Math.max(a.getZ(), b.getZ()) >> 4;
        // a chunk around too: the moves carry a body, four dashes some ten blocks
        for (int cx = cx0 - 1; cx <= cx1 + 1; cx++) {
            for (int cz = cz0 - 1; cz <= cz1 + 1; cz++) {
                helper.getLevel().setChunkForced(cx, cz, true);
            }
        }
        for (int cx = cx0 - 3; cx <= cx1 + 3; cx++) {
            for (int cz = cz0 - 3; cz <= cz1 + 3; cz++) {
                helper.getLevel().getChunk(cx, cz);
            }
        }
    }

    /**
     * The trees built and run twice, as the level would over its next two ticks: the body's ability system starts on
     * the first, and the blade gives to it once it has.
     */
    private static void settle(Entity body) {
        ESLevelRuntime.tick(body);
        ESLevelRuntime.tick(body);
    }

    /**
     * A body no player steers, wearing the built-in player and the blade as a player holding it does, standing in the
     * test's area facing south; a hundred health and never pushed, so blows on it are measured whole and from where they
     * were struck.
     *
     * <p>Its blows are the server's to find, so the server poses it while a move plays: the built-in player's own
     * setting, nothing set here.
     */
    private static Pig wearer(GameTestHelper helper) {
        CinderfallTypes.register();
        ground(helper);
        Pig body = steady(helper.spawn(EntityType.PIG, STAND));
        body.setYRot(0f);
        body.setYHeadRot(0f);
        body.yBodyRot = 0f;
        IESEntity es = IESEntity.of(body);
        es.addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        es.addESMount(new ESMount(Fighters.MOUNT, Fighters.FIGHTER, ESMountFlags.ADDITIVE));
        es.addESMount(new ESMount(HeldWeapons.MOUNT, HeldWeapons.ZUIJIN, ESMountFlags.ADDITIVE));
        settle(body);
        assertTrue(helper, "the blade worn", ESEntityRuntime.instance(body, HeldWeapons.MOUNT) != null);
        AbilitySystemComponent system = AbilitySystems.of(body);
        assertTrue(helper, "its moves given", system != null && system.abilityNamed(BladeMoves.MOVES) != null);
        PrefabInstance worn = ESEntityRuntime.instance(body, ESMount.BODY);
        AnimationBlueprintComponent animation =
                worn == null ? null : worn.root().getComponent(AnimationBlueprintComponent.class);
        assertTrue(helper, "the body's blueprint", animation != null);
        return body;
    }

    /** A body {@code ahead} blocks in front of the wearer to strike. */
    private static Pig target(GameTestHelper helper, double ahead) {
        return steady(helper.spawn(EntityType.PIG, STAND.add(0, 0, ahead)));
    }

    /** A pig to strike the wearer from, at {@code z} in the test's area (the wearer is at 1.5). */
    private static Pig attacker(GameTestHelper helper, double z) {
        Pig pig = helper.spawn(EntityType.PIG, new Vec3(STAND.x, STAND.y, z));
        pig.goalSelector.removeAllGoals(goal -> true);
        return pig;
    }

    private static Pig steady(Pig pig) {
        pig.goalSelector.removeAllGoals(goal -> true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        pig.setHealth(100);
        return pig;
    }

    /** What a body lost, blow by blow, looked at once a tick. */
    private static final class Blows {
        final LivingEntity struck;
        final List<Float> seen = new ArrayList<>();
        float last;

        Blows(LivingEntity struck) {
            this.struck = struck;
            last = struck.getHealth();
        }

        void look() {
            float now = struck.getHealth();
            if (now < last - 1e-3f) {
                seen.add(last - now);
            }
            last = now;
        }

        /** Each blow, to the hundredth: health is kept as a float, and blows are what it lost. */
        List<Float> rounded() {
            return seen.stream().map(blow -> Math.round(blow * 100f) / 100f).toList();
        }
    }

    /** A blow of {@link #BLOW} from {@code from}; how much of it {@code body} lost. */
    private static float blow(LivingEntity body, LivingEntity from) {
        return blow(body, body.damageSources().mobAttack(from));
    }

    private static float blow(LivingEntity body, DamageSource source) {
        body.setHealth(body.getMaxHealth());
        body.invulnerableTime = 0;
        float before = body.getHealth();
        body.hurt(source, BLOW);
        float lost = before - body.getHealth();
        body.setHealth(body.getMaxHealth());
        body.invulnerableTime = 0;
        return lost;
    }

    /**
     * Runs {@code each} once a server tick with the ticks since the first, after the level has ticked the body and its
     * trees, until it says it is done; then takes the body out and passes. A failed assertion takes it out too.
     *
     * <p>The first is a tick the level has ticked the body in: a test's area is far out, and its chunk may tick no
     * entities for its first few ticks, which would hold a move's montage still. A body that stops being ticked after
     * that (carried out of the ticking chunks) fails the test as that, not as whatever stood still.
     */
    private static void everyTick(GameTestHelper helper, Entity body, IntPredicate each) {
        long[] first = {-1};
        int[] ticked = {-1};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0]) {
                return;
            }
            if (first[0] < 0) {
                if (ticked[0] < 0) {
                    ticked[0] = body.tickCount;
                    return;
                }
                if (body.tickCount - ticked[0] < 2) {
                    return;
                }
                first[0] = helper.getTick();
                ticked[0] = body.tickCount;
            }
            try {
                int t = (int) (helper.getTick() - first[0]);
                if (body.tickCount - ticked[0] < t - 2) {
                    throw new GameTestAssertException("the body stopped being ticked at "
                            + helper.relativePos(body.blockPosition()) + ", " + t + " ticks in");
                }
                if (each.test(t)) {
                    done[0] = true;
                    over(helper, body);
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError e) {
                done[0] = true;
                over(helper, body);
                throw e;
            }
        });
    }

    private static void tap(AbilitySystemComponent system, GameplayTag input) {
        system.abilityInputTagPressed(input);
        system.abilityInputTagReleased(input);
    }

    private static void hold(AbilitySystemComponent system, GameplayTag input) {
        system.abilityInputTagPressed(input);
    }

    private static int ticks(float seconds) {
        return Math.round(seconds / TICK);
    }

    /** The montage the body plays and is not blending out of. */
    @Nullable
    private static MontageInstance active(Entity body) {
        AbilitySystemComponent system = AbilitySystems.of(body);
        AnimationBlueprintComponent animation = system == null ? null : MontagePlays.blueprintOf(system.owner());
        if (animation == null) {
            return null;
        }
        for (MontageInstance each : animation.montages().instances()) {
            if (each.isActive()) {
                return each;
            }
        }
        return null;
    }

    private static String ref(Entity body) {
        MontageInstance active = active(body);
        return active == null ? "" : active.assetRef();
    }

    private static String section(Entity body) {
        MontageInstance active = active(body);
        return active == null ? "" : active.currentSection();
    }

    /** The body, and whoever stood there to be struck: a later test's area reaches over this one's. */
    private static void over(GameTestHelper helper, Entity body) {
        leave(helper, body);
        AABB area = AABB.ofSize(helper.absoluteVec(STAND), 24, 12, 24);
        helper.getLevel().getEntitiesOfClass(Mob.class, area).forEach(Entity::discard);
    }

    private static void leave(GameTestHelper helper, Entity body) {
        IESEntity es = IESEntity.of(body);
        for (ESMount mount : List.copyOf(es.esMounts())) {
            es.removeESMount(mount.id());
        }
        if (body instanceof ServerPlayer player) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        } else {
            body.discard();
        }
    }
}
