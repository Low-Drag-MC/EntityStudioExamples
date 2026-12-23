package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.attributes.AttributeContainer;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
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
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
// a constant, inlined: the class, which builds the assets on the client, is not loaded here
import com.lowdragmc.esexamples.cinderfall.dev.BladeMoveAssets;
import com.lowdragmc.esexamples.test.ExampleTests;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;

/**
 * The blade's moves on the server ({@link BladeMoves}), tick by tick: the string's windows, the charge's damage by its
 * length and the crack a full one splits the ground with, the guard's share of a blow and its parry and the moves it
 * cuts, the dash's untouchable start and its stamina, a swing's blow
 * landing once a body; on a player, the blade giving its moves and taking them back, and Minecraft's own click dealing
 * nothing.
 *
 * <p>The moves are played by a body no player steers wearing the built-in player and the blade, its keys pressed as the
 * input tags their actions carry: a player's moves start on the player's client, which a GameTest has none of, and a
 * press of a player's key on the server starts nothing. The moves, their files and their rules are the same; the
 * player's own path, its client playing ahead of the server, is {@code es_examples_cinderfall_combat}'s and the
 * multiplayer scenarios'. Times are server ticks from the press, a twentieth of a second each, by which the montages
 * advance. Not covered here: the keys themselves, how the body moves and turns, what is drawn.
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

    private BladeMovesGameTest() {}

    // ---- holding it

    private static final List<String> ALL_MOVES =
            List.of(BladeMoves.MOVES, BladeMoves.CHARGE, BladeMoves.GUARD, BladeMoves.GUARD_HIT, BladeMoves.DODGE);

    /**
     * Held, the blade gives the player its five moves, stamina full, stamina coming back, and its keys; put away, it
     * takes all of that back.
     */
    @GameTest(template = "empty", batch = "zuijin_grants")
    @PrefixGameTestTemplate(false)
    public static void theBladeGivesItsMovesAndTakesThemBackPutAway(GameTestHelper helper) {
        ServerPlayer player = wield(helper);
        AbilitySystemComponent system = AbilitySystems.of(player);
        for (String move : ALL_MOVES) {
            assertTrue(helper, "⭐ held: " + move + " given", system.abilityNamed(move) != null);
        }
        assertEq(helper, "⭐ stamina full", BladeMoves.STAMINA, stamina(system), 1e-4);
        assertEq(helper, "of a hundred", BladeMoves.STAMINA,
                system.attributes().current(AttributeSets.MAX_STAMINA), 1e-4);
        assertTrue(helper, "⭐ coming back while held", system.effectNamed(StandardEffects.STAMINA_REGEN) != null);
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
        assertTrue(helper, "⭐ no stamina left on the body", !system.attributes().has(AttributeSets.STAMINA));
        assertTrue(helper, "⭐ nor its coming back", system.effectNamed(StandardEffects.STAMINA_REGEN) == null);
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
                assertTrue(helper, "⭐ no stamina left", !system.attributes().has(AttributeSets.STAMINA));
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

    // ---- the string

    /**
     * Pressed inside a swing's window, the next swing comes at the swing's cancel point, not before; pressed before the
     * window, nothing; the third ends the string.
     */
    @GameTest(template = "empty", batch = "zuijin_string", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void pressedInTimeTheStringGoesOnAtTheCancelPoint(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        int reverseAt = ticks(1.16f);
        int crashAt = reverseAt + ticks(0.95f);
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 2) {
                assertEq(helper, "⭐ the press: the cleave", BladeMoves.CLEAVE_MONTAGE, ref(body));
            }
            if (t == 18) {
                tap(system, BladeMoves.ATTACK_INPUT); // 0.9 s: in its window, before its cancel point
            }
            if (t == reverseAt - 2) {
                assertEq(helper, "⭐ before the cancel point, still the cleave", BladeMoves.CLEAVE_MONTAGE, ref(body));
            }
            if (t == reverseAt + 2) {
                assertEq(helper, "⭐ past it, the reverse cut", BladeMoves.REVERSE_MONTAGE, ref(body));
                tap(system, BladeMoves.ATTACK_INPUT); // 0.1 s into it: before its window
            }
            if (t == reverseAt + 14) {
                assertEq(helper, "⭐ the early press took nothing", BladeMoves.REVERSE_MONTAGE, ref(body));
                tap(system, BladeMoves.ATTACK_INPUT); // 0.7 s: in its window
            }
            if (t == crashAt - 2) {
                assertEq(helper, "still the reverse cut", BladeMoves.REVERSE_MONTAGE, ref(body));
            }
            if (t == crashAt + 2) {
                assertEq(helper, "⭐ the ground crash", BladeMoves.CRASH_MONTAGE, ref(body));
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == crashAt + 40) {
                assertEq(helper, "⭐ it ends the string: a press in it is nothing", BladeMoves.CRASH_MONTAGE,
                        ref(body));
                return true;
            }
            return false;
        });
    }

    /**
     * Pressed after a swing's window, nothing: the swing plays out to the end of its own recovery, and the string is
     * over. After the first swing and after the second alike.
     */
    @GameTest(template = "empty", batch = "zuijin_late", timeoutTicks = 260)
    @PrefixGameTestTemplate(false)
    public static void pressedLateTheSwingPlaysOutItsRecovery(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        int reverseAt = 60 + ticks(1.16f);
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 31) {
                tap(system, BladeMoves.ATTACK_INPUT); // 1.55 s: its window closed at 1.45
            }
            if (t == 44) {
                MontageInstance cleave = active(body);
                assertTrue(helper, "⭐ late: the cleave goes on into its recovery, at 2.2 s of 2.55",
                        cleave != null && BladeMoves.CLEAVE_MONTAGE.equals(cleave.assetRef())
                                && cleave.position() > 2.1f);
            }
            if (t == 56) {
                assertTrue(helper, "⭐ and the string is over", !system.isAbilityActive(BladeMoves.MOVES));
                assertTrue(helper, "nothing playing", active(body) == null);
            }
            if (t == 60) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 60 + 18) {
                assertEq(helper, "a press again: the cleave from the start", BladeMoves.CLEAVE_MONTAGE, ref(body));
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == reverseAt + ticks(1.25f)) {
                tap(system, BladeMoves.ATTACK_INPUT); // its window closed at 1.2
            }
            if (t == reverseAt + ticks(1.5f)) {
                MontageInstance reverse = active(body);
                assertTrue(helper, "⭐ late after the second: the reverse cut into its recovery",
                        reverse != null && BladeMoves.REVERSE_MONTAGE.equals(reverse.assetRef())
                                && reverse.position() > 1.4f);
            }
            if (t == reverseAt + ticks(1.85f) + 4) {
                assertTrue(helper, "⭐ and over", !system.isAbilityActive(BladeMoves.MOVES) && active(body) == null);
                return true;
            }
            return false;
        });
    }

    /**
     * The string's three swings on one body in front of it: each lands once, at its own number, however many ticks its
     * blade sweeps through the body.
     */
    @GameTest(template = "empty", batch = "zuijin_once", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void eachSwingLandsOnceABody(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Blows blows = new Blows(target(helper, 2.25));
        int reverseAt = ticks(1.16f);
        int crashAt = reverseAt + ticks(0.95f);
        everyTick(helper, body, t -> {
            blows.look();
            if (t == 0 || t == 18 || t == reverseAt + 10) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == crashAt + ticks(2.0f)) {
                assertEq(helper, "⭐ three blows, one a swing: " + blows.seen, 3, blows.seen.size());
                assertEq(helper, "⭐ the cleave's", BladeMoves.CLEAVE_DAMAGE, blows.seen.get(0), 1e-3);
                assertEq(helper, "⭐ the reverse cut's", BladeMoves.REVERSE_DAMAGE, blows.seen.get(1), 1e-3);
                assertEq(helper, "⭐ the crash's", BladeMoves.CRASH_DAMAGE, blows.seen.get(2), 1e-3);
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
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, STAND.add(0, 0, 1.6));
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        zombie.setHealth(100);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        zombie.setTarget(body);
        Blows dealt = new Blows(zombie);
        int begins = 60;
        int reverseAt = begins + ticks(1.16f);
        int crashAt = reverseAt + ticks(0.95f);
        int[] at = {-1, -1};
        int[] taken = {0, 0, 0};
        everyTick(helper, body, t -> {
            dealt.look();
            if (dealt.seen.isEmpty()) {
                // it walks about them otherwise, and out of the blade's way
                zombie.moveTo(body.getX(), body.getY(), body.getZ() + 1.4, 180f, 0f);
            }
            if (body.getHealth() < body.getMaxHealth()) {
                body.setHealth(body.getMaxHealth());
                boolean staggered = at[1] < 0 || BodyTags.has(zombie, EsGameplayTags.STATE_CC_STAGGERED);
                taken[at[0] < 0 ? 0 : staggered ? 1 : 2]++;
            }

            if (t == begins || t == begins + 18 || t == reverseAt + 10) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (!dealt.seen.isEmpty() && at[0] < 0) {
                at[0] = t;
            }
            if (dealt.seen.size() == 3 && at[1] < 0) {
                at[1] = t;
            }
            if (t < crashAt + 160) {
                return false;
            }
            zombie.discard();
            helper.getLevel().getServer().setDifficulty(before, true);
            assertEq(helper, "the string lands: " + dealt.seen, 3, dealt.seen.size());
            assertTrue(helper, "it strikes, left alone: " + taken[0], taken[0] > 0);
            assertEq(helper, "⭐ struck, it does not", 0, taken[1]);
            assertTrue(helper, "⭐ and then does again: " + taken[2], taken[2] > 0);
            return true;
        });
    }

    // ---- the charge

    /** The moon drop's damage: ten let go at once, twenty from a full charge on, in a line between. */
    @GameTest(template = "empty", batch = "zuijin_charge_numbers")
    @PrefixGameTestTemplate(false)
    public static void theMoonDropGrowsWithTheCharge(GameTestHelper helper) {
        assertEq(helper, "at once", 10f, BladeMoves.damageFor(0f), 1e-4);
        assertEq(helper, "half", 15f, BladeMoves.damageFor(0.75f), 1e-4);
        assertEq(helper, "full", 20f, BladeMoves.damageFor(1.5f), 1e-4);
        assertEq(helper, "no more past it", 20f, BladeMoves.damageFor(4f), 1e-4);
        helper.succeed();
    }

    /**
     * Held half a second, let go in the wind-up: the rest of the wind-up hurried, then the drop lands on the body in
     * front of it at half a second's charge.
     */
    @GameTest(template = "empty", batch = "zuijin_charge_short", timeoutTicks = 160)
    @PrefixGameTestTemplate(false)
    public static void aShortChargeLandsAShortChargesBlow(GameTestHelper helper) {
        charged(helper, 10);
    }

    /**
     * Held three seconds — the hold looping twice past the wind-up — let go: the full blow, once; the charge held all the
     * while.
     */
    @GameTest(template = "empty", batch = "zuijin_charge_long", timeoutTicks = 220)
    @PrefixGameTestTemplate(false)
    public static void aLongChargeLandsTheFullBlowOnce(GameTestHelper helper) {
        charged(helper, 60);
    }

    /**
     * Held again in a moon drop's recovery, the charge starts over, the drop cut; let go, a second drop once the rest
     * of its wind-up has been hurried through. Not in the drop before its recovery.
     */
    @GameTest(template = "empty", batch = "zuijin_charge_again", timeoutTicks = 260)
    @PrefixGameTestTemplate(false)
    public static void theChargeStartsAgainInTheDropsRecovery(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        int letGo = 10;
        // counted from the drop, which comes as the hurried wind-up ends
        int[] drop = {-1};
        everyTick(helper, body, now -> {
            if (now == 0) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (now == letGo) {
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
            }
            if (drop[0] < 0) {
                if (BladeMoves.RELEASE_MONTAGE.equals(ref(body))) {
                    drop[0] = now;
                } else {
                    assertTrue(helper, "the drop, as the hurried wind-up ends", now <= dropTick(letGo) + 2);
                }
                return false;
            }
            int t = now - drop[0];
            int early = ticks(0.5f);
            int recovery = ticks(1.4f);
            if (t == early) {
                tap(system, BladeMoves.CHARGE_INPUT); // in the drop's swing
            }
            if (t == early + 2) {
                assertEq(helper, "⭐ the swing is not cut", BladeMoves.RELEASE_MONTAGE, ref(body));
            }
            if (t == recovery) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (t == recovery + 2) {
                assertEq(helper, "⭐ held in the recovery: charging again", BladeMoves.CHARGE_MONTAGE, ref(body));
            }
            if (t == recovery + 10) {
                assertTrue(helper, "⭐ and held", system.hasTag(EsGameplayTags.STATE_CHARGING)
                        && BladeMoves.CHARGE_MONTAGE.equals(ref(body)));
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
            }
            if (t == recovery + 11) {
                assertEq(helper, "let go in its wind-up: the rest of it, hurried", BladeMoves.CHARGE_MONTAGE, ref(body));
            }
            int second = recovery + dropTick(10) + 3;
            if (t == second) {
                assertEq(helper, "⭐ then the second drop", BladeMoves.RELEASE_MONTAGE, ref(body));
            }
            if (t == second + ticks(2.3f)) {
                assertTrue(helper, "and over", !system.isAbilityActive(BladeMoves.CHARGE));
                return true;
            }
            return false;
        });
    }

    /**
     * The tick the drop comes at, let go {@code letGo} ticks into the charge: past the wind-up at once; in it, once the
     * rest of it has been hurried to where the drop takes over.
     */
    private static int dropTick(int letGo) {
        float strike = BladeMoveAssets.CHARGE_WINDUP - BladeMoves.CHARGE_STRIKE_BEFORE_END;
        float at = letGo * TICK;
        return at >= strike ? letGo : letGo + (int) Math.ceil((strike - at) / BladeMoves.CHARGE_RUSH_RATE / TICK);
    }

    /**
     * Held {@code heldTicks}, let go: the drop, as hard as that, on a body in front; a full charge's drop splits the
     * ground, hurting a body standing on the crack, and any other drop does not.
     */
    private static void charged(GameTestHelper helper, int heldTicks) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Blows blows = new Blows(target(helper, 2.5));
        Blows onTheCrack = new Blows(target(helper, CRACK_FIRST_PART));
        boolean full = BladeMoves.isFull(heldTicks * TICK);
        String drop = full ? BladeMoves.FULL_RELEASE_MONTAGE : BladeMoves.RELEASE_MONTAGE;
        // let go in the wind-up, the drop waits for the rest of it, hurried
        int drops = dropTick(heldTicks);
        everyTick(helper, body, t -> {
            blows.look();
            onTheCrack.look();
            if (t == 0) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (t > 1 && t < drops) {
                assertTrue(helper, "⭐ charging the while, at " + t, system.hasTag(EsGameplayTags.STATE_CHARGING));
                assertEq(helper, "the charge's montage, at " + t, BladeMoves.CHARGE_MONTAGE, ref(body));
                assertTrue(helper, "nothing landed before the drop", blows.seen.isEmpty() && onTheCrack.seen.isEmpty());
            }
            if (t == heldTicks) {
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
            }
            if (t == drops + 3) {
                assertEq(helper, "⭐ let go: the drop" + (full ? ", in full" : ""), drop, ref(body));
            }
            if (t == drops + 10) {
                assertTrue(helper, "no longer charging, the charge blended out",
                        !system.hasTag(EsGameplayTags.STATE_CHARGING));
            }
            // the crack is there from the blade's landing, half a second in, for 2.35 s
            if (t == drops + ticks(3.25f)) {
                float expected = BladeMoves.damageFor(heldTicks * TICK);
                assertEq(helper, "⭐ one blow: " + blows.seen, 1, blows.seen.size());
                assertEq(helper, "⭐ as hard as " + heldTicks + " ticks of charge", expected, blows.seen.get(0), 0.01);
                if (full) {
                    assertTrue(helper, "⭐ full: the ground split, hurting the body on it: " + onTheCrack.seen,
                            onTheCrack.seen.size() >= 4
                                    && onTheCrack.seen.stream().allMatch(b -> Math.abs(b - BladeMoves.RIFT_DAMAGE) < 1e-3));
                } else {
                    assertTrue(helper, "⭐ not full: no crack, the body there untouched: " + onTheCrack.seen,
                            onTheCrack.seen.isEmpty());
                }
                assertTrue(helper, "and gone", rift(helper) == null);
                return true;
            }
            return false;
        });
    }

    // ---- the crack

    /**
     * Where the full drop's crack runs, blocks ahead of where the body stood: the blade lands 3.17 ahead (the take
     * carries the body 0.16 of that), and the crack's three parts run 5.5 on from there, 1.83 each.
     */
    private static final double CRACK_FIRST_PART = 4.4;

    private static final double CRACK_SECOND_PART = 6.0;
    private static final double CRACK_THIRD_PART = 7.75;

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
        floorAlongTheCrack(helper);
        TimedBlows near = new TimedBlows(target(helper, CRACK_FIRST_PART));
        TimedBlows far = new TimedBlows(target(helper, CRACK_THIRD_PART));
        TimedBlows wielder = new TimedBlows(body);
        int letGo = ticks(BladeMoves.FULL_CHARGE_SECONDS) + 10;
        int[] split = {-1};
        everyTick(helper, body, t -> {
            near.look(t);
            far.look(t);
            wielder.look(t);
            if (t == 0) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (t == letGo) {
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
            }
            if (split[0] < 0) {
                if (rift(helper) != null) {
                    split[0] = t;
                    assertEq(helper, "⭐ split by the full drop", BladeMoves.FULL_RELEASE_MONTAGE, ref(body));
                } else {
                    assertTrue(helper, "the ground split as the drop's blade lands", t < letGo + 20);
                    assertTrue(helper, "no one hurt before", near.seen.isEmpty() && far.seen.isEmpty());
                }
                return false;
            }
            int since = t - split[0];
            if (since == 10) {
                // the drop past its swing: whoever split it, standing on it from here
                Vec3 on = helper.absoluteVec(STAND.add(0, 0, CRACK_SECOND_PART));
                body.moveTo(on.x, on.y, on.z, 0f, 0f);
            }
            if (since == 20) {
                double ground = helper.absoluteVec(STAND).y;
                assertTrue(helper, "the one who split it standing on the crack, at " + body.position(),
                        Math.abs(body.getY() - ground) < 0.1
                                && Math.abs(body.getZ() - helper.absoluteVec(STAND.add(0, 0, CRACK_SECOND_PART)).z)
                                        < 0.6);
                assertTrue(helper, "the bodies on it standing there", Math.abs(near.blows.struck.getY() - ground) < 0.1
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
                                && far.ticks.get(0) - near.ticks.get(0) >= ticks(2 * CRACK_STEP) - 1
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
        floorAlongTheCrack(helper);
        Pig mate = target(helper, CRACK_FIRST_PART);
        Blows onMate = new Blows(mate);
        Blows onStranger = new Blows(target(helper, CRACK_THIRD_PART));
        Scoreboard board = helper.getLevel().getScoreboard();
        String name = "zuijin_rift_side";
        PlayerTeam side = board.getPlayerTeam(name) != null ? board.getPlayerTeam(name) : board.addPlayerTeam(name);
        board.addPlayerToTeam(body.getScoreboardName(), side);
        board.addPlayerToTeam(mate.getScoreboardName(), side);
        int letGo = ticks(BladeMoves.FULL_CHARGE_SECONDS) + 10;
        // the drop lands half a second in; the crack lasts its parts' steps and a part's life
        int end = letGo + ticks(0.6f + 2 * CRACK_STEP + CRACK_PART_LIFE) + 20;
        everyTick(helper, body, t -> {
            onMate.look();
            onStranger.look();
            if (t == 0) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (t == letGo) {
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
            }
            if (t == end) {
                board.removePlayerTeam(side);
                assertTrue(helper, "⭐ a stranger on it hurt: " + onStranger.seen, onStranger.seen.size() >= 4);
                assertTrue(helper, "⭐ a teammate on it not: " + onMate.seen, onMate.seen.isEmpty());
                return true;
            }
            return false;
        });
    }

    /** The floor on along the crack, past the test's own, so who stands on it stays there. */
    private static void floorAlongTheCrack(GameTestHelper helper) {
        for (int x = 1; x <= 3; x++) {
            for (int z = 6; z <= 12; z++) {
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

    // ---- the guard cutting in

    /**
     * The guard cuts a swing of the string from its first frames, long before the swing's cancel point: the cleave, and
     * the crash that ends the string.
     */
    @GameTest(template = "empty", batch = "zuijin_guard_cuts_swings", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theGuardCutsASwingFromItsStart(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        int again = 50;
        int crashAt = again + ticks(1.16f) + ticks(0.95f);
        everyTick(helper, body, t -> {
            if (t == 0 || t == again || t == again + 18 || t == again + ticks(1.16f) + 14) {
                tap(system, BladeMoves.ATTACK_INPUT);
            }
            if (t == 4) {
                assertEq(helper, "the cleave, 0.2 s in", BladeMoves.CLEAVE_MONTAGE, ref(body));
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 6) {
                assertEq(helper, "⭐ the guard cut the cleave at 0.3 s (its cancel point 1.16 s)",
                        BladeMoves.GUARD_MONTAGE, ref(body));
                assertTrue(helper, "⭐ the string over", !system.isAbilityActive(BladeMoves.MOVES));
                assertTrue(helper, "guarding", system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
            }
            if (t == again - 1) {
                assertTrue(helper, "the guard lowered and over", !system.isAbilityActive(BladeMoves.GUARD));
            }
            if (t == crashAt + 4) {
                assertEq(helper, "the crash, 0.2 s in", BladeMoves.CRASH_MONTAGE, ref(body));
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == crashAt + 6) {
                assertEq(helper, "⭐ the guard cut the crash at 0.3 s (its recovery from 2.49 s)",
                        BladeMoves.GUARD_MONTAGE, ref(body));
                assertTrue(helper, "the string over", !system.isAbilityActive(BladeMoves.MOVES));
                return true;
            }
            return false;
        });
    }

    /** The guard cuts the charge in its wind-up, and the moon drop as it swings, before its recovery. */
    @GameTest(template = "empty", batch = "zuijin_guard_cuts_charge", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theGuardCutsTheChargeAndTheDrop(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        int again = 50;
        int[] drop = {-1};
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (t == 15) {
                assertTrue(helper, "charging, in its wind-up", system.hasTag(EsGameplayTags.STATE_CHARGING)
                        && BladeMoves.CHARGE_MONTAGE.equals(ref(body)));
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 17) {
                assertEq(helper, "⭐ the guard cut the charge", BladeMoves.GUARD_MONTAGE, ref(body));
                assertTrue(helper, "⭐ charging no more", !system.isAbilityActive(BladeMoves.CHARGE)
                        && !system.hasTag(EsGameplayTags.STATE_CHARGING));
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
            }
            if (t == again - 1) {
                assertTrue(helper, "the guard lowered and over", !system.isAbilityActive(BladeMoves.GUARD));
            }
            if (t == again) {
                hold(system, BladeMoves.CHARGE_INPUT);
            }
            if (t == again + 2) {
                system.abilityInputTagReleased(BladeMoves.CHARGE_INPUT);
            }
            if (t > again && drop[0] < 0) {
                if (BladeMoves.RELEASE_MONTAGE.equals(ref(body))) {
                    drop[0] = t;
                } else {
                    assertTrue(helper, "the drop, as the hurried wind-up ends", t <= again + dropTick(2) + 2);
                }
                return false;
            }
            if (drop[0] >= 0 && t == drop[0] + 6) {
                hold(system, BladeMoves.GUARD_INPUT); // 0.3 s: its swing; its recovery from 1.34 s
            }
            if (drop[0] >= 0 && t == drop[0] + 8) {
                assertEq(helper, "⭐ the guard cut the drop", BladeMoves.GUARD_MONTAGE, ref(body));
                assertTrue(helper, "the charge over", !system.isAbilityActive(BladeMoves.CHARGE));
                return true;
            }
            return false;
        });
    }

    // ---- the guard

    /**
     * A blow from in front just after raising the guard is parried — none of it lands; a while after, blocked — a fifth
     * lands, and the guard reels in its hit if it is holding; from behind, all of it; lowering, all of it.
     */
    @GameTest(template = "empty", batch = "zuijin_guard", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theGuardParriesThenBlocksFromTheFrontOnly(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        Pig behind = attacker(helper, 0.2);
        everyTick(helper, body, t -> {
            if (t == 0) {
                assertEq(helper, "the blow lands whole on a body with no guard", BLOW, blow(body, front), 1e-3);
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t == 2) {
                assertTrue(helper, "parrying", system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW));
                assertEq(helper, "⭐ parried, just raised: none of it", 0f, blow(body, front), 1e-4);
            }
            if (t == 8) {
                assertTrue(helper, "⭐ the parry over after its 0.2 s",
                        !system.hasTag(EsGameplayTags.STATE_GUARD_PARRY_WINDOW));
                assertEq(helper, "⭐ blocked: a fifth", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
                assertEq(helper, "raising: no reel", BladeMoves.GUARD_IN, section(body));
            }
            if (t == 30) {
                assertEq(helper, "held", BladeMoves.GUARD_LOOP, section(body));
                assertEq(helper, "⭐ blocked again", BLOW * BladeMoves.GUARD_TAKES, blow(body, front), 1e-3);
            }
            if (t == 31) {
                assertEq(helper, "⭐ held, it reels in its hit", BladeMoves.GUARD_HIT_SECTION, section(body));
            }
            if (t == 40) {
                assertEq(helper, "⭐ from behind: all of it", BLOW, blow(body, behind), 1e-3);
            }
            if (t == 60) {
                assertEq(helper, "back to holding after the hit", BladeMoves.GUARD_LOOP, section(body));
                system.abilityInputTagReleased(BladeMoves.GUARD_INPUT);
            }
            if (t == 61) {
                assertEq(helper, "⭐ let go: lowered", BladeMoves.GUARD_OUT, section(body));
                assertTrue(helper, "⭐ blocking no more", !system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
                assertEq(helper, "⭐ lowering, the blow lands whole", BLOW, blow(body, front), 1e-3);
            }
            if (t == 61 + ticks(1.0f) + 2) {
                assertTrue(helper, "⭐ and the guard is over", !system.isAbilityActive(BladeMoves.GUARD));
                return true;
            }
            return false;
        });
    }

    /** Held long, the guard blocks the whole while, its loop coming round again and again. */
    @GameTest(template = "empty", batch = "zuijin_guard_long", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aGuardHeldLongBlocksTheWholeWhile(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        everyTick(helper, body, t -> {
            if (t == 0) {
                hold(system, BladeMoves.GUARD_INPUT);
            }
            if (t > 1 && t <= 160) {
                assertTrue(helper, "⭐ blocking at " + t + " (" + section(body) + ")",
                        system.hasTag(EsGameplayTags.STATE_GUARD_BLOCKING));
            }
            if (t == 160) {
                assertTrue(helper, "the guard still up", system.isAbilityActive(BladeMoves.GUARD));
                return true;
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

    /** How far it goes: well out of a claw's way. */
    @GameTest(template = "empty", batch = "zuijin_dash_far", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void theDashGoesFar(GameTestHelper helper) {
        Pig body = wearer(helper);
        floorAlongTheCrack(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Vec3 from = body.position();
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.DODGE_INPUT);
            }
            if (t < 3 || system.isAbilityActive(BladeMoves.DODGE)) {
                return false;
            }
            Vec3 went = body.position().subtract(from);
            ESExamples.LOGGER.info("[zuijin] a dash goes {} in {} ticks", went, t);
            assertTrue(helper, "⭐ ahead, " + went, went.z > 4.5 && Math.abs(went.x) < 0.2);
            return true;
        });
    }

    /**
     * A dash costs its stamina as it starts; its start is out of reach of blows, ticks 2 to 5, and nothing else of it.
     */
    @GameTest(template = "empty", batch = "zuijin_dash", timeoutTicks = 140)
    @PrefixGameTestTemplate(false)
    public static void theDashsStartIsOutOfReach(GameTestHelper helper) {
        Pig body = wearer(helper);
        AbilitySystemComponent system = AbilitySystems.of(body);
        Pig front = attacker(helper, 3.5);
        everyTick(helper, body, t -> {
            if (t == 0) {
                tap(system, BladeMoves.DODGE_INPUT);
                assertTrue(helper, "dashing", system.isAbilityActive(BladeMoves.DODGE));
                assertEq(helper, "⭐ paid for", BladeMoves.STAMINA - BladeMoves.DODGE_COST,
                        system.attributes().current(AttributeSets.STAMINA), 1e-3);
            }
            if (t == 1) {
                assertEq(helper, "at 0.05 s a blow lands", BLOW, blow(body, front), 1e-3);
            }
            if (t == 4) {
                assertTrue(helper, "out of reach", system.hasTag(EsGameplayTags.STATE_INVULNERABLE));
                assertEq(helper, "⭐ at 0.2 s a blow does nothing", 0f, blow(body, front), 1e-4);
            }
            if (t == 10) {
                assertTrue(helper, "⭐ in reach again", !system.hasTag(EsGameplayTags.STATE_INVULNERABLE));
                assertEq(helper, "⭐ at 0.5 s it lands", BLOW, blow(body, front), 1e-3);
                return true;
            }
            return false;
        });
    }

    /**
     * A dash pressed in another's start waits for its tail and cuts in there; dashes spend stamina until there is not
     * enough for another, which then does not start; stamina comes back after a second's pause, twenty a second.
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
            if (t == fourth + ticks(0.9f)) {
                assertEq(helper, "⭐ held back the second after the last spend", paidFor(4), stamina, 1e-3);
            }
            if (t == fourth + ticks(2.5f)) {
                float back = stamina - left[0];
                assertTrue(helper, "⭐ then back at twenty a second: " + back + " in about 1.5 s",
                        back >= 25f && back <= 35f);
                return true;
            }
            return false;
        });
    }

    private static float paidFor(int dashes) {
        return BladeMoves.STAMINA - dashes * BladeMoves.DODGE_COST;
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
        leave(helper, player);
        helper.succeed();
    }

    // ---- the fixtures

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
                    leave(helper, body);
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError e) {
                done[0] = true;
                leave(helper, body);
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
