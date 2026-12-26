package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.clip.Clip;
import com.lowdragmc.entitystudio.core.clip.Track;
import com.lowdragmc.entitystudio.core.clip.TrackPath;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.core.movement.turn.TurnMode;
import com.lowdragmc.entitystudio.core.movement.turn.TurnOverride;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAssets;
import com.lowdragmc.entitystudio.runtime.ai.AIControllerComponent;
import com.lowdragmc.entitystudio.runtime.collision.ColliderComponent;
import com.lowdragmc.entitystudio.runtime.combat.AttackWindow;
import com.lowdragmc.entitystudio.runtime.combat.Attacks;
import com.lowdragmc.entitystudio.runtime.combat.BodyTags;
import com.lowdragmc.entitystudio.runtime.combat.BossBarComponent;
import com.lowdragmc.entitystudio.runtime.combat.EsDamage;
import com.lowdragmc.entitystudio.runtime.combat.Hit;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntities;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.movement.CharacterMovementComponent;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.statetree.StateTreeComponent;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BurnsAwayComponent;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.DragonMoves;
import com.lowdragmc.esexamples.cinderfall.DragonMoves.Attack;
import com.lowdragmc.esexamples.cinderfall.DreadmawLook;
import com.lowdragmc.esexamples.cinderfall.LairComponent;
import com.lowdragmc.esexamples.test.ExampleTests;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * The dragon Dreadmaw on the server ({@link DragonMoves}): a whole visit to its lair, from its sleep to its sleep again;
 * its way home after a reload, and whom it leaves be; where each of its blows lands and where it does not; how much a
 * blow hurts by the part it strikes, at rest and in the middle of a move; and its death. What is drawn and heard is not
 * covered here.
 *
 * <p>Places are the dragon's own: blocks to its right and ahead of it. It stands facing north. Each test in a batch of
 * its own, on a floor of its own over the test's area: the floor is as wide as a dozen tests.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class DreadmawGameTest {

    /** The floor's half width, and how far over the test's corner it lies. */
    private static final int FLOOR = 30;

    private static final int UP = 12;

    private DreadmawGameTest() {}

    // ---- a visit

    /**
     * Asleep, whoever cannot be fought standing by; awake for one who can, its bar up, then fighting: several moves of
     * its own, some of which land. Left, it walks home, turns to how it lay, lies down there and heals.
     */
    @GameTest(template = "empty", batch = "dreadmaw_visit", timeoutTicks = 6000)
    @PrefixGameTestTemplate(false)
    public static void itFightsWhoeverComesAndGoesHomeOnceTheyLeave(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        player.setGameMode(GameType.CREATIVE);
        put(player, middle, 2, 11);
        StateTreeComponent brain = brain(dragon);
        BossBarComponent bar = ESEntityRuntime.find(dragon, BossBarComponent.class);
        LairComponent lair = ESEntityRuntime.find(dragon, LairComponent.class);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        Set<String> used = new TreeSet<>();
        int[] phase = {0, 0};
        float[] took = {0f};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            int now = t - phase[1];
            List<String> states = brain.getActiveStateNames();
            String at = " (part " + phase[0] + ", tick " + now + ", " + states + ")";
            took[0] += player.getMaxHealth() - player.getHealth();
            player.setHealth(player.getMaxHealth());
            for (Attack attack : DragonMoves.ATTACK_LIST) {
                if (system.abilityNamed(attack.id()).isActive()) {
                    used.add(attack.name());
                }
            }
            switch (phase[0]) {
                case 0 -> {
                    if (now < 40) {
                        return false;
                    }
                    assertTrue(helper, "⭐ asleep, a creative player beside it" + at,
                            states.contains("Asleep") && system.hasTag(DragonMoves.ASLEEP));
                    assertTrue(helper, "no bar for one asleep", !bar.isVisible());
                    canBeFought(player);
                }
                case 1 -> {
                    if (!states.contains("Wake")) {
                        assertTrue(helper, "⭐ woken at once by one in survival" + at, now < 10);
                        return false;
                    }
                    assertTrue(helper, "⭐ its bar up" + at, bar.isVisible());
                }
                case 2 -> {
                    if (!states.contains("Fight")) {
                        assertTrue(helper, "⭐ up and fighting inside six seconds" + at, now < 120);
                        return false;
                    }
                    used.clear();
                    took[0] = 0f;
                }
                case 3 -> {
                    // about its home at a walk, nearer and further, so that no one move suits; then standing still, so
                    // that what it does lands. Not about the dragon: it would follow them out of its ground
                    int walked = Math.min(now, 600);
                    double round = walked * 0.012;
                    double far = 10.5 + 4.5 * Math.sin(walked * 0.013);
                    put(player, middle, far * Math.sin(round), far * Math.cos(round));
                    assertTrue(helper, "it stays in the fight" + at, states.contains("Fight"));
                    if (now < 900) {
                        return false;
                    }
                    ESExamples.LOGGER.info("[dreadmaw] in 45 s: used {}, dealt {}", used, took[0]);
                    assertTrue(helper, "⭐ at least four moves of its own in 45 seconds, not " + used, used.size() >= 4);
                    // which of its moves these are is a throw of the dice, and some hurt little
                    assertTrue(helper, "⭐ and some landed: " + took[0], took[0] >= 10f);
                    system.attributes().setBase(AttributeSets.HEALTH, 100f);
                    put(player, middle, 0, 70);
                }
                case 4 -> {
                    if (!states.contains("Lie Down")) {
                        assertTrue(helper, "⭐ home and lying down inside 40 seconds" + at + " at "
                                + dragon.position().subtract(middle), now < 800);
                        return false;
                    }
                    ESExamples.LOGGER.info("[dreadmaw] home after {} ticks, {} off, {}° off", now,
                            dragon.position().distanceTo(middle),
                            Mth.wrapDegrees(dragon.yBodyRot - lair.homeYaw()));
                    assertTrue(helper, "⭐ where it lay: " + dragon.position().distanceTo(middle),
                            dragon.position().distanceTo(middle) < 3.2);
                    assertEq(helper, "⭐ the way it lay", 0,
                            Mth.wrapDegrees(dragon.yBodyRot - lair.homeYaw()), 6);
                    assertTrue(helper, "⭐ its bar gone", !bar.isVisible());
                }
                default -> {
                    if (dragon.getHealth() < DragonMoves.HEALTH) {
                        assertTrue(helper, "⭐ whole again inside 25 seconds, not " + dragon.getHealth() + at, now < 500);
                        return false;
                    }
                    assertTrue(helper, "asleep still" + at, system.hasTag(DragonMoves.ASLEEP));
                    return true;
                }
            }
            phase[0]++;
            phase[1] = t;
            return false;
        });
    }

    // ---- its home, and whom it leaves

    /** Saved while it is away from home, it is asleep where it was as its world comes back, then gets up and goes home. */
    @GameTest(template = "empty", batch = "dreadmaw_reload", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void itGoesHomeOnceItsWorldComesBack(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity saved = dragon(helper, middle);
        List<StudioLivingEntity> back = new ArrayList<>();
        everyTick(helper, saved, back, middle, t -> {
            if (t < 10) {
                return false;
            }
            if (t == 10) {
                CompoundTag tag = new CompoundTag();
                assertTrue(helper, "it is saved", saved.save(tag));
                saved.discard();
                StudioLivingEntity again = (StudioLivingEntity)
                        EntityType.loadEntityRecursive(tag, helper.getLevel(), loaded -> loaded);
                Vec3 away = place(middle, 0, 14, 0);
                again.moveTo(away.x, away.y, away.z, 90f, 0f);
                helper.getLevel().addFreshEntity(again);
                back.add(again);
                return false;
            }
            StudioLivingEntity dragon = back.getFirst();
            double off = dragon.position().distanceTo(middle);
            if (t == 30) {
                assertTrue(helper, "asleep where it was: " + off, off > 13 && lies(dragon));
            }
            if (t < 60 || off > 3.2 || !brain(dragon).getActiveStateNames().contains("Lie Down")) {
                assertTrue(helper, "⭐ home inside 40 seconds, not " + off + " off, "
                        + brain(dragon).getActiveStateNames(), t < 800);
                return false;
            }
            float home = ESEntityRuntime.find(dragon, LairComponent.class).homeYaw();
            assertEq(helper, "⭐ the way it lay at first", 0, Mth.wrapDegrees(home - 180f), 0.5);
            assertEq(helper, "⭐ and lies again", 0, Mth.wrapDegrees(dragon.yBodyRot - home), 6);
            return true;
        });
    }

    /** Saved up in the air it comes back on its wings, and down on them: it does not drop, whoever is there or nobody. */
    @GameTest(template = "empty", batch = "dreadmaw_reload_aloft", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void savedAloftItComesBackOnItsWings(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity first = dragon(helper, middle);
        ServerPlayer player = player(helper);
        List<Entity> others = new ArrayList<>(List.of(player));
        StudioLivingEntity[] now = {first};
        // with somebody there it fights once it is down, and may be up again in a leap
        boolean[] landed = {false};
        everyTick(helper, first, others, middle, t -> {
            if (t < 10) {
                return false;
            }
            int since = (t - 10) % 200;
            boolean somebody = t >= 210;
            if (since == 0) {
                standsStill(now[0]);
                Vec3 up = place(middle, 0, -12, 20);
                now[0].moveTo(up.x, up.y, up.z, 180f, 0f);
                ESEntityRuntime.find(now[0], CharacterMovementComponent.class).queueNextMode(MovementModes.FLYING);
                if (somebody) {
                    canBeFought(player);
                    put(player, middle, 0, 12);
                }
            }
            if (since == 5) {
                CompoundTag tag = new CompoundTag();
                assertTrue(helper, "it is saved", now[0].save(tag));
                now[0].discard();
                now[0] = (StudioLivingEntity) EntityType.loadEntityRecursive(tag, helper.getLevel(), loaded -> loaded);
                helper.getLevel().addFreshEntity(now[0]);
                others.add(now[0]);
                landed[0] = false;
            }
            if (since <= 10) {
                return false;
            }
            player.setHealth(player.getMaxHealth());
            String told = (somebody ? " with somebody there, " : " with nobody there, ") + (since - 5) + " ticks after: "
                    + brain(now[0]).getActiveStateNames() + " " + (now[0].getY() - middle.y) + " up";
            if (since == 11) {
                assertTrue(helper, "⭐ on its way down, or home" + told,
                        brain(now[0]).getActiveStateNames().contains(somebody ? "Come Down" : "Fly Home"));
                assertTrue(helper, "⭐ from where it was" + told, now[0].getY() - middle.y > 18);
            }
            assertEq(helper, "⭐ unhurt by it" + told, now[0].getMaxHealth(), now[0].getHealth());
            landed[0] |= now[0].getY() - middle.y < 0.5;
            if (since == 160) {
                assertTrue(helper, "⭐ down on the floor by then" + told, landed[0]);
            }
            return somebody && since > 160;
        });
    }

    /** Carried far from its ground it lives where it is put: it sleeps on, and wakes for who comes near it there. */
    @GameTest(template = "empty", batch = "dreadmaw_carried", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void carriedFarOffItLivesThere(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, place(middle, -27, -27, 0));
        ServerPlayer player = player(helper);
        player.setGameMode(GameType.CREATIVE);
        put(player, middle, 0, 0);
        Vec3 there = place(middle, 27, 27, 0);
        everyTick(helper, dragon, List.of(player), middle, t -> {
            if (t == 40) {
                dragon.teleportTo(there.x, there.y, there.z);
            }
            if (t == 140) {
                Vec3 home = ESEntityRuntime.find(dragon, LairComponent.class).home();
                assertTrue(helper, "⭐ its home is there: " + home.subtract(there), home.distanceTo(there) < 1);
                assertTrue(helper, "⭐ asleep, where it was put", lies(dragon) && dragon.position().distanceTo(there) < 1);
                canBeFought(player);
                put(player, middle, 15, 20);
            }
            assertTrue(helper, "⭐ who comes near it there wakes it", t < 160 || !lies(dragon));
            return t >= 160;
        });
    }

    /**
     * Somebody out of its reach it goes after for a while, on its wings too, and then leaves be, asleep under them, until
     * they are down.
     */
    @GameTest(template = "empty", batch = "dreadmaw_pillar", timeoutTicks = 2400)
    @PrefixGameTestTemplate(false)
    public static void itGivesUpOnWhoeverItCannotReach(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        int[] slept = {-1, -1};
        everyTick(helper, dragon, List.of(player), middle, t -> {
            Vec3 at = place(middle, 0, 9, slept[1] < 0 ? 12 : 0);
            player.moveTo(at.x, at.y, at.z);
            player.setHealth(player.getMaxHealth());
            if (t == 40) {
                assertTrue(helper, "awake for them", !lies(dragon));
            }
            if (t < 40) {
                return false;
            }
            if (slept[0] < 0) {
                assertTrue(helper, "⭐ it lies down again inside 90 seconds: "
                        + brain(dragon).getActiveStateNames(), t < 1800);
                if (lies(dragon)) {
                    assertTrue(helper, "after them for a while first, not " + t, t > 290);
                    slept[0] = t;
                }
                return false;
            }
            if (slept[1] < 0) {
                assertTrue(helper, "⭐ asleep, with them over it", lies(dragon));
                slept[1] = t > slept[0] + 100 ? t : -1;
                return false;
            }
            assertTrue(helper, "⭐ down again, they wake it", t < slept[1] + 10 || !lies(dragon));
            return t >= slept[1] + 10;
        });
    }

    /** Whoever woke it gone before it is up, it fights nobody and lies down again. */
    @GameTest(template = "empty", batch = "dreadmaw_gone", timeoutTicks = 800)
    @PrefixGameTestTemplate(false)
    public static void wokenForNobodyItLiesDownAgain(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 12);
        everyTick(helper, dragon, List.of(player), middle, t -> {
            List<String> states = brain(dragon).getActiveStateNames();
            if (t == 40) {
                assertTrue(helper, "waking: " + states, states.contains("Wake"));
                player.setGameMode(GameType.CREATIVE);
            }
            assertTrue(helper, "⭐ it fights nobody: " + states, !states.contains("Fight"));
            assertTrue(helper, "⭐ down again inside 20 seconds: " + states, t < 400 || lies(dragon));
            return t > 40 && lies(dragon);
        });
    }

    static boolean lies(StudioLivingEntity dragon) {
        return AbilitySystems.of(dragon).hasTag(DragonMoves.ASLEEP);
    }

    // ---- its blows

    @GameTest(template = "empty", batch = "dreadmaw_bite", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void theBiteStrikesAheadOfItsJaws(GameTestHelper helper) {
        strikes(helper, DragonMoves.BITE, null, List.of(at(0, 10.5, 1)),
                List.of(at(4, 9, 0), at(-4, 9, 0), at(0, 15, 0), at(0, -10, 0)));
    }

    @GameTest(template = "empty", batch = "dreadmaw_claw", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void aClawRakesFromAheadToItsOtherSide(GameTestHelper helper) {
        strikes(helper, DragonMoves.CLAW_LEFT, null, List.of(at(0, 7, 1), at(5.5, 5, 1)),
                List.of(at(-7, 1, 0), at(0, 13, 0), at(0, -8, 0)));
    }

    @GameTest(template = "empty", batch = "dreadmaw_claws", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void bothClawsStrikeWhoeverStandsBetweenThemTwice(GameTestHelper helper) {
        strikes(helper, DragonMoves.CLAWS_RIGHT, null, List.of(at(0, 7, 2)), List.of(at(0, 13, 0), at(0, -8, 0)));
    }

    @GameTest(template = "empty", batch = "dreadmaw_tail", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void theTailSweepsBehindIt(GameTestHelper helper) {
        strikes(helper, DragonMoves.TAIL_LEFT, EsGameplayTags.STATE_CC_KNOCKED_DOWN,
                List.of(at(0, -11, 1), at(5, -9, 1)),
                List.of(at(0, 9, 0), at(0, -18, 0)));
    }

    @GameTest(template = "empty", batch = "dreadmaw_breath", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void theFireSweepsTheGroundAhead(GameTestHelper helper) {
        strikes(helper, DragonMoves.BREATH_LEFT, null,
                List.of(at(0, 14, -1), at(-9, 12, -1), at(9, 12, -1), at(0, 20, -1)),
                List.of(at(0, 27, 0), at(0, -10, 0), at(14, 0, 0)));
    }

    @GameTest(template = "empty", batch = "dreadmaw_wings", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void theWingsFlingOffWhoeverIsUnderIt(GameTestHelper helper) {
        strikes(helper, DragonMoves.WINGS, EsGameplayTags.STATE_CC_STAGGERED,
                List.of(at(4, 0, 1), at(-4, 1, 1), at(0, -4.5, 1)), List.of(at(0, 11, 0)));
    }

    /** Somebody standing there, and how many blows they take; −1 for one or more. */
    private record Spot(double right, double ahead, int blows) {}

    private static Spot at(double right, double ahead, int blows) {
        return new Spot(right, ahead, blows);
    }

    /** What a blow may leave whoever it strikes in. */
    static final List<GameplayTag> FALLS = List.of(EsGameplayTags.STATE_CC_STAGGERED,
            EsGameplayTags.STATE_CC_KNOCKED_DOWN, EsGameplayTags.STATE_CC_AIRBORNE);

    static boolean isOffItsFeet(Entity body) {
        return FALLS.stream().anyMatch(each -> BodyTags.has(body, each));
    }

    /**
     * The dragon does {@code attack} on its own, with somebody on every spot.
     *
     * @param leaves what it leaves whoever it strikes in, and nobody else; null for nothing
     */
    private static void strikes(GameTestHelper helper, Attack attack, @Nullable GameplayTag leaves, List<Spot> struck,
            List<Spot> spared) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        List<Spot> spots = new ArrayList<>(struck);
        spots.addAll(spared);
        List<Villager> bodies = new ArrayList<>();
        for (Spot spot : spots) {
            Villager body = EntityType.VILLAGER.create(helper.getLevel());
            put(body, middle, spot.right(), spot.ahead());
            body.setNoAi(true);
            body.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            body.setHealth(100);
            helper.getLevel().addFreshEntity(body);
            bodies.add(body);
        }
        float[] last = new float[spots.size()];
        int[] blows = new int[spots.size()];
        List<Set<GameplayTag>> fell = spots.stream().<Set<GameplayTag>>map(spot -> new HashSet<>()).toList();
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        everyTick(helper, dragon, bodies, middle, t -> {
            if (t == 5) {
                brain(dragon).stopLogic("a test has it");
            }
            if (t == 20) {
                for (int i = 0; i < last.length; i++) {
                    last[i] = bodies.get(i).getHealth();
                }
                assertTrue(helper, "⭐ " + attack.name() + " starts",
                        system.tryActivateAbilitiesByTag(GameplayTagContainer.of(attack.ability()), true));
            }
            for (int i = 0; t > 20 && i < last.length; i++) {
                float now = bodies.get(i).getHealth();
                if (now < last[i] - 1e-3f) {
                    blows[i]++;
                }
                last[i] = now;
                for (GameplayTag each : FALLS) {
                    if (BodyTags.has(bodies.get(i), each)) {
                        fell.get(i).add(each);
                    }
                }
            }
            if (t < 40 || system.abilityNamed(attack.id()).isActive()) {
                return false;
            }
            for (int i = 0; i < blows.length; i++) {
                Spot spot = spots.get(i);
                String who = attack.name() + ": " + blows[i] + " blows on who stood " + spot.right() + " right, "
                        + spot.ahead() + " ahead";
                assertTrue(helper, "⭐ " + who + ", not " + spot.blows(),
                        spot.blows() < 0 ? blows[i] > 0 : blows[i] == spot.blows());
                assertEq(helper, "⭐ " + who + ", left in", leaves == null || spot.blows() == 0 ? Set.of() : Set.of(leaves),
                        fell.get(i));
            }
            return true;
        });
    }

    // ---- blows on it

    /**
     * A blow counts by the part it strikes: more on the head, less on the tail. Standing, each part is where it rests,
     * and in a move where the move has it.
     */
    @GameTest(template = "empty", batch = "dreadmaw_parts", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void aBlowCountsByThePartItStrikes(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        Villager striker = striker(helper, middle);
        AbilitySystemComponent system = AbilitySystems.of(dragon);
        Vec3[] head = {null};
        everyTick(helper, dragon, List.of(striker), middle, t -> {
            if (t == 5) {
                standsStill(dragon);
            }
            if (t == 30) {
                assertTrue(helper, "nothing of its plays: " + playing(dragon), playing(dragon).isEmpty());
                head[0] = headOf(dragon);
                Vec3 off = head[0].subtract(middle);
                assertTrue(helper, "its head held out ahead of it: " + off,
                        Math.abs(off.x) < 0.3 && off.y > 2 && off.z < -6);
                assertEq(helper, "⭐ on the head", 13f, struck(striker, dragon, head[0]), 0.01);
                assertEq(helper, "⭐ on the body", 10f, struck(striker, dragon, place(middle, 0, -1.5, 3.2)), 0.01);
                assertEq(helper, "⭐ on the tail", 6.5f, struck(striker, dragon, place(middle, 0, -8.5, 1.4)), 0.01);
                assertEq(helper, "beside it, nothing", 0f, struck(striker, dragon, place(middle, 3.4, 8, 1)), 0.01);
                assertTrue(helper, "a move starts", system.tryActivateAbilitiesByTag(
                        GameplayTagContainer.of(DragonMoves.CLAW_LEFT.ability()), true));
            }
            if (t == 48) {
                Vec3 now = headOf(dragon);
                assertTrue(helper, "the move has taken its head from where it rests: " + now.subtract(middle),
                        now.distanceTo(head[0]) > 1);
                assertEq(helper, "⭐ on the head, where the move has it", 13f, struck(striker, dragon, now), 0.01);
            }
            if (t < 90) {
                return false;
            }
            assertTrue(helper, "it is over: " + playing(dragon), playing(dragon).isEmpty());
            assertEq(helper, "⭐ on the head, back where it rests", 13f, struck(striker, dragon, head[0]), 0.01);
            return true;
        });
    }

    /**
     * Turned after somebody, its neck is on the server as its look poses have it on every client, and its head is struck
     * where it is seen and nowhere else.
     */
    @GameTest(template = "empty", batch = "dreadmaw_neck", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void itsHeadIsStruckWhereItsNeckTurnsIt(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        Villager striker = striker(helper, middle);
        Vec3[] head = {null};
        everyTick(helper, dragon, List.of(striker), middle, t -> {
            if (t == 5) {
                standsStill(dragon);
                ESEntityRuntime.find(dragon, MovementComponent.class)
                        .pushTurnOverride(TurnOverride.of(TurnMode.LOCKED, 0f));
            }
            if (t == 20) {
                head[0] = headOf(dragon);
                looksAt(dragon, striker, 75, 0);
            }
            if (t == 60 || t == 100) {
                boolean right = t == 60;
                looksAs(helper, dragon, right ? "look_right_level" : "look_left_down");
                Vec3 now = headOf(dragon);
                double aside = now.subtract(middle).x;
                assertTrue(helper, "its head is well to that side: " + aside, right ? aside > 1.8 : aside < -1.8);
                assertEq(helper, "⭐ on the head, where it looks from", 13f, struck(striker, dragon, now), 0.01);
                assertEq(helper, "⭐ where it was, nothing", 0f, struck(striker, dragon, head[0]), 0.01);
                looksAt(dragon, striker, right ? -75 : 0, right ? DreadmawLook.DOWN + 10 : 0);
            }
            if (t < 140) {
                return false;
            }
            assertEq(helper, "⭐ looking ahead again, on the head", 13f, struck(striker, dragon, head[0]), 0.01);
            return true;
        });
    }

    /**
     * Has it look at somebody, put so many degrees to its right and down: past what its neck does, it is at its
     * furthest. Somebody and not a point: it holds its head level for a point.
     */
    private static void looksAt(StudioLivingEntity dragon, LivingEntity whom, float right, float down) {
        Vec3 eyes = dragon.getEyePosition().add(Vec3.directionFromRotation(down, dragon.yBodyRot + right).scale(4));
        whom.moveTo(eyes.x, eyes.y - whom.getEyeHeight(), eyes.z, 0f, 0f);
        ESEntityRuntime.find(dragon, AIControllerComponent.class).setFocus(whom, AIControllerComponent.FOCUS_GAMEPLAY);
    }

    /** The neck's bones on the server lie as the look pose {@code name} has them. */
    private static void looksAs(GameTestHelper helper, Entity dragon, String name) {
        Clip pose = GameplayAssets.get(ESAssetKinds.CLIP, AbilitySystems.of(dragon), DragonMoves.BLUEPRINT.replace(
                "dreadmaw.es_abp", "clips/dreadmaw_" + name + ".es_animation"));
        assertTrue(helper, "the look pose " + name, pose != null);
        ESObject root = ESEntityRuntime.instance(dragon, ESMount.BODY).root();
        int turned = 0;
        for (int i = 0; i < pose.trackCount(); i++) {
            Track track = pose.track(i);
            if (track.path() != TrackPath.ROTATION) {
                continue;
            }
            float[] at = new float[4];
            track.sample(0f, 0, at);
            Quaternionf bone = root.findByName(track.jointName()).transform().localRotation();
            double off = 2 * Math.toDegrees(Math.acos(Math.min(1.0, Math.abs(
                    new Quaternionf(at[0], at[1], at[2], at[3]).normalize().dot(bone)))));
            assertTrue(helper, "⭐ " + track.jointName() + " as " + name + " has it, " + off + "° off", off < 0.5);
            turned++;
        }
        assertTrue(helper, "the whole neck: " + turned, turned == 5);
    }

    static Villager striker(GameTestHelper helper, Vec3 middle) {
        Villager striker = EntityType.VILLAGER.create(helper.getLevel());
        put(striker, middle, 0, 20);
        striker.setNoAi(true);
        helper.getLevel().addFreshEntity(striker);
        return striker;
    }

    /** On its feet, and nothing of its own done from here on. */
    static void standsStill(StudioLivingEntity dragon) {
        brain(dragon).stopLogic("a test has it");
        AbilitySystems.of(dragon).cancelAbilitiesWithTags(GameplayTagContainer.of(DragonMoves.RESTS));
    }

    /** The middle of its head's collider. */
    static Vec3 headOf(Entity dragon) {
        Vector3d at = collider(dragon, "Head", "hurt").owner().transform().levelPosition();
        return new Vec3(at.x, at.y, at.z);
    }

    /** Killed, it plays its death, its bar up and empty, and is gone once that is over. */
    @GameTest(template = "empty", batch = "dreadmaw_death", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void itsDeathIsPlayedBeforeItIsGone(GameTestHelper helper) {
        Vec3 middle = floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = dragon(helper, middle);
        ServerPlayer player = player(helper);
        canBeFought(player);
        put(player, middle, 0, 12);
        BossBarComponent bar = ESEntityRuntime.find(dragon, BossBarComponent.class);
        int killed = 40;
        float length = 20f * (DragonMoves.DEATH_SECONDS + DragonMoves.DEATH_LINGERS
                + ESEntityRuntime.find(dragon, BurnsAwayComponent.class).seconds());
        everyTick(helper, dragon, List.of(player), middle, t -> {
            if (t == killed) {
                assertTrue(helper, "awake, its bar up", bar.isVisible());
                dragon.hurt(dragon.damageSources().genericKill(), Float.MAX_VALUE);
            }
            if (t < killed + 2) {
                return false;
            }
            if (dragon.isRemoved()) {
                assertTrue(helper, "⭐ gone " + (t - killed) + " ticks after, once its death was over (" + length + ")",
                        t - killed >= length - 2);
                return true;
            }
            assertTrue(helper, "⭐ it plays its death: " + playing(dragon), playing(dragon).contains("dreadmaw_death"));
            assertTrue(helper, "⭐ its bar up yet", bar.isVisible());
            assertTrue(helper, "⭐ gone soon after", t - killed < length + 45);
            return false;
        });
    }

    // ---- the dragon and its floor

    /** A player who is what their game mode says: the helper's own says creative whatever it is set to. */
    static ServerPlayer player(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "dreadmaw-visitor"), false);
        ServerPlayer player =
                new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        for (ServerPlayer each : level.getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        return player;
    }

    /** Somebody it fights, who can take a good deal of it. */
    static void canBeFought(ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
    }

    static StudioLivingEntity dragon(GameTestHelper helper, Vec3 middle) {
        StudioLivingEntity dragon = StudioEntities.spawnLiving(helper.getLevel(), DragonMoves.DREADMAW, middle,
                new Quaternionf(), StudioEntities.Options.DEFAULT, null);
        assertTrue(helper, "the dragon, its prefab read", dragon != null);
        return dragon;
    }

    static StateTreeComponent brain(Entity dragon) {
        return ESEntityRuntime.find(dragon, StateTreeComponent.class);
    }

    /** The montages on the body, one fading out among them, for a failure to tell. */
    static List<String> playing(Entity dragon) {
        return ESEntityRuntime.find(dragon, AnimationBlueprintComponent.class).montages().instances().stream()
                .map(each -> each.montage().name() + (each.isActive() ? "" : " (fading)")).toList();
    }

    /** The point {@code right} and {@code ahead} of the middle, {@code up} over the floor: the dragon faces north. */
    static Vec3 place(Vec3 middle, double right, double ahead, double up) {
        return middle.add(right, up, -ahead);
    }

    static void put(Entity body, Vec3 middle, double right, double ahead) {
        Vec3 at = place(middle, right, ahead, 0);
        body.moveTo(at.x, at.y, at.z, 0f, 0f);
    }

    /** The collider on the object {@code name} under the object {@code under}. */
    private static ColliderComponent collider(Entity dragon, String under, String name) {
        PrefabInstance body = ESEntityRuntime.instance(dragon, ESMount.BODY);
        ESObject at = body.root().findByName(under).findByName(name);
        return at.getComponent(ColliderComponent.class);
    }

    /** A blow of ten at a point, as a ball the size of a fist; what it cost the dragon. */
    static float struck(LivingEntity from, LivingEntity dragon, Vec3 at) {
        float before = dragon.getHealth();
        dragon.invulnerableTime = 0;
        List<Hit> hits = Attacks.by(from)
                .named("fist")
                .source(new AttackWindow.Source() {
                    @Override
                    public boolean sample(AttackWindow.Sample dest) {
                        dest.x = at.x;
                        dest.y = at.y;
                        dest.z = at.z;
                        dest.rotation.identity();
                        EsShape.sphere(0.1f).scaled(1f, dest.shape);
                        return true;
                    }

                    @Override
                    @Nullable
                    public ColliderComponent collider() {
                        return null;
                    }

                    @Override
                    public String bone() {
                        return "";
                    }
                })
                .overlap();
        // by hand: an attack's own effects are its attacker's ability system's to apply, and a villager has none
        hits.forEach(hit -> EsDamage.applyPoint(hit, 10f, from, null, null));
        float lost = before - dragon.getHealth();
        dragon.setHealth(dragon.getMaxHealth());
        return lost;
    }

    /** The chunks the floor there is now keeps loaded. */
    private static final List<ChunkPos> KEPT = new ArrayList<>();

    /** A wide floor over the test's area, with every chunk of it ticking what stands there; its middle. */
    static Vec3 floor(GameTestHelper helper, BlockState with) {
        CinderfallTypes.register();
        BlockPos middle = helper.absolutePos(new BlockPos(2, UP, 2));
        fill(helper, middle, with);
        int from = -FLOOR - 16;
        for (int x = from; x <= -from; x += 16) {
            for (int z = from; z <= -from; z += 16) {
                ChunkPos at = new ChunkPos(middle.offset(x, 0, z));
                if (helper.getLevel().setChunkForced(at.x, at.z, true)) {
                    KEPT.add(at);
                }
            }
        }
        ExampleTests.loadAround(helper.getLevel(), KEPT);
        return Vec3.atBottomCenterOf(middle.above());
    }

    private static void clear(GameTestHelper helper, Entity dragon, List<? extends Entity> others, Vec3 middle) {
        dragon.discard();
        for (Entity other : others) {
            if (other instanceof ServerPlayer player) {
                helper.getLevel().getServer().getPlayerList().remove(player);
            } else {
                other.discard();
            }
        }
        fill(helper, BlockPos.containing(middle).below(), Blocks.AIR.defaultBlockState());
        KEPT.forEach(at -> helper.getLevel().setChunkForced(at.x, at.z, false));
        KEPT.clear();
    }

    private static void fill(GameTestHelper helper, BlockPos middle, BlockState with) {
        for (BlockPos at : BlockPos.betweenClosed(
                middle.offset(-FLOOR, 0, -FLOOR), middle.offset(FLOOR, 0, FLOOR))) {
            helper.getLevel().setBlock(at, with, 2);
        }
    }

    /**
     * Runs {@code each} once a server tick from the dragon's first, with the ticks since then, until it says it is done;
     * then takes the dragon, the {@code others} and the floor away and passes. A failed assertion takes them away too: a
     * player left behind would wake the dragon of the next test.
     */
    static void everyTick(
            GameTestHelper helper, Entity dragon, List<? extends Entity> others, Vec3 middle, IntPredicate each) {
        int[] first = {-1};
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (done[0] || dragon.tickCount == 0) {
                return;
            }
            if (first[0] < 0) {
                if (!ExampleTests.ticking(helper.getLevel(), KEPT)) {
                    return;
                }
                first[0] = (int) helper.getTick();
            }
            try {
                done[0] = each.test((int) helper.getTick() - first[0]);
                if (done[0]) {
                    clear(helper, dragon, others, middle);
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError e) {
                done[0] = true;
                clear(helper, dragon, others, middle);
                throw e;
            }
        });
    }
}
