package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.cinderfall.test.DreadmawGameTest.*;
import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ai.AIControllerComponent;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.navigation.NavMoverComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BladeMoves;
import com.lowdragmc.esexamples.cinderfall.DragonLeaps;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.LairComponent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * How the dragon fights as a whole, and what leaves the ground, on the server: its leaps and its dive come down where
 * they should and hurt who is there; up in the air it goes on as it went; a long fight has all of its ways in it and no
 * attack twice running; it recoils from blows on its head, flies home, and killed in the air dies on the ground.
 *
 * <p>The dragon, its floor and its places are {@link DreadmawGameTest}'s.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class DreadmawTacticsGameTest {

    private DreadmawTacticsGameTest() {}

    /** What a fight with it is made of, by its states' names. */
    static final List<String> WAYS = List.of("Press", "Stalk", "Air");

    // ---- its leaps

    /** Onto somebody standing still: its forefeet on them, on the ground, facing them, and they are hurt. */
    @GameTest(template = "empty", batch = "dreadmaw_pounce", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void itsPounceComesDownOnThem(GameTestHelper helper) {
        leapsAt(helper, DragonMoves.POUNCE, EsGameplayTags.STATE_CC_KNOCKED_DOWN, 1.5, 0, 6, 14, Vec3.ZERO);
    }

    /** Onto somebody running across its way: where they get to, not where they were. */
    @GameTest(template = "empty", batch = "dreadmaw_pounce_lead", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void itsPounceLeadsWhoeverRuns(GameTestHelper helper) {
        leapsAt(helper, DragonMoves.POUNCE, EsGameplayTags.STATE_CC_KNOCKED_DOWN, 1.5, 0, -4, 14, new Vec3(0.2, 0, 0));
    }

    /** Out of the air onto them. */
    @GameTest(template = "empty", batch = "dreadmaw_dive", timeoutTicks = 500)
    @PrefixGameTestTemplate(false)
    public static void itsDiveComesDownOnThem(GameTestHelper helper) {
        leapsAt(helper, DragonMoves.DIVE, EsGameplayTags.STATE_CC_AIRBORNE, 4, 10, 7, 13, Vec3.ZERO);
    }

    /** Its tail against a raised guard: a fifth of it, and whoever holds it stays on their feet. */
    @GameTest(template = "empty", batch = "dreadmaw_tail_guarded", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void aGuardStopsItsTail(GameTestHelper helper) {
        againstAGuard(helper, DragonMoves.TAIL_LEFT, 0, -11, DragonMoves.TAIL_DAMAGE * BladeMoves.GUARD_TAKES, null);
    }

    /** No guard stops all its weight. */
    @GameTest(template = "empty", batch = "dreadmaw_dive_guarded", timeoutTicks = 500)
    @PrefixGameTestTemplate(false)
    public static void noGuardStopsItsDive(GameTestHelper helper) {
        againstAGuard(helper, DragonMoves.DIVE, 10, 13, DragonMoves.DIVE_DAMAGE, EsGameplayTags.STATE_CC_AIRBORNE);
    }

    /** {@code attack} on somebody facing it who has held the blade's guard up since it began. */
    private static void againstAGuard(
            GameTestHelper helper, Attack attack, double up, double ahead, float takes, @Nullable GameplayTag leaves) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        Pig guarding = WeaponYard.wear(helper, middle, HeldWeapons.ZUIJIN);
        // as high as a player's chest: its tail goes over a pig
        guarding.setNoGravity(true);
        guarding.setPos(place(middle, 0, ahead, 0.8));
        List<Entity> others = new ArrayList<>(List.of(guarding));
        // out of the air it comes down on whom it fights; with nobody to fight it does not turn round either
        ServerPlayer player = up > 0 ? player(helper) : null;
        if (player != null) {
            canBeFought(player);
            put(player, middle, 1, ahead);
            others.add(player);
        }
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        AbilitySystemComponent theirs = AbilitySystems.of(guarding);
        float[] least = {Float.MAX_VALUE};
        Set<GameplayTag> fell = new HashSet<>();
        everyTick(helper, dragon, others, middle, t -> {
            if (t == 10) {
                standsStill(dragon);
                if (player != null) {
                    ESEntityRuntime.find(dragon, AIControllerComponent.class)
                            .setFocus(player, AIControllerComponent.FOCUS_GAMEPLAY);
                    ESEntityRuntime.find(dragon, CharacterMovementComponent.class)
                            .queueNextMode(MovementModes.FLYING);
                    dragon.teleportTo(middle.x, middle.y + up, middle.z);
                }
            }
            if (t == 40) {
                assertTrue(helper, "⭐ " + attack.name() + " starts",
                        system.tryActivateAbilitiesByTag(GameplayTagContainer.of(attack.ability()), true));
                theirs.abilityInputTagPressed(BladeMoves.GUARD_INPUT);
                assertTrue(helper, "the guard up", theirs.isAbilityActive(BladeMoves.GUARD));
            }
            if (t < 40) {
                return false;
            }
            if (fell.isEmpty()) {
                guarding.lookAt(EntityAnchorArgument.Anchor.FEET, dragon.position());
                guarding.yBodyRot = guarding.getYRot();
            }
            least[0] = Math.min(least[0], guarding.getHealth());
            DreadmawGameTest.FALLS.stream().filter(each -> BodyTags.has(guarding, each)).forEach(fell::add);
            if (system.abilityNamed(attack.id()).isActive()) {
                return false;
            }
            assertEq(helper, "⭐ " + attack.name() + " takes", takes, guarding.getMaxHealth() - least[0], 0.1);
            assertEq(helper, "⭐ and leaves them in", leaves == null ? Set.of() : Set.of(leaves), fell);
            return true;
        });
    }

    /** Whom nothing moves, a creative player, is not left hanging in the air either. */
    @GameTest(template = "empty", batch = "dreadmaw_flung", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void nobodyIsFlungWhoIsNotPushed(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        put(player, middle, 0, 12);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        everyTick(helper, dragon, List.of(player), middle, t -> {
            if (t < 5) {
                return false;
            }
            for (GameType mode : List.of(GameType.CREATIVE, GameType.SURVIVAL)) {
                player.setGameMode(mode);
                WeaponYard.puts(system, DragonMoves.FLUNG, player, dragon, spec -> {});
                assertEq(helper, "⭐ off their feet in " + mode, mode == GameType.SURVIVAL,
                        BodyTags.has(player, EsGameplayTags.STATE_CC_AIRBORNE));
            }
            return true;
        });
    }

    /** Out past where its leaps come down already, after somebody further out: it still leaps at them, not back. */
    @GameTest(template = "empty", batch = "dreadmaw_pounce_out", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void fromTheEdgeOfItsGroundItPouncesOn(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 11);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        double[] least = {0};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            LairComponent lair = ESEntityRuntime.find(dragon, LairComponent.class);
            if (t == 0) {
                lair.setCentre(new Vector3f(0f, 0f, 20f));
                lair.setWakeRadius(40f);
                lair.setRoamRadius(18f);
            }
            if (t == 10) {
                assertTrue(helper, "it has chosen them", lair.target() == player);
                assertEq(helper, "so far out it stands", 20, dragon.position().distanceTo(lair.centre()), 0.2);
                standsStill(dragon);
            }
            if (t == 40) {
                player.setHealth(player.getMaxHealth());
                assertTrue(helper, "it starts", system.tryActivateAbilitiesByTag(
                        GameplayTagContainer.of(DragonMoves.POUNCE.ability()), true));
            }
            double on = middle.z - dragon.getZ();
            least[0] = Math.min(least[0], on);
            if (t < 45 || system.abilityNamed(DragonMoves.POUNCE.id()).isActive()) {
                return false;
            }
            assertTrue(helper, "⭐ never back: " + least[0], least[0] > -0.3);
            assertTrue(helper, "⭐ on, and no further than its least leap: " + on, on > 2 && on < 4);
            assertTrue(helper, "⭐ on them", player.getHealth() < player.getMaxHealth());
            return true;
        });
    }

    /**
     * The brain stopped once it has chosen whom to fight, the dragon does {@code attack} at them.
     *
     * @param leaves what it leaves them in as it lands on them
     * @param up     how high over the floor it hovers first; 0 for on its feet
     * @param right  where they stand, {@code ahead} as well
     * @param run    how far they go a tick
     */
    private static void leapsAt(
            GameTestHelper helper, Attack attack, GameplayTag leaves, double sends, double up, double right,
            double ahead, Vec3 run) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, right, ahead);
        // beside them, for how far it sends a body: a player here has no client to move them
        Cow beside = EntityType.COW.create(helper.getLevel());
        beside.removeAllGoals(each -> true);
        beside.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        beside.setHealth(1000);
        put(beside, middle, right, ahead);
        helper.getLevel().addFreshEntity(beside);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        int[] landed = {-1};
        double[] top = {0};
        double[] off = {99, 180};
        float[] health = {0};
        Set<GameplayTag> fell = new HashSet<>();
        Vec3[] stood = {null};
        double[] moved = {0, 0};
        everyTick(helper, dragon, List.of(player, beside), middle, t -> {
            DreadmawGameTest.FALLS.stream().filter(each -> BodyTags.has(player, each)).forEach(fell::add);
            if (t == 10) {
                assertTrue(helper, "it has chosen them",
                        ESEntityRuntime.find(dragon, LairComponent.class).target() == player);
                standsStill(dragon);
                ESEntityRuntime.find(dragon, AIControllerComponent.class)
                        .setFocus(player, AIControllerComponent.FOCUS_GAMEPLAY);
                if (up > 0) {
                    mover.queueNextMode(MovementModes.FLYING);
                    dragon.teleportTo(middle.x, middle.y + up, middle.z);
                }
            }
            if (t < 40) {
                return false;
            }
            if (t == 40) {
                health[0] = player.getHealth();
                assertTrue(helper, "⭐ " + attack.name() + " starts",
                        system.tryActivateAbilitiesByTag(GameplayTagContainer.of(attack.ability()), true));
            }
            boolean struck = player.getHealth() < health[0];
            if (landed[0] < 0 && !struck) {
                Vec3 to = player.position().add(run);
                player.moveTo(to.x, middle.y, to.z);
                player.setKnownMovement(run);
                stood[0] = new Vec3(to.x + 1, middle.y, to.z);
                beside.moveTo(stood[0]);
            } else if (stood[0] != null) {
                moved[0] = Math.max(moved[0], beside.position().subtract(stood[0]).horizontalDistance());
                moved[1] = Math.max(moved[1], beside.getY() - middle.y);
            }
            double over = dragon.getY() - middle.y;
            top[0] = Math.max(top[0], over);
            if (landed[0] < 0) {
                // until it is down and they are thrown off by it
                Vec3 feet = dragon.position().add(
                        Vec3.directionFromRotation(0f, dragon.yBodyRot).scale(DragonLeaps.FOREFEET));
                Vec3 way = player.position().subtract(dragon.position());
                off[0] = feet.subtract(player.position()).horizontalDistance();
                off[1] = Mth.wrapDegrees(Math.toDegrees(Mth.atan2(-way.x, way.z)) - dragon.yBodyRot);
                landed[0] = t > 60 && over < 0.05 ? t : -1;
            }
            if (system.abilityNamed(attack.id()).isActive()) {
                assertTrue(helper, "it ends", t < 200);
                return false;
            }
            String what = String.format(Locale.ROOT,
                    "%s: down after %d ticks, %.1f high at most, its forefeet %.2f off them, %.1f° off, hurt them %.1f, "
                            + "sent who stood beside them %.1f off, %.1f up",
                    attack.name(), landed[0] - 40, top[0], off[0], off[1], health[0] - player.getHealth(), moved[0],
                    moved[1]);
            ESExamples.LOGGER.info("[dreadmaw] {}", what);
            assertTrue(helper, "⭐ off the ground, " + what, top[0] > up + 1);
            assertTrue(helper, "⭐ on the ground again, " + what, landed[0] > 0 && !mover.isAirborne() && over < 0.05);
            assertTrue(helper, "⭐ on them, " + what, off[0] < 2.5);
            assertTrue(helper, "⭐ facing them, " + what, Math.abs(off[1]) < 30);
            assertTrue(helper, "⭐ it hurts them, " + what, struck);
            assertEq(helper, "⭐ and leaves them in, " + what, Set.of(leaves), fell);
            assertTrue(helper, "⭐ sent off its feet, and from under it, " + what, moved[0] > sends && moved[1] > 0.3);
            return true;
        });
    }

    /** Backwards out of their reach, and down facing the way it did. */
    @GameTest(template = "empty", batch = "dreadmaw_leap_back", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void itsLeapBackTakesItOutOfReach(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        double[] top = {0};
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t == 5) {
                standsStill(dragon);
            }
            if (t == 30) {
                assertTrue(helper, "it starts", system.tryActivateAbilitiesByTag(
                        GameplayTagContainer.of(DragonMoves.LEAP_BACK.ability()), true));
            }
            top[0] = Math.max(top[0], dragon.getY() - middle.y);
            if (t < 40 || system.abilityNamed(DragonMoves.LEAP_BACK.id()).isActive()) {
                return false;
            }
            Vec3 off = dragon.position().subtract(middle);
            ESExamples.LOGGER.info("[dreadmaw] leap back: {} , {} high", off, top[0]);
            assertTrue(helper, "⭐ back, not " + off, off.z > 6 && Math.abs(off.x) < 0.5);
            assertTrue(helper, "⭐ through the air: " + top[0], top[0] > 1);
            assertTrue(helper, "⭐ and down again: " + off, Math.abs(off.y) < 0.05 && !mover.isAirborne());
            assertEq(helper, "facing as it did", 180, Mth.positiveModulo(dragon.yBodyRot, 360f), 3);
            return true;
        });
    }

    /** With no floor behind it, or no ground of its own, it does not leap back. */
    @GameTest(template = "empty", batch = "dreadmaw_leap_room", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void itDoesNotLeapBackOffTheEdge(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        int back = system.abilityNamed(DragonMoves.LEAP_BACK.id()).handle();
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t < 20) {
                if (t == 5) {
                    standsStill(dragon);
                }
                return false;
            }
            LairComponent lair = ESEntityRuntime.find(dragon, LairComponent.class);
            assertTrue(helper, "⭐ with room behind it, it may", system.canActivateAbility(back));
            lair.setRoamRadius(8f);
            assertTrue(helper, "⭐ not off its own ground", !system.canActivateAbility(back));
            lair.setRoamRadius(40f);
            dragon.teleportTo(middle.x, middle.y, middle.z + 24);
            assertTrue(helper, "⭐ not off the edge of the floor", !system.canActivateAbility(back));
            return true;
        });
    }

    /** Whoever it flies at is gone in the middle of it: it turns for home, and comes down on nobody. */
    @GameTest(template = "empty", batch = "dreadmaw_run_gone", timeoutTicks = 13000)
    @PrefixGameTestTemplate(false)
    public static void leftAloneInItsFireRunItGoesHome(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        int[] left = {-1};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            player.setHealth(player.getMaxHealth());
            put(player, middle, 9 * Math.sin(t * 0.01), 9 * Math.cos(t * 0.01));
            List<String> states = brain(dragon).getActiveStateNames();
            if (t == 120) {
                DreadmawSignatureGameTest.applied(system, DragonMoves.ABLAZE_EFFECT, null, 0);
            }
            if (left[0] < 0) {
                // on fire it goes along the ground no more, and is up once a minute: every other time it does one
                assertTrue(helper, "a fire run inside 600 seconds", t < 12000);
                if (states.contains("Fire Run") && system.abilityNamed(DragonMoves.FIRE_RUN.id()).isActive()) {
                    player.setGameMode(GameType.CREATIVE);
                    left[0] = t;
                }
                return false;
            }
            assertTrue(helper, "⭐ no dive at nobody", !system.abilityNamed(DragonMoves.DIVE.id()).isActive());
            assertTrue(helper, "⭐ home inside 30 seconds: " + states, t < left[0] + 600);
            assertTrue(helper, "⭐ done with the fight: " + states, t < left[0] + 5 || !states.contains("Fight"));
            return lies(dragon);
        });
    }

    /** Taking off it goes on as it went once its montage lets go: no tick of it stops short or jumps. */
    @GameTest(template = "empty", batch = "dreadmaw_take_off", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void takingOffItFliesOnAsItWent(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        List<Vec3> steps = new ArrayList<>();
        Vec3[] last = {middle};
        int[] over = {-1};
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t == 5) {
                standsStill(dragon);
            }
            if (t == 30) {
                assertTrue(helper, "it starts", system.tryActivateAbilitiesByTag(
                        GameplayTagContainer.of(DragonMoves.TAKE_OFF.ability()), true));
            }
            if (t > 30) {
                steps.add(dragon.position().subtract(last[0]).scale(20));
            }
            last[0] = dragon.position();
            if (over[0] < 0 && t > 40 && !system.abilityNamed(DragonMoves.TAKE_OFF.id()).isActive()) {
                over[0] = steps.size();
            }
            if (over[0] < 0 || steps.size() < over[0] + 6) {
                return false;
            }
            StringBuilder told = new StringBuilder();
            for (int i = over[0] - 10; i < steps.size(); i++) {
                told.append(String.format(Locale.ROOT, i == over[0] ? " | %.1f/%.1f" : " %.1f/%.1f",
                        steps.get(i).horizontalDistance(), steps.get(i).y));
            }
            ESExamples.LOGGER.info("[dreadmaw] take off, along/up a second by tick:{}", told);
            assertTrue(helper, "⭐ up in the air: " + (dragon.getY() - middle.y), dragon.getY() - middle.y > 6);
            assertTrue(helper, "⭐ on its wings", mover.isFlying());
            // nothing asks it to go anywhere here, so it glides to a halt
            for (int i = over[0] - 6; i < steps.size(); i++) {
                double now = steps.get(i).horizontalDistance();
                double before = steps.get(i - 1).horizontalDistance();
                assertTrue(helper, "⭐ no tick stops it short:" + told, Math.abs(now - before) < 2);
                assertTrue(helper, "⭐ or drops it:" + told, steps.get(i).y > -1);
            }
            return true;
        });
    }

    /** Flying over somebody it breathes fire on the ground under its way: they burn as it comes over them. */
    @GameTest(template = "empty", batch = "dreadmaw_fire_run", timeoutTicks = 500)
    @PrefixGameTestTemplate(false)
    public static void flyingOverThemItBurnsThem(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 6);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        NavMoverComponent wings = ESEntityRuntime.find(dragon, NavMoverComponent.class);
        double[] burnt = {99};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            // nothing hurts a player in their first three seconds
            if (t == 60) {
                standsStill(dragon);
                mover.queueNextMode(MovementModes.FLYING);
                dragon.teleportTo(middle.x, middle.y + 7.5, middle.z + 14);
            }
            if (t < 62) {
                return false;
            }
            wings.requestDirectMove(new Vector3f(0, 0, -mover.modifiedMaxSpeed()));
            if (t == 70) {
                player.setHealth(player.getMaxHealth());
                assertTrue(helper, "it starts", system.tryActivateAbilitiesByTag(
                        GameplayTagContainer.of(DragonMoves.FIRE_RUN.ability()), true));
            }
            if (burnt[0] > 90 && player.getHealth() < player.getMaxHealth()) {
                burnt[0] = dragon.getZ() - player.getZ();
            }
            if (t < 80 || system.abilityNamed(DragonMoves.FIRE_RUN.id()).isActive()) {
                return false;
            }
            ESExamples.LOGGER.info("[dreadmaw] fire run: they burnt with it {} short of them, {} up; hurt them {}",
                    burnt[0], dragon.getY() - middle.y, player.getMaxHealth() - player.getHealth());
            assertTrue(helper, "⭐ it burns them, not only what it set alight: "
                    + (player.getMaxHealth() - player.getHealth()),
                    player.getMaxHealth() - player.getHealth() >= DragonMoves.BREATH_DAMAGE);
            assertTrue(helper, "⭐ as it comes over them, not from far off: " + burnt[0],
                    burnt[0] < 14 && burnt[0] > -4);
            assertTrue(helper, "it keeps its height: " + (dragon.getY() - middle.y),
                    Math.abs(dragon.getY() - middle.y - 7.5) < 1.5);
            return true;
        });
    }

    // ---- a fight

    /**
     * A hundred seconds of it with somebody who keeps moving: close to them, away from them and over them by turns, no
     * attack twice running, not up again before its rest from that is over, and never up for long.
     */
    @GameTest(template = "empty", batch = "dreadmaw_long_fight", timeoutTicks = 6000)
    @PrefixGameTestTemplate(false)
    public static void aFightHasAllOfItsWaysInIt(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 12);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        Map<String, Integer> spent = new TreeMap<>();
        List<String> begun = new ArrayList<>();
        List<Integer> tookOff = new ArrayList<>();
        Attack[] doing = {null};
        double[] air = {0, 0, 0, 99};
        double[] took = {0};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            took[0] += player.getMaxHealth() - player.getHealth();
            player.setHealth(player.getMaxHealth());
            double round = t * 0.010;
            double far = 9 + 5 * Math.sin(t * 0.011);
            put(player, middle, far * Math.sin(round), far * Math.cos(round));
            List<String> states = brain(dragon).getActiveStateNames();
            if (states.size() > 2) {
                spent.merge(states.get(2), 1, Integer::sum);
            }
            assertTrue(helper, "⭐ in the fight without a break: " + states, spent.isEmpty() || states.contains("Fight"));
            Attack now = null;
            for (Attack attack : DragonMoves.ATTACK_LIST) {
                now = system.abilityNamed(attack.id()).isActive() ? attack : now;
            }
            if (now != null && now != doing[0]) {
                String before = begun.isEmpty() ? "" : begun.getLast();
                assertTrue(helper, "⭐ not " + now.kind() + " twice running: " + begun, !now.kind().equals(before));
                begun.add(now.kind());
                if (now == DragonMoves.TAKE_OFF) {
                    assertTrue(helper, "⭐ not up again within 25 seconds: " + tookOff + ", " + t,
                            tookOff.isEmpty() || t - tookOff.getLast() > 500);
                    tookOff.add(t);
                }
            }
            doing[0] = now;
            double up = dragon.getY() - middle.y;
            boolean soars = states.contains("Air") && mover.isFlying();
            air[0] = soars ? air[0] + 1 : 0;
            air[1] = Math.max(air[1], air[0]);
            air[2] = Math.max(air[2], up);
            if (states.contains("Soar") || states.contains("Come Round") || states.contains("Fire Run")) {
                air[3] = Math.min(air[3], up);
            }
            assertTrue(helper, "it stays over its floor: " + dragon.position().subtract(middle), up > -1);
            // which comes next is by chance: until it has had them all
            boolean all = WAYS.stream().allMatch(way -> spent.getOrDefault(way, 0) > 80);
            if (t < 2000 || !all && t < 5000) {
                return false;
            }
            ESExamples.LOGGER.info("[dreadmaw] in {} s: ticks {}, begun {}, dealt {}; in the air {} ticks at most, "
                    + "{} to {} high", t / 20, spent, begun, took[0], air[1], air[3], air[2]);
            assertTrue(helper, "⭐ some of each of its ways: " + spent, all);
            assertTrue(helper, "⭐ never up longer than 16 seconds: " + air[1], air[1] < 320);
            assertTrue(helper, "⭐ and high enough up: " + air[3] + " to " + air[2], air[3] > 4 && air[2] < 20);
            assertTrue(helper, "⭐ it hurts them: " + took[0], took[0] > 40);
            return true;
        });
    }

    /** Walls across its round, higher than it flies: it goes up over them, and none holds it. */
    @GameTest(template = "empty", batch = "dreadmaw_over", timeoutTicks = 6400)
    @PrefixGameTestTemplate(false)
    public static void itFliesOverWhatStandsInItsWay(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 12);
        Vec3 round = player.position();
        walls(helper, round, Blocks.STONE.defaultBlockState());
        int[] flown = {0, 0, 0};
        Vec3[] last = {dragon.position()};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            player.setHealth(player.getMaxHealth());
            put(player, middle, 0, 12);
            List<String> states = brain(dragon).getActiveStateNames();
            boolean flies = states.contains("Soar") || states.contains("Come Round") || states.contains("Fire Run");
            flown[0] += flies ? 1 : 0;
            flown[1] += flies && dragon.horizontalCollision ? 1 : 0;
            flown[2] = flies && dragon.position().distanceTo(last[0]) < 0.1 ? flown[2] + 1 : 0;
            last[0] = dragon.position();
            boolean done = flown[0] > 80 && flown[1] > 0;
            if (done || flown[2] >= 10 || t >= 6000) {
                walls(helper, round, Blocks.AIR.defaultBlockState());
            }
            assertTrue(helper, "⭐ nothing holds it: " + dragon.position().subtract(middle) + states, flown[2] < 10);
            assertTrue(helper, "it comes against a wall inside 300 seconds: " + flown[0] + ", " + flown[1], t < 6000);
            return done;
        });
    }

    /** Seven walls out from {@code round}, across the way of whoever flies about it: none where the dragon wakes. */
    private static void walls(GameTestHelper helper, Vec3 round, BlockState of) {
        for (int i = -3; i <= 3; i++) {
            Vec3 out = Vec3.directionFromRotation(0f, 180f + i * 45f);
            for (int far = 14; far <= 20; far++) {
                BlockPos at = BlockPos.containing(round.add(out.scale(far)));
                for (BlockPos each : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 12, 1))) {
                    helper.getLevel().setBlock(each, of, 2);
                }
            }
        }
    }

    /** What it does without leaving the ground, where alone it recoils. */
    private static final List<Attack> ON_ITS_FEET = DragonMoves.ATTACK_LIST.stream()
            .filter(attack -> !List.of(DragonMoves.POUNCE, DragonMoves.LEAP_BACK, DragonMoves.TAKE_OFF,
                            DragonMoves.FIRE_RUN, DragonMoves.DIVE, DragonMoves.LANCE, DragonMoves.PYRE)
                    .contains(attack))
            .toList();

    /** Its head struck again and again it recoils, out of whatever it was doing, and not again at once. */
    @GameTest(template = "empty", batch = "dreadmaw_recoil", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void struckInTheHeadItRecoils(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 11);
        Villager striker = striker(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        int[] at = {-1, 0};
        everyTick(helper, dragon, List.of(player, striker), middle, t -> {
            player.setHealth(player.getMaxHealth());
            boolean recoils = system.abilityNamed(DragonMoves.RECOIL_ID).isActive();
            if (at[0] < 0) {
                Attack doing = null;
                for (Attack attack : ON_ITS_FEET) {
                    doing = system.abilityNamed(attack.id()).isActive() ? attack : doing;
                }
                // it may well begin with a leap
                assertTrue(helper, "it attacks on its feet inside 40 seconds", t < 800);
                assertTrue(helper, "and does not recoil before it is struck", !recoils);
                if (doing != null) {
                    // struck() heals it: what counts here is only where
                    for (int i = 0; i < 4; i++) {
                        struck(striker, dragon, headOf(dragon));
                    }
                    at[0] = t;
                }
                return false;
            }
            int since = t - at[0];
            if (since == 4) {
                assertTrue(helper, "⭐ it recoils: " + brain(dragon).getActiveStateNames() + playing(dragon), recoils);
                assertTrue(helper, "⭐ out of what it did", DragonMoves.ATTACK_LIST.stream()
                        .noneMatch(attack -> system.abilityNamed(attack.id()).isActive()));
            }
            at[1] += since > 40 && recoils ? 1 : 0;
            if (since == 60) {
                assertTrue(helper, "on its feet, as it has to be to recoil", !mover.isFlying());
                for (int i = 0; i < 4; i++) {
                    struck(striker, dragon, headOf(dragon));
                }
            }
            assertTrue(helper, "⭐ not again so soon", at[1] == 0);
            return since > 100;
        });
    }

    // ---- home, and its end

    /** Left a good way from home, it takes off, flies there and comes down on it, the way it lay. */
    @GameTest(template = "empty", batch = "dreadmaw_flies_home", timeoutTicks = 1500)
    @PrefixGameTestTemplate(false)
    public static void itFliesHomeFromFarOff(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        CharacterMovementComponent mover = ESEntityRuntime.find(dragon, CharacterMovementComponent.class);
        List<String> seen = new ArrayList<>();
        double[] top = {0};
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t == 20) {
                Vec3 away = place(middle, 18, -18, 0);
                dragon.teleportTo(away.x, away.y, away.z);
            }
            if (t <= 20) {
                return false;
            }
            List<String> states = brain(dragon).getActiveStateNames();
            if (seen.isEmpty() || !seen.getLast().equals(states.getLast())) {
                seen.add(states.getLast());
            }
            top[0] = Math.max(top[0], dragon.getY() - middle.y);
            if (!states.contains("Lie Down")) {
                assertTrue(helper, "⭐ home inside 45 seconds, not " + seen + " at "
                        + dragon.position().subtract(middle), t < 900);
                return false;
            }
            double off = dragon.position().distanceTo(middle);
            float home = ESEntityRuntime.find(dragon, LairComponent.class).homeYaw();
            ESExamples.LOGGER.info("[dreadmaw] flew home by tick {}: {}, {} high, {} off, {}° off", t, seen, top[0], off,
                    Mth.wrapDegrees(dragon.yBodyRot - home));
            assertTrue(helper, "⭐ by air: " + seen, seen.contains("Fly Home") && seen.contains("Come Down"));
            assertTrue(helper, "high up: " + top[0], top[0] > 5);
            assertTrue(helper, "⭐ onto it: " + off, off < 1.5);
            assertTrue(helper, "⭐ on its feet", !mover.isAirborne());
            assertEq(helper, "⭐ the way it lay", 0, Mth.wrapDegrees(dragon.yBodyRot - home), 6);
            return true;
        });
    }

    /** Killed up in the air it falls, and dies where it comes down. */
    @GameTest(template = "empty", batch = "dreadmaw_dies_aloft", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void killedInTheAirItFallsFirst(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        int[] at = {-1, -1};
        everyTick(helper, dragon, List.of(), middle, t -> {
            if (t == 5) {
                standsStill(dragon);
            }
            if (t == 30) {
                assertTrue(helper, "it starts", system.tryActivateAbilitiesByTag(
                        GameplayTagContainer.of(DragonMoves.TAKE_OFF.ability()), true));
            }
            if (t < 74) {
                return false;
            }
            double up = dragon.getY() - middle.y;
            if (at[0] < 0) {
                assertTrue(helper, "up in the air: " + up, up > 4);
                dragon.hurt(dragon.damageSources().genericKill(), Float.MAX_VALUE);
                at[0] = t;
                return false;
            }
            if (dragon.isRemoved()) {
                assertTrue(helper, "⭐ it came down first", at[1] > 0);
                ESExamples.LOGGER.info("[dreadmaw] killed in the air: down after {} ticks, gone after {}",
                        at[1] - at[0], t - at[0]);
                assertTrue(helper, "⭐ and had all of its death there: " + (t - at[1]),
                        t - at[1] >= (DragonMoves.DEATH_SECONDS + DragonMoves.DEATH_LINGERS) * 20 - 2);
                return true;
            }
            if (t > at[0] + 1) {
                assertTrue(helper, "⭐ its death plays: " + playing(dragon),
                        playing(dragon).contains("dreadmaw_death"));
            }
            if (at[1] < 0 && up < 0.05) {
                at[1] = t;
            }
            assertTrue(helper, "⭐ gone inside 12 seconds", t - at[0] < 240);
            return false;
        });
    }
}
