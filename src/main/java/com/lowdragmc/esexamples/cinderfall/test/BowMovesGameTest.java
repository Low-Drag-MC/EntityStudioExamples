package com.lowdragmc.esexamples.cinderfall.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;

import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.ability.PredictionKey;
import com.lowdragmc.entitystudio.core.attributes.AttributeSets;
import com.lowdragmc.entitystudio.core.montage.MontageInstance;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystemComponent;
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.TargetDataHandle;
import com.lowdragmc.entitystudio.runtime.ability.TargetingLocation;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.ESMountFlags;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioLivingEntity;
import com.lowdragmc.entitystudio.runtime.input.InputContextComponent;
import com.lowdragmc.entitystudio.runtime.player.PlayerPrefab;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.entitystudio.runtime.script.MontagePlays;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.cinderfall.BowAim;
import com.lowdragmc.esexamples.cinderfall.BowMoves;
import com.lowdragmc.esexamples.cinderfall.BowOrder;
import com.lowdragmc.esexamples.cinderfall.CinderfallItems;
import com.lowdragmc.esexamples.cinderfall.CinderfallTypes;
import com.lowdragmc.esexamples.cinderfall.Fighters;
import com.lowdragmc.esexamples.cinderfall.HeldWeapons;
import com.lowdragmc.esexamples.cinderfall.Stamina;
import com.lowdragmc.esexamples.cinderfall.StarArrowComponent;
import com.lowdragmc.esexamples.cinderfall.StarBowComponent;
import com.lowdragmc.esexamples.cinderfall.StarHuntComponent;
import com.lowdragmc.esexamples.cinderfall.StarRainComponent;
import com.lowdragmc.esexamples.test.ExampleTests;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;

/**
 * The bow's moves on the server ({@link BowMoves}), tick by tick: what an arrow does by how long its string was held,
 * whom it meets and what stops it, the dodge, its untouchable start and what a blow dodged as it lands gives, the hunt
 * and the rain with what they cost; and that each of them leaves nothing behind.
 *
 * <p>As in {@link BladeMovesGameTest}, the moves are played by a body no player steers wearing the built-in player and
 * the bow, its keys pressed as the input tags their actions carry. Such a body has no camera: it shoots where its eyes
 * look. Not covered here: the player's client playing ahead, what an order from it is worth on the server and what is
 * seen, which are {@code es_examples_cinderfall_bow}'s and the multiplayer scenario's.
 */
@GameTestHolder(ESExamples.MOD_ID)
public final class BowMovesGameTest {

    /** Where the wielder stands in the test's area, facing south (+Z). */
    private static final Vec3 STAND = new Vec3(2.5, 2, 1.5);

    private static final float TICK = 0.05f;
    private static final double AHEAD = 9;

    private static final List<String> ALL_MOVES = List.of(
            BowMoves.SHOOT,
            BowMoves.FOCUS,
            BowMoves.DODGE,
            BowMoves.PHASE,
            BowMoves.HUNT,
            BowMoves.RAIN,
            BowMoves.EQUIP,
            BowMoves.HURT);

    private BowMovesGameTest() {}

    // ---- holding it

    /** Held, the bow gives a player its moves, its keys and its light step; put away, it takes all of it back. */
    @GameTest(template = "empty", batch = "xingqi_grants")
    @PrefixGameTestTemplate(false)
    public static void theBowGivesItsMovesAndTakesThemBack(GameTestHelper helper) {
        ServerPlayer player = barePlayer(helper);
        double bare = player.getAttributeValue(Attributes.MOVEMENT_SPEED);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.XINGQI.get()));
        player.doTick();
        settle(player);
        AbilitySystemComponent system = AbilitySystems.of(player);
        PrefabInstance bow = ESEntityRuntime.instance(player, HeldWeapons.MOUNT);
        assertTrue(helper, "the bow worn", bow != null && HeldWeapons.XINGQI.equals(bow.prefabRef()));
        for (String move : ALL_MOVES) {
            assertTrue(helper, "⭐ held: " + move + " given", system.abilityNamed(move) != null);
        }
        assertEq(helper, "⭐ stamina full", Stamina.MAX, stamina(system), 1e-3);
        assertEq(helper, "⭐ a lighter step", bare * BowMoves.SPEED,
                player.getAttributeValue(Attributes.MOVEMENT_SPEED), 1e-4);
        InputContextComponent keys = bow.root().getComponent(InputContextComponent.class);
        assertTrue(helper, "⭐ its keys with it",
                keys != null && keys.contextRef().endsWith("input/xingqi.es_input_context.nbt)"));
        assertTrue(helper, "it knows it is held", system.hasTag(BowMoves.HELD));

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.doTick();
        settle(player);
        assertTrue(helper, "put away", ESEntityRuntime.instance(player, HeldWeapons.MOUNT) == null);
        for (String move : ALL_MOVES) {
            assertTrue(helper, "⭐ put away: " + move + " taken back", system.abilityNamed(move) == null);
        }
        assertEq(helper, "⭐ its own step again", bare, player.getAttributeValue(Attributes.MOVEMENT_SPEED), 1e-4);
        assertTrue(helper, "⭐ not held", !system.hasTag(BowMoves.HELD));
        leave(helper, player);
        helper.succeed();
    }

    /** Taken off with the string drawn, the bow leaves its wielder neither slowed nor shooting. */
    @GameTest(template = "empty", batch = "xingqi_taken_off", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void takenOffDrawnNothingOfItStays(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        float[] bare = {0};
        yard.everyTick(t -> {
            if (t == 0) {
                bare[0] = yard.speed();
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == 22) {
                assertEq(helper, "slowed, drawn in full", bare[0] * BowMoves.DRAWN_SPEED, yard.speed(), 1e-3);
                IESEntity.of(yard.body).removeESMount(HeldWeapons.MOUNT);
            }
            if (t == 24) {
                assertEq(helper, "⭐ its own step again", bare[0] / BowMoves.SPEED, yard.speed(), 1e-3);
                assertTrue(helper, "⭐ no move left", yard.system.abilityNamed(BowMoves.SHOOT) == null);
            }
            if (t < 40) {
                return false;
            }
            assertEq(helper, "⭐ and no arrow gone", List.of(), yard.blowsOn(target));
            return true;
        });
    }

    // ---- the arrow

    /** Pressed and let go, three times: the string's three arrows, each its own take and damage, once each. */
    @GameTest(template = "empty", batch = "xingqi_string", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void threeQuickArrowsAreAString(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        int apart = ticks(BowMoves.CHAIN);
        List<String> takes = new ArrayList<>();
        yard.everyTick(t -> {
            if (t < 4 * apart && t % apart == 0) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < 4 * apart && t % apart == 2) {
                takes.add(yard.playing());
            }
            if (t < 4 * apart + 30) {
                return false;
            }
            assertEq(helper, "⭐ the string, and its first again", List.of(BowMoves.QUICK_MONTAGES[0],
                    BowMoves.QUICK_MONTAGES[1], BowMoves.QUICK_MONTAGES[2], BowMoves.QUICK_MONTAGES[0]), takes);
            assertEq(helper, "⭐ what each did", List.of(2.5f, 2.5f, 3.5f, 2.5f), yard.blowsOn(target));
            yard.atRest("after the string");
            assertEq(helper, "⭐ free of charge", Stamina.MAX, stamina(yard.system), 1e-3);
            return true;
        });
    }

    /** Pressed again right as a drawn arrow leaves: the next is an arrow as well, only not sooner than one may follow. */
    @GameTest(template = "empty", batch = "xingqi_after_drawn", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aPressRightAfterADrawnArrowIsAnArrow(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        int held = 34;
        yard.everyTick(t -> {
            if (t == 0) {
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == held) {
                yard.letGo(BowMoves.SHOOT_INPUT);
            }
            if (t == held + 1) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < held + 40) {
                return false;
            }
            assertEq(helper, "⭐ both", List.of(BowMoves.FULL_DAMAGE, 2.5f), yard.blowsOn(target));
            yard.atRest("after them");
            return true;
        });
    }

    /** Somebody pressed against the wielder is nearer than the arrow's tip, and struck all the same, alone. */
    @GameTest(template = "empty", batch = "xingqi_pressed", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void somebodyPressedAgainstItIsStruck(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig close = yard.pig(0.92);
        Vec3 there = close.position();
        Pig behind = yard.pig(AHEAD);
        yard.everyTick(t -> {
            // they push each other apart
            close.setPos(there);
            if (t == 0) {
                assertEq(helper, "⭐ aimed at", close, BowAim.of(yard.body).target());
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t == 15) {
                assertEq(helper, "⭐ a quick arrow", List.of(2.5f), yard.blowsOn(close));
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == 15 + 34) {
                yard.letGo(BowMoves.SHOOT_INPUT);
            }
            if (t < 15 + 34 + 15) {
                return false;
            }
            assertEq(helper, "⭐ and a full one", List.of(2.5f, BowMoves.FULL_DAMAGE), yard.blowsOn(close));
            assertEq(helper, "⭐ nobody behind them", List.of(), yard.blowsOn(behind));
            return true;
        });
    }

    /**
     * A player gone to another dimension is the same one there, and what they sent out here is over: it neither hurts
     * whom it was meant for nor goes on for ever.
     */
    @GameTest(template = "empty", batch = "xingqi_elsewhere", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void goneToAnotherDimensionNothingOfTheirsGoesOnHere(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD + 8);
        ServerPlayer player = player(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        assertTrue(helper, "there is another one", nether != null);
        yard.others.add(player);
        yard.everyTick(t -> {
            if (t == 0) {
                Vec3 from = player.getEyePosition().add(0, -0.6, 1);
                Vec3 at = target.getBoundingBox().getCenter();
                // slow enough to be under way as they leave
                StarArrowComponent.shoot(player, from, at.subtract(from), 20f, BowMoves.Shot.FULL,
                        BowMoves.blowFor(BowMoves.Shot.FULL, 2f), 0f);
                StarHuntComponent.hunt(player, from, at, target, 0f);
                StarRainComponent.fall(player, target.position());
                // and one after them, by somebody who stays
                StarHuntComponent.hunt(yard.body, yard.body.getEyePosition(), player.position(), player, 0f);
            }
            if (t == 2) {
                assertTrue(helper, "all under way", yard.flying(StarArrowComponent.class) == 1
                        && yard.flying(StarHuntComponent.class) == 2
                        && yard.flying(StarRainComponent.class) == 1);
                Vec3 there = player.position();
                player.changeDimension(new DimensionTransition(nether, there, Vec3.ZERO, 0f, 0f,
                        DimensionTransition.DO_NOTHING));
                assertTrue(helper, "the same player, there", player.level() == nether && !player.isRemoved());
            }
            if (t == 4) {
                assertEq(helper, "⭐ what they sent out is over", List.of(0, 1, 0), List.of(
                        yard.flying(StarArrowComponent.class),
                        yard.flying(StarHuntComponent.class),
                        yard.flying(StarRainComponent.class)));
            }
            if (t < 150) {
                return false;
            }
            assertEq(helper, "⭐ nobody hurt here", List.of(), yard.blowsOn(target));
            assertEq(helper, "⭐ nor there", List.of(), yard.blowsOn(player));
            assertTrue(helper, "⭐ and the hunt after them over", yard.flying(StarHuntComponent.class) == 0);
            return true;
        });
    }

    /**
     * A client that had pressed before it heard of its own perfect dodge draws as ever: the server, which knows of the
     * dodge by then, waits for what the client says it shot.
     */
    @GameTest(template = "empty", batch = "xingqi_unheard", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aDrawBegunBeforeAPerfectDodgeIsHeardOfGoesOn(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        ServerPlayer player = player(helper);
        yard.others.add(player);
        Vec3 off = new Vec3(-4, 0, 0);
        player.setPos(player.position().add(off));
        Pig target = yard.pig(AHEAD);
        target.setPos(target.position().add(off));
        AbilitySystemComponent system = AbilitySystems.of(player);
        StarBowComponent bow = StarBowComponent.of(player);
        int shoot = system.abilityNamed(BowMoves.SHOOT).handle();
        PredictionKey key = new PredictionKey(1_100, 0, false);
        PredictionKey shot = new PredictionKey(1_101, 0, false);
        yard.everyTick(t -> {
            player.doTick();
            if (t == 0) {
                system.handleGameplayEvent(GameplayEventData.of(BowMoves.PERFECT_DODGE, target, player, 1f));
                assertTrue(helper, "the counter open", bow.mayCounter());
                system.serverTryActivateAbility(shoot, true, key, null);
            }
            if (t == 26) {
                assertTrue(helper, "⭐ it is still drawing", system.isAbilityActive(BowMoves.SHOOT)
                        && MontagePlays.blueprintOf(system.owner()).montages().instances().stream()
                                .anyMatch(each -> each.isActive() && BowMoves.DRAW_MONTAGE.equals(each.assetRef())));
                Vec3 at = target.getBoundingBox().getCenter();
                Vec3 tip = player.getEyePosition().add(0, -0.3, 0.9);
                system.serverSetReplicatedTargetData(shoot, key,
                        TargetDataHandle.of(new BowOrder(tip, at, 1.3f, 0, null)), GameplayTag.NONE, shot);
            }
            if (t < 50) {
                return false;
            }
            assertEq(helper, "⭐ what the client says it shot", List.of(BowMoves.FULL_DAMAGE), yard.blowsOn(target));
            assertTrue(helper, "over", !system.isAbilityActive(BowMoves.SHOOT));
            return true;
        });
    }

    /** A second press while the first arrow is being nocked is kept for the next, and is one arrow, not two. */
    @GameTest(template = "empty", batch = "xingqi_buffer", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aPressAheadIsKeptForTheNextArrow(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        yard.everyTick(t -> {
            if (t == 0 || t == 5 || t == 6) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t == ticks(BowMoves.CHAIN) + 2) {
                assertEq(helper, "⭐ the second as soon as it may", BowMoves.QUICK_MONTAGES[1], yard.playing());
            }
            if (t < 50) {
                return false;
            }
            assertEq(helper, "⭐ two arrows of three presses", List.of(2.5f, 2.5f), yard.blowsOn(target));
            yard.atRest("after them");
            return true;
        });
    }

    @GameTest(template = "empty", batch = "xingqi_half", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void letGoOnTheWayItIsAHalfDrawnArrow(GameTestHelper helper) {
        drawn(helper, 12, 4.5f + 3.5f * (0.6f - BowMoves.HALF_AT) / (BowMoves.FULL_AT - BowMoves.HALF_AT),
                BowMoves.HALF_MONTAGE);
    }

    @GameTest(template = "empty", batch = "xingqi_perfect", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void letGoAsItComesToFullItIsAPerfectArrow(GameTestHelper helper) {
        drawn(helper, 20, BowMoves.PERFECT_DAMAGE, BowMoves.FULL_MONTAGE);
    }

    @GameTest(template = "empty", batch = "xingqi_full", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void letGoLaterItIsAFullArrow(GameTestHelper helper) {
        drawn(helper, 30, BowMoves.FULL_DAMAGE, BowMoves.FULL_MONTAGE);
    }

    /** The string held so many ticks and let go: one arrow of {@code damage}; slowed the while, and not after. */
    private static void drawn(GameTestHelper helper, int held, float damage, String release) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        float[] bare = {0};
        yard.everyTick(t -> {
            if (t == 0) {
                bare[0] = yard.speed();
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == held - 1) {
                assertEq(helper, "drawing", BowMoves.DRAW_MONTAGE, yard.playing());
                float share = held * TICK > BowMoves.FULL_AT + TICK ? BowMoves.DRAWN_SPEED : BowMoves.DRAWING_SPEED;
                assertEq(helper, "⭐ slowed by the draw", bare[0] * share, yard.speed(), 1e-3);
                assertEq(helper, "nothing gone yet", List.of(), yard.blowsOn(target));
            }
            if (t == held) {
                yard.letGo(BowMoves.SHOOT_INPUT);
            }
            if (t == held + 2) {
                assertEq(helper, "⭐ let go", release, yard.playing());
                assertEq(helper, "⭐ no longer slowed", bare[0], yard.speed(), 1e-3);
            }
            if (t < held + 40) {
                return false;
            }
            List<Float> blows = yard.blowsOn(target);
            assertTrue(helper, "⭐ one arrow, " + damage + ": " + blows,
                    blows.size() == 1 && Math.abs(blows.getFirst() - damage) < 0.02f);
            yard.atRest("after it");
            assertTrue(helper, "no arrow left in the air", yard.flying(StarArrowComponent.class) == 0);
            return true;
        });
    }

    /** Held in full it costs nothing for a second and a half, and from then on eight a second. */
    @GameTest(template = "empty", batch = "xingqi_strain", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void holdingItDrawnTiresAfterAWhile(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        int tires = ticks(BowMoves.FULL_AT + BowMoves.EASY_HOLD);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == tires - 2) {
                assertEq(helper, "⭐ nothing at first", Stamina.MAX, stamina(yard.system), 1e-3);
            }
            if (t == tires + 20) {
                assertEq(helper, "⭐ then eight a second", Stamina.MAX - BowMoves.HOLD_COST,
                        stamina(yard.system), BowMoves.HOLD_COST * 0.3);
                yard.letGo(BowMoves.SHOOT_INPUT);
            }
            if (t < tires + 60) {
                return false;
            }
            assertEq(helper, "⭐ let go it comes back", Stamina.MAX, stamina(yard.system), 1e-3);
            return true;
        });
    }

    /** A wall takes the arrow; somebody of the wielder's side does not, and whoever is behind them is struck. */
    @GameTest(template = "empty", batch = "xingqi_stopped", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aWallStopsItAndAFriendDoesNot(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        Pig friend = yard.pig(AHEAD / 2);
        yard.besideBody(friend);
        yard.wall(6, Blocks.STONE);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t == 15) {
                assertEq(helper, "⭐ the wall took it", List.of(), yard.blowsOn(target));
                yard.wall(6, Blocks.AIR);
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < 35) {
                return false;
            }
            assertEq(helper, "⭐ past the friend", List.of(2.5f), yard.blowsOn(target));
            assertEq(helper, "⭐ who was not hurt", List.of(), yard.blowsOn(friend));
            return true;
        });
    }

    /** What a client says of its arrow is believed as far as it can be true, and whom it hunts as far as it may. */
    @GameTest(template = "empty", batch = "xingqi_believed", timeoutTicks = 100)
    @PrefixGameTestTemplate(false)
    public static void whatAClientSaysIsBelievedAsFarAsItCanBeTrue(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        Pig friend = yard.pig(4);
        yard.besideBody(friend);
        yard.everyTick(t -> {
            Vec3 eyes = yard.body.getEyePosition();
            Vec3 near = eyes.add(0.2, 0.1, 1.2);
            assertEq(helper, "⭐ in the hand: as said", 0,
                    BowMoves.believed(yard.body, near).distanceTo(near), 1e-6);
            Vec3 far = BowMoves.believed(yard.body, eyes.add(0, 0, 40));
            assertTrue(helper, "⭐ far off: no further than an arm and a step: " + far.distanceTo(eyes),
                    far.distanceTo(eyes) < 4);
            Vec3 at = target.getBoundingBox().getCenter();
            assertTrue(helper, "⭐ may hunt somebody ahead", BowAim.mayHunt(yard.body, target, at));
            assertTrue(helper, "⭐ not a friend", !BowAim.mayHunt(yard.body, friend, at));
            assertTrue(helper, "⭐ not itself", !BowAim.mayHunt(yard.body, yard.body, at));
            Vec3 there = target.position();
            target.setPos(there.add(0, 0, 200));
            assertTrue(helper, "⭐ not somebody far away", !BowAim.mayHunt(yard.body, target, at));
            target.setPos(there.add(0, 0, -2 * AHEAD));
            assertTrue(helper, "⭐ nor behind its back", !BowAim.mayHunt(yard.body, target, at));
            target.setPos(there);
            yard.wall(3, Blocks.STONE);
            assertTrue(helper, "⭐ nor behind a wall", !BowAim.mayHunt(yard.body, target, at));
            Vec3 through = BowMoves.believed(yard.body, eyes.add(0, 0, 3));
            assertTrue(helper, "⭐ not from the other side of a wall: " + through.subtract(eyes),
                    through.z - eyes.z < 2.5);
            yard.wall(3, Blocks.AIR);
            return true;
        });
    }

    // ---- the dodge

    /** With no key held it goes back, four blocks, facing as it did; it costs stamina, and a drawn string stays drawn. */
    @GameTest(template = "empty", batch = "xingqi_dodge", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theDodgeGoesBackAndKeepsTheStringDrawn(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        Vec3 start = yard.body.position();
        yard.everyTick(t -> {
            if (t == 0) {
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == 22) {
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 23) {
                assertEq(helper, "⭐ paid for", Stamina.MAX - Stamina.BOW_DODGE_COST, stamina(yard.system), 1e-3);
                assertTrue(helper, "⭐ on its way", yard.system.hasTag(BowMoves.DODGING));
            }
            if (t == 32) {
                Vec3 off = yard.body.position().subtract(start);
                assertTrue(helper, "⭐ straight back, four blocks: " + off,
                        Math.abs(off.x) < 0.1 && off.z < -3.3 && off.z > -4.7);
                assertEq(helper, "⭐ facing as it did", 0f, yard.body.getYRot(), 0.5);
                assertTrue(helper, "⭐ over", !yard.system.hasTag(BowMoves.DODGING)
                        && !yard.system.hasTag(EsGameplayTags.STATE_INVULNERABLE));
                assertTrue(helper, "⭐ still drawn", yard.plays(BowMoves.DRAW_MONTAGE));
                yard.letGo(BowMoves.SHOOT_INPUT);
            }
            if (t < 60) {
                return false;
            }
            assertEq(helper, "⭐ a full arrow", List.of(BowMoves.FULL_DAMAGE), yard.blowsOn(target));
            yard.atRest("after them");
            return true;
        });
    }

    /** A body no player steers dodges the way its mind has it go. */
    @GameTest(template = "empty", batch = "xingqi_dodge_way", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theDodgeGoesTheWayABodyIsSteered(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Vec3 start = yard.body.position();
        yard.everyTick(t -> {
            if (t == 0) {
                // to its left: east, facing south
                yard.body.xxa = 1f;
                yard.tap(BowMoves.DODGE_INPUT);
                yard.body.xxa = 0f;
            }
            if (t < 12) {
                return false;
            }
            Vec3 off = yard.body.position().subtract(start);
            assertTrue(helper, "⭐ four blocks to the left: " + off,
                    off.x > 3.3 && off.x < 4.7 && Math.abs(off.z) < 0.1);
            return true;
        });
    }

    /** Dodges follow each other as soon as they may, until there is too little stamina for one. */
    @GameTest(template = "empty", batch = "xingqi_dodges", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void dodgesFollowUntilTheStaminaIsGone(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Vec3 start = yard.body.position();
        int apart = ticks(BowMoves.DODGE_CHAIN);
        int[] begun = {0};
        boolean[] was = {false};
        yard.everyTick(t -> {
            boolean now = yard.system.hasTag(BowMoves.DODGING);
            begun[0] += now && !was[0] ? 1 : 0;
            was[0] = now;
            // back to where there is floor
            if (t % (apart + 1) == 0) {
                yard.body.moveTo(start.x, start.y, start.z, 0f, 0f);
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t < 7 * (apart + 1)) {
                return false;
            }
            assertEq(helper, "⭐ as many as there is stamina for", (int) (Stamina.MAX / Stamina.BOW_DODGE_COST), begun[0]);
            assertTrue(helper, "⭐ none left for another: " + stamina(yard.system),
                    stamina(yard.system) < Stamina.BOW_DODGE_COST);
            return true;
        });
    }

    /** As it starts a blow is dodged; late in it, it lands. */
    @GameTest(template = "empty", batch = "xingqi_late", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void lateInTheDodgeABlowLands(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig striker = yard.pig(3);
        yard.everyTick(t -> {
            if (t == 0) {
                assertEq(helper, "a blow lands", 10f, yard.struckBy(striker), 1e-3);
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 7) {
                assertEq(helper, "⭐ its end is open", 10f, yard.struckBy(striker), 1e-3);
                assertTrue(helper, "⭐ and no perfect dodge", !yard.bow().mayCounter());
                return true;
            }
            return false;
        });
    }

    /**
     * A blow dodged as it would have landed hurts nobody and has the next arrow a counter, the echo's with it; the one
     * after is an arrow like any other, and a blow lands again.
     */
    @GameTest(template = "empty", batch = "xingqi_phase", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aBlowDodgedAsItLandsOpensTheCounter(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        // the counter staggers whom it hits, who strikes nobody then
        Pig another = yard.pig(AHEAD);
        another.setPos(another.position().add(4, 0, 0));
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 3) {
                assertEq(helper, "⭐ dodged: none of it", 0f, yard.struckBy(target), 1e-4);
                assertTrue(helper, "⭐ the counter open", yard.bow().mayCounter());
                assertEq(helper, "nor a second one", 0f, yard.struckBy(target), 1e-4);
            }
            if (t == 4) {
                assertTrue(helper, "⭐ carried on past it, the string drawn already",
                        yard.plays(BowMoves.PHASE_MONTAGE) && yard.plays(BowMoves.DRAW_MONTAGE));
            }
            if (t == 14) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t == 15) {
                assertEq(helper, "⭐ let go at once", BowMoves.COUNTER_MONTAGE, yard.playing());
                assertTrue(helper, "⭐ one counter only", !yard.bow().mayCounter());
            }
            if (t == 40) {
                assertEq(helper, "⭐ its arrow and the echo's",
                        List.of(BowMoves.COUNTER_DAMAGE, rounded(BowMoves.COUNTER_DAMAGE * BowMoves.ECHO_SHARE)),
                        yard.blowsOn(target));
                assertEq(helper, "⭐ a blow lands again", 10f, yard.struckBy(another), 1e-3);
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < 70) {
                return false;
            }
            assertEq(helper, "⭐ the next is one of the string", 2.5f, yard.blowsOn(target).getLast());
            assertEq(helper, "and only one", 3, yard.blowsOn(target).size());
            yard.atRest("after it");
            return true;
        });
    }

    /**
     * The string a perfect dodge has drawn is let down when its time is over, though another dodge and a flinch have
     * been played since.
     */
    @GameTest(template = "empty", batch = "xingqi_phase_over", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void theStringAPerfectDodgeDrewIsLetDownAgain(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig striker = yard.pig(AHEAD);
        int over = ticks(BowMoves.COUNTER_WINDOW) + 3;
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 3) {
                assertEq(helper, "dodged", 0f, yard.struckBy(striker), 1e-4);
            }
            if (t == 12) {
                assertTrue(helper, "drawn", yard.plays(BowMoves.DRAW_MONTAGE));
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 13) {
                assertTrue(helper, "dodging again, still drawn",
                        yard.plays(BowMoves.DODGE_MONTAGE) && yard.plays(BowMoves.DRAW_MONTAGE));
            }
            if (t == 22) {
                assertEq(helper, "struck", 10f, yard.struckBy(striker), 1e-3);
            }
            if (t == 23) {
                assertTrue(helper, "flinching, still drawn",
                        yard.plays(BowMoves.HURT_MONTAGE) && yard.plays(BowMoves.DRAW_MONTAGE));
            }
            if (t < over + 6) {
                return false;
            }
            yard.atRest("no arrow shot in time");
            return true;
        });
    }

    /** A counter follows a quick arrow at once: a dodge lay between, and its press may have been kept for it. */
    @GameTest(template = "empty", batch = "xingqi_phase_quick", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aCounterRightAfterAQuickArrowFlies(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        Pig striker = yard.pig(AHEAD);
        striker.setPos(striker.position().add(4, 0, 0));
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t == 1) {
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 4) {
                assertEq(helper, "dodged", 0f, yard.struckBy(striker), 1e-4);
            }
            if (t == 6) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < 50) {
                return false;
            }
            assertEq(helper, "⭐ all three", List.of(2.5f, BowMoves.COUNTER_DAMAGE,
                    rounded(BowMoves.COUNTER_DAMAGE * BowMoves.ECHO_SHARE)), yard.blowsOn(target));
            yard.atRest("after them");
            return true;
        });
    }

    /** What a perfect dodge gives is only for one: a client cannot ask for it, nor does it start of itself. */
    @GameTest(template = "empty", batch = "xingqi_phase_asked", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void nobodyAsksForAPerfectDodge(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        ServerPlayer player = player(helper);
        yard.others.add(player);
        AbilitySystemComponent system = AbilitySystems.of(player);
        int phase = system.abilityNamed(BowMoves.PHASE).handle();
        yard.everyTick(t -> {
            player.doTick();
            system.serverTryActivateAbility(phase, true, new PredictionKey(1_200 + t, 0, false),
                    GameplayEventData.of(BowMoves.PERFECT_DODGE, yard.body, player, 1f));
            assertTrue(helper, "⭐ not for a client", !StarBowComponent.of(player).mayCounter()
                    && !system.isAbilityActive(BowMoves.PHASE));
            yard.system.tryActivateAbility(yard.system.abilityNamed(BowMoves.PHASE).handle());
            assertTrue(helper, "⭐ nor with nothing dodged", !yard.bow().mayCounter()
                    && !yard.system.isAbilityActive(BowMoves.PHASE));
            return t >= 5;
        });
    }

    // ---- the hunt

    /** A wall raised as the arrows part stops them: there is no straight way to the hunted any more. */
    @GameTest(template = "empty", batch = "xingqi_hunt_wall", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theHuntsArrowsDoNotGoThroughAWall(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD + 3);
        int wall = 5;
        yard.everyTick(t -> {
            if (t == 0) {
                StarHuntComponent.hunt(yard.body, yard.body.getEyePosition(),
                        target.getBoundingBox().getCenter(), target, 0f);
            }
            if (t == 1) {
                yard.across(wall, Blocks.STONE);
            }
            if (t < 80) {
                return false;
            }
            yard.across(wall, Blocks.AIR);
            assertEq(helper, "⭐ none came through", List.of(), yard.blowsOn(target));
            assertTrue(helper, "⭐ and they are gone", yard.flying(StarHuntComponent.class) == 0);
            return true;
        });
    }

    /** Twelve arrows and the great one, all on whoever is ahead; paid for, and not again for nine seconds. */
    @GameTest(template = "empty", batch = "xingqi_hunt", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theHuntsArrowsAllComeDownOnTheHunted(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD + 3);
        Pig aside = yard.pig(AHEAD);
        aside.setPos(aside.position().add(5, 0, 0));
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.HUNT_INPUT);
            }
            if (t == 1) {
                assertEq(helper, "⭐ paid for", Stamina.MAX - BowMoves.HUNT_COST, stamina(yard.system), 1e-3);
                assertTrue(helper, "⭐ no arrow meanwhile", !yard.system.tryActivateAbility(
                        yard.system.abilityNamed(BowMoves.SHOOT).handle()));
            }
            if (t < 90) {
                return false;
            }
            List<Float> blows = yard.blowsOn(target);
            assertEq(helper, "⭐ thirteen: " + blows, StarHuntComponent.RAYS, blows.size());
            assertEq(helper, "⭐ what they did together", 12 * BowMoves.STAR_DAMAGE + BowMoves.CROWN_DAMAGE,
                    blows.stream().mapToDouble(each -> each).sum(), 0.05);
            assertEq(helper, "⭐ nobody else", List.of(), yard.blowsOn(aside));
            int handle = yard.system.abilityNamed(BowMoves.HUNT).handle();
            assertTrue(helper, "⭐ not again yet", !yard.system.tryActivateAbility(handle));
            assertTrue(helper, "nine seconds: " + yard.system.cooldownTimeRemaining(handle),
                    yard.system.cooldownTimeRemaining(handle).duration() == BowMoves.HUNT_COOLDOWN);
            yard.atRest("after it");
            assertTrue(helper, "⭐ nothing of it left", yard.flying(StarHuntComponent.class) == 0);
            return true;
        });
    }

    // ---- the rain

    /**
     * Whoever stands in the circle is hurt by each of its waves and by its end, once each; nobody outside, nor its
     * wielder's side in it. The wielder stands still while it is sent up, and no longer.
     */
    @GameTest(template = "empty", batch = "xingqi_rain", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void theRainHurtsWhoeverStandsInTheCircle(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig inside = yard.pig(AHEAD + 2);
        Pig friend = yard.pig(AHEAD + 4);
        yard.besideBody(friend);
        Pig outside = yard.pig(AHEAD + 1);
        outside.setPos(outside.position().add(-7.6, 0, 0));
        // at the ground nine blocks ahead, over the head of nobody
        yard.body.setXRot((float) Math.toDegrees(Math.atan2(yard.body.getEyeHeight(), AHEAD)));
        int cast = 4;
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.RAIN_INPUT);
            }
            if (t == cast) {
                assertTrue(helper, "⭐ choosing costs nothing and holds nobody",
                        yard.system.isAbilityActive(BowMoves.RAIN)
                                && !yard.system.hasTag(EsGameplayTags.STATE_MOVEMENT_STOPPED));
                yard.system.targetConfirm();
            }
            if (t == cast + 5) {
                assertTrue(helper, "⭐ still while it is sent up",
                        yard.system.hasTag(EsGameplayTags.STATE_MOVEMENT_STOPPED));
            }
            if (t == cast + ticks(BowMoves.RAIN_LOOSES) + 6) {
                assertTrue(helper, "⭐ free as it is gone", !yard.system.hasTag(EsGameplayTags.STATE_MOVEMENT_STOPPED));
            }
            if (t < 170) {
                return false;
            }
            List<Float> blows = yard.blowsOn(inside);
            assertEq(helper, "⭐ each wave and the end, once: " + blows, StarRainComponent.WAVES + 1, blows.size());
            assertEq(helper, "⭐ the end last", BowMoves.VERDICT_DAMAGE, blows.getLast(), 0.01);
            assertEq(helper, "⭐ together", StarRainComponent.WAVES * BowMoves.RAIN_DAMAGE + BowMoves.VERDICT_DAMAGE,
                    blows.stream().mapToDouble(each -> each).sum(), 0.05);
            assertEq(helper, "⭐ nobody outside", List.of(), yard.blowsOn(outside));
            assertEq(helper, "⭐ nor a friend", List.of(), yard.blowsOn(friend));
            int handle = yard.system.abilityNamed(BowMoves.RAIN).handle();
            assertTrue(helper, "⭐ not again yet", !yard.system.tryActivateAbility(handle));
            yard.atRest("after it");
            assertTrue(helper, "⭐ nothing of it left", yard.flying(StarRainComponent.class) == 0);
            return true;
        });
    }

    /**
     * A place is chosen until it is taken or let be: let be, or dodged away from, nothing is spent, and the two buttons
     * are the bow's again.
     */
    @GameTest(template = "empty", batch = "xingqi_rain_let_be", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aPlaceNotTakenCostsNothing(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig target = yard.pig(AHEAD);
        yard.everyTick(t -> {
            if (t == 0 || t == 20) {
                yard.tap(BowMoves.RAIN_INPUT);
            }
            if (t == 10 || t == 30) {
                assertTrue(helper, "⭐ still choosing", yard.system.isAbilityActive(BowMoves.RAIN)
                        && !yard.plays(BowMoves.RAIN_MONTAGE));
                assertEq(helper, "⭐ by the bow's own buttons", List.of(BowMoves.SHOOT_INPUT, BowMoves.FOCUS_INPUT),
                        List.of(yard.system.genericConfirmInputTag(), yard.system.genericCancelInputTag()));
                if (t == 10) {
                    yard.tap(BowMoves.FOCUS_INPUT);
                } else {
                    yard.tap(BowMoves.DODGE_INPUT);
                }
                assertTrue(helper, "⭐ over", !yard.system.isAbilityActive(BowMoves.RAIN));
                assertEq(helper, "⭐ which are its own again",
                        List.of(EsGameplayTags.INPUT_CONFIRM, EsGameplayTags.INPUT_CANCEL),
                        List.of(yard.system.genericConfirmInputTag(), yard.system.genericCancelInputTag()));
            }
            if (t == 50) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < 90) {
                return false;
            }
            assertEq(helper, "⭐ an arrow as ever", List.of(2.5f), yard.blowsOn(target));
            assertTrue(helper, "⭐ nothing spent", yard.system
                    .cooldownTimeRemaining(yard.system.abilityNamed(BowMoves.RAIN).handle()).remaining() <= 0f);
            yard.atRest("after it");
            return true;
        });
    }

    /** What a client says of where it is to rain: too far off is brought back into reach, and what is no place is none. */
    @GameTest(template = "empty", batch = "xingqi_rain_told", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aPlaceOutOfReachIsBroughtBack(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        ServerPlayer player = player(helper);
        yard.others.add(player);
        AbilitySystemComponent system = AbilitySystems.of(player);
        int rain = system.abilityNamed(BowMoves.RAIN).handle();
        Vec3 stood = player.position();
        yard.everyTick(t -> {
            player.doTick();
            if (t == 0 || t == 10) {
                PredictionKey key = new PredictionKey(1_200 + t, 0, false);
                system.serverTryActivateAbility(rain, true, key, null);
                Vec3 said = t == 0 ? new Vec3(Double.NaN, stood.y, stood.z) : stood.add(500, 0, 0);
                system.serverSetReplicatedTargetData(rain, key,
                        TargetDataHandle.fromLocations(TargetingLocation.of(player), TargetingLocation.literal(said)),
                        GameplayTag.NONE, new PredictionKey(1_201 + t, 0, false));
                assertEq(helper, "⭐ " + said + " is a place", t == 10, system.isAbilityActive(BowMoves.RAIN));
            }
            if (t < 12 + ticks(BowMoves.RAIN_LOOSES) + 6) {
                return false;
            }
            Vec3 falls = yard.where(StarRainComponent.class);
            assertTrue(helper, "it falls", falls != null);
            double off = falls.subtract(stood).horizontalDistance();
            assertTrue(helper, "⭐ in reach, " + off, off > BowMoves.RAIN_REACH && off < BowMoves.RAIN_REACH + 4);
            return true;
        });
    }

    /** A dodge while the rain's arrow is drawn breaks it off: nothing falls, nothing is spent, and it moves again. */
    @GameTest(template = "empty", batch = "xingqi_rain_off", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void aDodgeBreaksTheRainOff(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig inside = yard.pig(AHEAD);
        yard.everyTick(t -> {
            if (t == 0) {
                yard.tap(BowMoves.RAIN_INPUT);
                yard.system.targetConfirm();
            }
            if (t == 8) {
                assertTrue(helper, "being drawn", yard.plays(BowMoves.RAIN_MONTAGE));
                yard.tap(BowMoves.DODGE_INPUT);
            }
            if (t == 9) {
                assertTrue(helper, "⭐ broken off", !yard.system.isAbilityActive(BowMoves.RAIN)
                        && !yard.plays(BowMoves.RAIN_MONTAGE)
                        && !yard.system.hasTag(EsGameplayTags.STATE_MOVEMENT_STOPPED));
            }
            if (t == 20) {
                yard.tap(BowMoves.SHOOT_INPUT);
            }
            if (t < 80) {
                return false;
            }
            assertEq(helper, "⭐ one arrow, let go right after", List.of(2.5f), yard.blowsOn(inside));
            int handle = yard.system.abilityNamed(BowMoves.RAIN).handle();
            assertTrue(helper, "⭐ ready to be called again",
                    yard.system.cooldownTimeRemaining(handle).remaining() <= 0f);
            yard.atRest("after it");
            return true;
        });
    }

    // ---- hurt

    /** Hurt, it flinches, away from the side the blow came from, without letting the string down; not at a scratch. */
    @GameTest(template = "empty", batch = "xingqi_hurt", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void hurtItFlinchesAndGoesOnDrawing(GameTestHelper helper) {
        Yard yard = new Yard(helper);
        Pig right = yard.pig(0);
        // facing south, west is on its right
        right.setPos(yard.body.position().add(-2, 0, 0));
        yard.everyTick(t -> {
            if (t == 0) {
                yard.hold(BowMoves.SHOOT_INPUT);
            }
            if (t == 20) {
                yard.body.invulnerableTime = 0;
                yard.body.hurt(yard.body.damageSources().mobAttack(right), 0.5f);
            }
            if (t == 22) {
                assertTrue(helper, "⭐ a scratch: nothing", !yard.plays(BowMoves.HURT_MONTAGE));
                yard.struckBy(right);
            }
            if (t == 24) {
                MontageInstance flinch = yard.montage(BowMoves.HURT_MONTAGE);
                assertTrue(helper, "⭐ it flinches", flinch != null);
                assertEq(helper, "⭐ from the right", BowMoves.HURT_SIDES[1], flinch.currentSection());
                assertTrue(helper, "⭐ still drawing", yard.plays(BowMoves.DRAW_MONTAGE)
                        && yard.system.isAbilityActive(BowMoves.SHOOT));
            }
            if (t < 60) {
                return false;
            }
            assertTrue(helper, "⭐ over it", !yard.plays(BowMoves.HURT_MONTAGE));
            return true;
        });
    }

    // ---- the dragon

    /** An arrow counts by the part of the dragon it strikes; the hunt's all find it, and the rain hurts it once a wave. */
    @GameTest(template = "empty", batch = "xingqi_dragon", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theDragonIsStruckByItsParts(GameTestHelper helper) {
        Vec3 middle = DreadmawGameTest.floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = DreadmawGameTest.dragon(helper, middle);
        Pig body = wear(helper, helper.absolutePos(BlockPos.ZERO).getCenter());
        body.setPos(DreadmawGameTest.place(middle, 0, 20, 0));
        Ear ear = new Ear();
        int hunted = 70;
        int rained = 200;
        DreadmawGameTest.everyTick(helper, dragon, List.of(body), middle, t -> {
            try {
                if (t == 5) {
                    DreadmawGameTest.standsStill(dragon);
                }
                if (t == 30) {
                    shoot(body, DreadmawGameTest.headOf(dragon), new Vec3(0, 0, -8));
                }
                if (t == 40) {
                    assertEq(helper, "⭐ on the head", List.of(10.4f), ear.blowsOn(dragon));
                    shoot(body, DreadmawGameTest.place(middle, 0, -8.5, 1.4), new Vec3(8, 0, 0));
                }
                if (t == 50) {
                    assertEq(helper, "⭐ on the tail", List.of(10.4f, 5.2f), ear.blowsOn(dragon));
                }
                if (t == hunted) {
                    ear.forget();
                    StarHuntComponent.hunt(body, body.getEyePosition(), DreadmawGameTest.headOf(dragon), dragon, 0f);
                }
                if (t == hunted + 90) {
                    assertEq(helper, "⭐ the hunt: " + ear.blowsOn(dragon), StarHuntComponent.RAYS,
                            ear.blowsOn(dragon).size());
                }
                if (t == rained) {
                    ear.forget();
                    StarRainComponent.fall(body, middle);
                }
                if (t < rained + 130) {
                    return false;
                }
                assertEq(helper, "⭐ the rain, once a wave: " + ear.blowsOn(dragon), StarRainComponent.WAVES + 1,
                        ear.blowsOn(dragon).size());
                ear.close();
                return true;
            } catch (RuntimeException | AssertionError e) {
                ear.close();
                throw e;
            }
        });
    }

    private static void shoot(Entity from, Vec3 at, Vec3 offset) {
        Vec3 start = at.add(offset);
        StarArrowComponent.shoot(from, start, at.subtract(start), BowMoves.FULL_FLIGHT, BowMoves.Shot.FULL,
                BowMoves.blowFor(BowMoves.Shot.FULL, 2f), 0f);
    }

    /** The bow kills the dragon: it plays its own death, no finish by the blade. */
    @GameTest(template = "empty", batch = "xingqi_kills", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void killedByAnArrowTheDragonDiesItsOwnDeath(GameTestHelper helper) {
        Vec3 middle = DreadmawGameTest.floor(helper, Blocks.STONE.defaultBlockState());
        StudioLivingEntity dragon = DreadmawGameTest.dragon(helper, middle);
        Pig body = wear(helper, helper.absolutePos(BlockPos.ZERO).getCenter());
        body.setPos(DreadmawGameTest.place(middle, 0, 20, 0));
        DreadmawGameTest.everyTick(helper, dragon, List.of(body), middle, t -> {
            if (t == 5) {
                DreadmawGameTest.standsStill(dragon);
            }
            if (t == 30) {
                dragon.setHealth(1f);
                shoot(body, DreadmawGameTest.headOf(dragon), new Vec3(0, 0, -8));
            }
            if (t < 45) {
                return false;
            }
            assertTrue(helper, "dead", dragon.isDeadOrDying());
            assertTrue(helper, "⭐ its death played: " + DreadmawGameTest.playing(dragon),
                    DreadmawGameTest.playing(dragon).contains("dreadmaw_death"));
            return true;
        });
    }

    // ---- the fixtures

    private static float stamina(AbilitySystemComponent system) {
        return system.attributes().current(AttributeSets.STAMINA);
    }

    private static float rounded(float damage) {
        return Math.round(damage * 100f) / 100f;
    }

    private static int ticks(float seconds) {
        return (int) Math.ceil(seconds / TICK - 1e-3);
    }

    private static final List<ChunkPos> KEPT = new ArrayList<>();

    /** How far behind the test's corner the floor goes: past where two dodges back end. */
    private static final int BEHIND = -20;

    /** A long floor ahead of the test's area with nothing over it, its chunks ticking what stands there. */
    private static void ground(GameTestHelper helper) {
        for (int x = -10; x <= 12; x++) {
            for (int z = BEHIND; z <= 24; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                for (int y = 2; y <= 9; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                }
            }
        }
        BlockPos a = helper.absolutePos(new BlockPos(-10, 0, BEHIND));
        BlockPos b = helper.absolutePos(new BlockPos(12, 0, 24));
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++) {
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++) {
                if (helper.getLevel().setChunkForced(cx, cz, true)) {
                    KEPT.add(new ChunkPos(cx, cz));
                }
            }
        }
        ExampleTests.loadAround(helper.getLevel(), KEPT);
    }

    /** A player wearing the built-in player, with nothing in hand; to be ticked by the test, and left at its end. */
    private static ServerPlayer barePlayer(GameTestHelper helper) {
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
        player.doTick();
        settle(player);
        return player;
    }

    /** One with the bow in hand. */
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = barePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CinderfallItems.XINGQI.get()));
        player.doTick();
        settle(player);
        return player;
    }

    private static void settle(Entity body) {
        ESLevelRuntime.tick(body);
        ESLevelRuntime.tick(body);
    }

    private static Pig steady(Pig pig) {
        pig.goalSelector.removeAllGoals(goal -> true);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pig.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        pig.setHealth(100);
        return pig;
    }

    /** A body no player steers with the built-in player and the bow, facing south. */
    private static Pig wear(GameTestHelper helper, Vec3 at) {
        Pig body = EntityType.PIG.create(helper.getLevel());
        steady(body).moveTo(at.x, at.y, at.z, 0f, 0f);
        body.setYHeadRot(0f);
        body.yBodyRot = 0f;
        helper.getLevel().addFreshEntity(body);
        IESEntity es = IESEntity.of(body);
        es.addESMount(new ESMount(ESMount.BODY, PlayerPrefab.ID, ESMountFlags.SKIN));
        es.addESMount(new ESMount(Fighters.MOUNT, Fighters.FIGHTER, ESMountFlags.ADDITIVE));
        es.addESMount(new ESMount(HeldWeapons.MOUNT, HeldWeapons.XINGQI, ESMountFlags.ADDITIVE));
        settle(body);
        AbilitySystemComponent system = AbilitySystems.of(body);
        assertTrue(helper, "its moves given", system != null && system.abilityNamed(BowMoves.SHOOT) != null);
        return body;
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
        KEPT.forEach(at -> helper.getLevel().setChunkForced(at.x, at.z, false));
        KEPT.clear();
    }

    /** Every blow that lands, whom on and how much of them it took: whole again after each. */
    private static final class Ear implements Consumer<LivingDamageEvent.Post>, AutoCloseable {
        private record Blow(LivingEntity struck, float damage) {}

        private final List<Blow> blows = new ArrayList<>();

        Ear() {
            NeoForge.EVENT_BUS.addListener(LivingDamageEvent.Post.class, this);
        }

        @Override
        public void accept(LivingDamageEvent.Post event) {
            blows.add(new Blow(event.getEntity(), rounded(event.getNewDamage())));
        }

        List<Float> blowsOn(LivingEntity body) {
            return blows.stream().filter(each -> each.struck() == body).map(Blow::damage).toList();
        }

        void forget() {
            blows.clear();
        }

        @Override
        public void close() {
            NeoForge.EVENT_BUS.unregister(this);
        }
    }

    /** One test's ground, its wielder and those it shoots at. */
    private static final class Yard {
        final GameTestHelper helper;
        final Pig body;
        final AbilitySystemComponent system;
        final Ear ear = new Ear();
        final List<Entity> others = new ArrayList<>();

        @Nullable
        private PlayerTeam side;

        Yard(GameTestHelper helper) {
            this.helper = helper;
            CinderfallTypes.register();
            ground(helper);
            body = wear(helper, helper.absoluteVec(STAND));
            system = AbilitySystems.of(body);
        }

        /** A body so far ahead of the wielder, which does nothing. */
        Pig pig(double ahead) {
            Vec3 at = helper.absoluteVec(STAND.add(0, 0, ahead));
            Pig pig = EntityType.PIG.create(helper.getLevel());
            steady(pig).moveTo(at.x, at.y, at.z, 180f, 0f);
            helper.getLevel().addFreshEntity(pig);
            others.add(pig);
            return pig;
        }

        /** {@code friend} on the wielder's side. */
        void besideBody(Entity friend) {
            Scoreboard board = helper.getLevel().getScoreboard();
            side = board.addPlayerTeam("xingqi_" + body.getId());
            side.setAllowFriendlyFire(false);
            board.addPlayerToTeam(body.getScoreboardName(), side);
            board.addPlayerToTeam(friend.getScoreboardName(), side);
        }

        /** Across the way, so far ahead. */
        void wall(int ahead, Block of) {
            for (int x = -2; x <= 6; x++) {
                for (int y = 2; y <= 6; y++) {
                    helper.setBlock(BlockPos.containing(STAND.x + x - 2, y, STAND.z + ahead), of);
                }
            }
        }

        /** Across the whole floor and up over it, so far ahead. */
        void across(int ahead, Block of) {
            for (int x = -10; x <= 12; x++) {
                for (int y = 2; y <= 9; y++) {
                    helper.setBlock(BlockPos.containing(x, y, STAND.z + ahead), of);
                }
            }
        }

        void hold(GameplayTag input) {
            system.abilityInputTagPressed(input);
        }

        void letGo(GameplayTag input) {
            system.abilityInputTagReleased(input);
        }

        void tap(GameplayTag input) {
            hold(input);
            letGo(input);
        }

        /** A blow of ten from {@code striker}; how much of it the wielder lost. */
        float struckBy(LivingEntity striker) {
            body.setHealth(body.getMaxHealth());
            body.invulnerableTime = 0;
            body.hurt(body.damageSources().mobAttack(striker), 10f);
            float lost = body.getMaxHealth() - body.getHealth();
            body.setHealth(body.getMaxHealth());
            body.invulnerableTime = 0;
            return lost;
        }

        List<Float> blowsOn(LivingEntity struck) {
            return ear.blowsOn(struck);
        }

        float speed() {
            return system.attributes().current(AttributeSets.MOVE_SPEED);
        }

        StarBowComponent bow() {
            return StarBowComponent.of(body);
        }

        private List<MontageInstance> active() {
            AnimationBlueprintComponent animation = MontagePlays.blueprintOf(system.owner());
            return animation == null
                    ? List.of()
                    : animation.montages().instances().stream().filter(MontageInstance::isActive).toList();
        }

        @Nullable
        MontageInstance montage(String ref) {
            return active().stream().filter(each -> ref.equals(each.assetRef())).findFirst().orElse(null);
        }

        boolean plays(String ref) {
            return montage(ref) != null;
        }

        /** The one of the bow's own takes on the upper body it plays, or "". */
        String playing() {
            List<String> skipped = List.of(BowMoves.DODGE_MONTAGE, BowMoves.PHASE_MONTAGE, BowMoves.HURT_MONTAGE,
                    BowMoves.EQUIP_MONTAGE);
            return active().stream().map(MontageInstance::assetRef).filter(each -> !skipped.contains(each))
                    .findFirst().orElse("");
        }

        /** Nothing of a move is left: none runs, none is played, nothing is slowed, untouchable or kept waiting. */
        void atRest(String when) {
            for (String move : ALL_MOVES) {
                assertTrue(helper, "⭐ " + when + ": " + move + " over", !system.isAbilityActive(move));
            }
            assertEq(helper, "⭐ " + when + ": nothing played", List.of(),
                    active().stream().map(MontageInstance::assetRef).toList());
            assertEq(helper, "⭐ " + when + ": as fast as it goes", BowMoves.SPEED, speed() / unslowed(), 1e-3);
            for (GameplayTag left : Arrays.asList(BowMoves.DODGING, BowMoves.DODGING_JUST, BowMoves.FOCUSING,
                    EsGameplayTags.STATE_INVULNERABLE, EsGameplayTags.STATE_MOVEMENT_STOPPED,
                    EsGameplayTags.STATE_CASTING)) {
                assertTrue(helper, "⭐ " + when + ": no " + left.name(), !system.hasTag(left));
            }
            assertTrue(helper, "⭐ " + when + ": no counter", !bow().mayCounter());
        }

        private float unslowed() {
            return system.attributes().base(AttributeSets.MOVE_SPEED);
        }

        /** How many of a kind of thing the bow sends out are still in the test's area. */
        int flying(Class<? extends ESComponent> kind) {
            return all(kind).size();
        }

        /** Where the only one of a kind is; null for none, or several. */
        @Nullable
        Vec3 where(Class<? extends ESComponent> kind) {
            List<Entity> found = all(kind);
            return found.size() == 1 ? found.getFirst().position() : null;
        }

        private List<Entity> all(Class<? extends ESComponent> kind) {
            AABB area = new AABB(body.position(), body.position()).inflate(40);
            return helper.getLevel()
                    .getEntities((Entity) null, area, each -> ESEntityRuntime.findCached(each, kind) != null);
        }

        /** Runs {@code each} once a tick from when the level ticks what stands here, until it is done; then clears up. */
        void everyTick(IntPredicate each) {
            long[] first = {-1};
            int[] ticked = {0};
            boolean[] done = {false};
            helper.onEachTick(() -> {
                if (done[0]) {
                    return;
                }
                if (first[0] < 0) {
                    // the taking in hand over, too
                    if (!ExampleTests.ticking(helper.getLevel(), KEPT) || body.tickCount < 20) {
                        return;
                    }
                    first[0] = helper.getTick();
                    ticked[0] = body.tickCount;
                }
                try {
                    int t = (int) (helper.getTick() - first[0]);
                    if (!body.isRemoved() && body.tickCount - ticked[0] < t - 2) {
                        helper.fail("the wielder is no longer ticked at " + helper.relativePos(body.blockPosition()));
                    }
                    if (each.test(t)) {
                        done[0] = true;
                        clear();
                        helper.succeed();
                    }
                } catch (RuntimeException | AssertionError e) {
                    done[0] = true;
                    clear();
                    throw e;
                }
            });
        }

        private void clear() {
            ear.close();
            for (Entity other : others) {
                if (other instanceof ServerPlayer player) {
                    player.getServer().getPlayerList().remove(player);
                } else {
                    other.discard();
                }
            }
            if (side != null) {
                helper.getLevel().getScoreboard().removePlayerTeam(side);
            }
            leave(helper, body);
        }
    }
}
