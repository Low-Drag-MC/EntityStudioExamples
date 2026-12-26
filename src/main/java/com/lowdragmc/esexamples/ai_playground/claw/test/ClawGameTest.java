package com.lowdragmc.esexamples.ai_playground.claw.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.load;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.claw.ClawComponent;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Act;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Action;
import com.lowdragmc.esexamples.ai_playground.claw.ClawMessages.Moves;
import com.lowdragmc.esexamples.ai_playground.claw.ClawRoom;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Arcade;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Mood;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Round;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Frame;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Program.Phase;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyBody;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyKind;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyTable;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.Objects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** What the server does with those who play in the arcade. Each arcade floats at a height of its own, away from all others. */
@GameTestHolder(ESExamples.MOD_ID)
public final class ClawGameTest {

    private static final Vector3f BESIDE = new Vector3f(1.0f, ClawRoom.GROUND, 2.2f);
    private static final Vector3f FAR = new Vector3f(0f, ClawRoom.GROUND, 11f);
    /** Further than the arcade looks for its prizes. */
    private static final Vector3f AWAY = new Vector3f(0f, 24f, 0f);

    private ClawGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 9000)
    @PrefixGameTestTemplate(false)
    public static void aToyIsWonWithTheLeversAndComesOutOfTheFlap(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 0);
        ServerPlayer player = guest(helper, arcade, new Vector3f(ClawRoom.DESK));
        Hand hand = new Hand();
        helper.runAtTickTime(8900, () -> helper.fail("nothing won: " + state(arcade)));
        helper.onEachTick(() -> {
            if (arcade.arcade() == null || arcade.driver() != player.getId()) {
                ask(arcade, player, Action.STEP_UP);
                return;
            }
            hand.plays(arcade, player);
            if (arcade.round().wins() == 0) {
                return;
            }
            PrizeComponent prize = arcade.prizes().stream().findFirst().orElse(null);
            // a capsule brings a toy and no win, what was won with it comes a tick later
            if (prize == null || prize.hostEntity().tickCount < 60) {
                return;
            }
            Round round = arcade.round();
            assertTrue(helper, "each try cost a coin, and the toy paid", round.coins() > Round.COINS - round.tries());
            Vector3f at = arcade.place().local(prize.hostEntity().position());
            assertTrue(helper, "it lies on the floor before the machine: " + at, at.y > 0f && at.y < 0.9f && at.z > 0.8f && at.z < 4f);
            done(helper, arcade, player);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void aPrizeIsTakenPlacedAndADoubleIsChanged(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 1);
        // from here both the shelf and the change machine are in reach
        ServerPlayer player = guest(helper, arcade, new Vector3f(0f, ClawRoom.GROUND, 1.9f));
        ToyKind frog = ToyTable.kind("frog");
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> arcade.arcade().gives(frog))
                .thenWaitUntil(() -> assertTrue(helper, "it came out", !arcade.prizes().isEmpty()))
                .thenExecuteAfter(50, () -> {
                    prize(arcade).act(player, Action.TAKE);
                    assertEq(helper, "in their arms", player.getId(), prize(arcade).holder());
                    assertTrue(helper, "and known to be", PrizeComponent.heldBy(player) == prize(arcade));
                    assertTrue(helper, "their arms are about it", wears(player, ClawRoom.ARMS));
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "before their chest", prize(arcade).hostEntity().position()
                            .distanceTo(PrizeComponent.chest(player, player.position(), player.getYRot())) < 0.05);
                    ask(arcade, player, Action.SELL);
                    assertEq(helper, "it is no double", Round.COINS, arcade.round().coins());
                    ask(arcade, player, Action.PLACE);
                    assertTrue(helper, "it stands on the shelf", arcade.round().stands(frog));
                    assertTrue(helper, "and their arms are free", !wears(player, ClawRoom.ARMS));
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "and not in the level", arcade.prizes().isEmpty());
                    arcade.arcade().gives(frog);
                })
                .thenWaitUntil(() -> assertTrue(helper, "another came out", !arcade.prizes().isEmpty()))
                .thenExecuteAfter(50, () -> {
                    prize(arcade).act(player, Action.TAKE);
                    assertTrue(helper, "within reach: " + arcade.place().local(prize(arcade).hostEntity().position()), PrizeComponent.heldBy(player) != null);
                    ask(arcade, player, Action.PLACE);
                    assertTrue(helper, "there is no second place for it", PrizeComponent.heldBy(player) != null);
                    ask(arcade, player, Action.SELL);
                    assertEq(helper, "changed for coins", Round.COINS + Round.DOUBLE_PAYS, arcade.round().coins());
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "and gone", arcade.prizes().isEmpty());
                    done(helper, arcade, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void aPrizeIsThrownAndCaught(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 2);
        ServerPlayer thrower = guest(helper, arcade, BESIDE);
        ServerPlayer catcher = guest(helper, arcade, new Vector3f(1.0f, ClawRoom.GROUND, 5.6f));
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> arcade.arcade().gives(ToyTable.kind("owl")))
                .thenWaitUntil(() -> assertTrue(helper, "it came out", !arcade.prizes().isEmpty()))
                .thenExecuteAfter(40, () -> {
                    prize(arcade).act(thrower, Action.TAKE);
                    prize(arcade).act(catcher, Action.TAKE);
                    assertEq(helper, "nobody takes it out of another's arms", thrower.getId(), prize(arcade).holder());
                    prize(arcade).act(catcher, Action.THROW);
                    assertEq(helper, "nor throws it from there", thrower.getId(), prize(arcade).holder());
                })
                .thenExecuteAfter(3, () -> {
                    Vec3 way = catcher.position().subtract(thrower.position());
                    thrower.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
                    thrower.setYHeadRot(thrower.getYRot());
                    thrower.setXRot(-4f);
                    prize(arcade).act(thrower, Action.THROW);
                    assertEq(helper, "it is let go", -1, prize(arcade).holder());
                    assertTrue(helper, "and their arms are free", !wears(thrower, ClawRoom.ARMS));
                })
                .thenWaitUntil(() -> assertEq(helper, "the other has it", catcher.getId(), prize(arcade).holder()))
                .thenExecute(() -> {
                    assertTrue(helper, "in both arms", wears(catcher, ClawRoom.ARMS));
                    done(helper, arcade, thrower, catcher);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void theLeversGoRound(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 3);
        ServerPlayer first = guest(helper, arcade, new Vector3f(ClawRoom.DESK));
        ServerPlayer second = guest(helper, arcade, BESIDE);
        int[] number = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> ask(arcade, first, Action.STEP_UP))
                .thenWaitUntil(() -> assertEq(helper, "the first has them", first.getId(), arcade.driver()))
                .thenExecute(() -> ask(arcade, second, Action.STEP_UP))
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "the second waits", second.getId(), arcade.line().getFirst());
                    arcade.steer(second, new Arcade.Keys(1, 0f, 0f, true));
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "and cannot put a coin in", Round.COINS, arcade.round().coins());
                    arcade.steer(first, new Arcade.Keys(++number[0], 0f, 0f, true));
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "the first can", Phase.STEER, arcade.arcade().program.phase());
                    for (int i = 0; i < 4; i++) {
                        arcade.steer(first, new Arcade.Keys(++number[0], 0f, 0f, i == 3));
                    }
                })
                .thenWaitUntil(() -> assertEq(helper, "after the try it is the second's turn", second.getId(), arcade.driver()))
                .thenExecute(() -> {
                    assertEq(helper, "the first waits", first.getId(), arcade.line().getFirst());
                    ask(arcade, second, Action.STEP_BACK);
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "and is next as the other leaves", first.getId(), arcade.driver());
                    done(helper, arcade, first, second);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void threeShovesTiltItAndCostNoCoin(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 4);
        ServerPlayer player = guest(helper, arcade, new Vector3f(ClawRoom.DESK));
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it has toys", arcade.arcade() != null && arcade.arcade().cabinet.toys().size() == Arcade.HEAP))
                .thenExecuteAfter(40, () -> shove(arcade, player))
                .thenExecuteAfter(5, () -> shove(arcade, player))
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "nearly", arcade.tilt() > 0.6f && arcade.arcade().program.phase() == Phase.IDLE);
                    shove(arcade, player);
                })
                .thenExecuteAfter(2, () -> {
                    assertEq(helper, "tilted", Phase.SULK, arcade.arcade().program.phase());
                    assertEq(helper, "and offended", Mood.SULKING, arcade.mood());
                })
                .thenWaitUntil(() -> assertEq(helper, "it gets over it", Phase.IDLE, arcade.arcade().program.phase()))
                .thenExecute(() -> {
                    assertEq(helper, "no coin for it", Round.COINS, arcade.round().coins());
                    done(helper, arcade, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void whoIsFarOffDoesNothing(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 5);
        ServerPlayer player = guest(helper, arcade, FAR);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> {
                    ask(arcade, player, Action.STEP_UP);
                    shove(arcade, player);
                    arcade.arcade().gives(ToyTable.kind("car"));
                })
                .thenWaitUntil(() -> assertTrue(helper, "it came out", !arcade.prizes().isEmpty()))
                .thenExecute(() -> {
                    assertTrue(helper, "no levers", arcade.driver() < 0 && arcade.line().isEmpty());
                    assertTrue(helper, "no shove", arcade.arcade().tilt() == 0f);
                    prize(arcade).act(player, Action.TAKE);
                    assertEq(helper, "no toy", -1, prize(arcade).holder());
                    assertTrue(helper, "but the round's coins on their screen", wears(player));
                    put(arcade, player, new Vector3f(BESIDE));
                })
                .thenExecuteAfter(2, () -> {
                    prize(arcade).act(player, Action.TAKE);
                    assertEq(helper, "near by they have it", player.getId(), prize(arcade).holder());
                    put(arcade, player, AWAY);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "far away no coins are shown", !wears(player));
                    ask(arcade, player, Action.PLACE);
                    assertEq(helper, "and the shelf is out of reach", 0, arcade.round().standing());
                    // or it falls past the arcades below, and is a prize that lies there
                    PrizeComponent.heldBy(player).remove();
                    done(helper, arcade, player);
                });
    }

    /** Their client keeps the arcade, and the picture it had as they went. */
    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void whoComesBackFromAfarIsSentAllOfItAgain(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 8);
        ServerPlayer stays = guest(helper, arcade, BESIDE);
        ServerPlayer goes = guest(helper, arcade, new Vector3f(-1.0f, ClawRoom.GROUND, 2.2f));
        ChannelAttributes.getOrCreateCommonChannels(goes.connection.getConnection(), ConnectionProtocol.PLAY).add(Moves.TYPE.id());
        int[] seen = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> ask(arcade, goes, Action.WATCH))
                .thenExecuteAfter(20, () -> {
                    assertEq(helper, "all of it once", 1L, sentTo(goes).stream().filter(frame -> frame.full).count());
                    assertTrue(helper, "and what moves: the heap is poured", sentTo(goes).size() > 2);
                    put(arcade, goes, new Vector3f(0f, 0f, 70f));
                })
                .thenExecuteAfter(3, () -> seen[0] = sentTo(goes).size())
                .thenExecuteAfter(10, () -> {
                    assertEq(helper, "nothing so far off", seen[0], sentTo(goes).size());
                    put(arcade, goes, new Vector3f(0f, 0f, 60f));
                })
                .thenExecuteAfter(5, () -> {
                    List<Frame> all = sentTo(goes);
                    assertTrue(helper, "all of it first", all.size() > seen[0] && all.get(seen[0]).full);
                    assertEq(helper, "and only once", 2L, all.stream().filter(frame -> frame.full).count());
                    assertTrue(helper, "then what moves", all.size() > seen[0] + 2);
                    done(helper, arcade, stays, goes);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theCoinsStayOnTheScreenAsAnotherArcadeGoes(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 9);
        ClawComponent other = arcade(helper, 9, 9);
        ServerPlayer player = guest(helper, arcade, BESIDE);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "both run", arcade.arcade() != null && other.arcade() != null))
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "a guest of both", wears(player));
                    other.hostEntity().discard();
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "and still of the one that is there", wears(player));
                    done(helper, arcade, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void eachArcadeMindsItsOwnPrizes(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 10);
        ClawComponent other = arcade(helper, 10, 9);
        ServerPlayer holder = guest(helper, arcade, BESIDE);
        ServerPlayer player = guest(helper, other, new Vector3f(ClawRoom.DESK));
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "both run", arcade.arcade() != null && other.arcade() != null))
                .thenExecute(() -> {
                    arcade.arcade().gives(ToyTable.kind("frog"));
                    other.arcade().gives(ToyTable.kind("owl"));
                })
                .thenWaitUntil(() -> assertTrue(helper, "they came out", !arcade.prizes().isEmpty() && !other.prizes().isEmpty()))
                .thenExecuteAfter(40, () -> {
                    assertEq(helper, "one here", List.of("frog"), arcade.prizes().stream().map(prize -> prize.kind).toList());
                    assertEq(helper, "and one there", List.of("owl"), other.prizes().stream().map(prize -> prize.kind).toList());
                    prize(arcade).act(holder, Action.TAKE);
                    assertTrue(helper, "in their arms", PrizeComponent.heldBy(holder) != null);
                    prize(other).remove();
                    other.arcade().round.load(0, 5, 0, 0, 0, Round.State.PLAYING);
                })
                .thenWaitUntil(() -> assertEq(helper, "no prize of its own keeps it from ending", Round.State.BROKE, other.round().state()))
                .thenExecute(() -> ask(other, player, Action.ANEW))
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "a new round there", Round.State.PLAYING, other.round().state());
                    assertTrue(helper, "takes nothing from here", PrizeComponent.heldBy(holder) != null);
                    other.hostEntity().discard();
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "nor does its going", PrizeComponent.heldBy(holder) != null);
                    done(helper, arcade, holder, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void prizesGoWithTheirRoundAndWithTheirArcade(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 11);
        ServerPlayer player = guest(helper, arcade, new Vector3f(ClawRoom.DESK));
        ServerPlayer carrier = guest(helper, arcade, BESIDE);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> arcade.arcade().gives(ToyTable.kind("frog")))
                .thenWaitUntil(() -> assertTrue(helper, "it came out", !arcade.prizes().isEmpty()))
                .thenExecuteAfter(40, () -> {
                    prize(arcade).act(carrier, Action.TAKE);
                    put(arcade, carrier, AWAY);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "carried off", PrizeComponent.heldBy(carrier) != null && arcade.prizes().isEmpty());
                    arcade.arcade().round.load(0, 9, 0, 0, 0, Round.State.BROKE);
                    ask(arcade, player, Action.ANEW);
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "a new round", Round.State.PLAYING, arcade.round().state());
                    assertTrue(helper, "without the last one's prize", PrizeComponent.heldBy(carrier) == null);
                    assertTrue(helper, "and their arms are free", !wears(carrier, ClawRoom.ARMS));
                    put(arcade, carrier, BESIDE);
                    arcade.arcade().gives(ToyTable.kind("car"));
                })
                .thenWaitUntil(() -> assertTrue(helper, "another came out", !arcade.prizes().isEmpty()))
                .thenExecuteAfter(40, () -> {
                    prize(arcade).act(carrier, Action.TAKE);
                    put(arcade, carrier, AWAY);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "carried off too", PrizeComponent.heldBy(carrier) != null);
                    arcade.hostEntity().discard();
                    assertTrue(helper, "gone with the arcade", PrizeComponent.heldBy(carrier) == null);
                    assertTrue(helper, "and their arms are free again", !wears(carrier, ClawRoom.ARMS));
                    leave(player, carrier);
                    helper.succeed();
                });
    }

    /** As a world is left with a toy in one's arms: its body sleeps there, and nobody has it as it is loaded. */
    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void aPrizeSavedInSomebodysArmsFallsOnceItIsLoaded(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 12);
        ServerPlayer player = guest(helper, arcade, BESIDE);
        ServerPlayer stays = guest(helper, arcade, new Vector3f(ClawRoom.DESK));
        Entity[] loaded = new Entity[1];
        double[] high = new double[1];
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> arcade.arcade().gives(ToyTable.kind("frog")))
                .thenWaitUntil(() -> assertTrue(helper, "it came out", !arcade.prizes().isEmpty()))
                .thenExecuteAfter(40, () -> prize(arcade).act(player, Action.TAKE))
                .thenExecuteAfter(30, () -> {
                    Entity toy = PrizeComponent.heldBy(player).hostEntity();
                    high[0] = toy.getY();
                    CompoundTag saved = new CompoundTag();
                    assertTrue(helper, "it is saved", toy.save(saved));
                    leave(player);
                    toy.discard();
                    loaded[0] = EntityType.create(saved, helper.getLevel()).orElseThrow();
                    helper.getLevel().addFreshEntity(loaded[0]);
                })
                .thenExecuteAfter(30, () -> {
                    assertTrue(helper, "it lies on the floor, from " + high[0] + " at " + loaded[0].getY(), loaded[0].getY() < high[0] - 0.4);
                    assertEq(helper, "and is this arcade's as before", 1, arcade.prizes().size());
                    done(helper, arcade, stays);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 900)
    @PrefixGameTestTemplate(false)
    public static void withSevenThereTheBigOneComesAndWithEightItIsWon(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 6);
        ServerPlayer player = guest(helper, arcade, new Vector3f(ClawRoom.DESK));
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it has toys", arcade.arcade() != null && arcade.arcade().cabinet.toys().size() == Arcade.HEAP))
                .thenExecute(() -> {
                    ToyTable.kinds().stream().filter(kind -> !kind.big() && !kind.special()).skip(1).forEach(kind -> arcade.arcade().place(kind));
                    assertTrue(helper, "not yet", !arcade.round().bigIsDue());
                    arcade.arcade().place(ToyTable.kind("owl"));
                })
                .thenWaitUntil(() -> assertTrue(helper, "the Big One is in",
                        arcade.arcade().cabinet.toys().stream().anyMatch(toy -> toy.kind.big())))
                .thenExecute(() -> {
                    ask(arcade, player, Action.ANEW);
                    assertEq(helper, "nobody ends a round that is played", 7, arcade.round().standing());
                    arcade.arcade().place(ToyTable.big());
                    assertEq(helper, "won", Round.State.WON, arcade.round().state());
                    ask(arcade, player, Action.ANEW);
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "a new round", Round.State.PLAYING, arcade.round().state());
                    assertEq(helper, "with an empty shelf", 0, arcade.round().standing());
                    assertEq(helper, "and coins", Round.COINS, arcade.round().coins());
                    assertTrue(helper, "and without the Big One", arcade.arcade().cabinet.toys().stream().noneMatch(toy -> toy.kind.big()));
                    done(helper, arcade, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 600)
    @PrefixGameTestTemplate(false)
    public static void theRoundIsStillThereAfterTheArcadeWasUnloaded(GameTestHelper helper) {
        ClawComponent arcade = arcade(helper, 7);
        ServerPlayer player = guest(helper, arcade, BESIDE);
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "it runs", arcade.arcade() != null))
                .thenExecute(() -> {
                    arcade.arcade().round.insert();
                    arcade.arcade().place(ToyTable.kind("vase"));
                })
                .thenExecuteAfter(3, () -> {
                    CompoundTag saved = new CompoundTag();
                    assertTrue(helper, "it is saved", arcade.hostEntity().save(saved));
                    arcade.hostEntity().discard();
                    Entity again = EntityType.create(saved, helper.getLevel()).orElseThrow();
                    helper.getLevel().addFreshEntity(again);
                    ESLevelRuntime.tick(again);
                    MountStates.applyPending(again);
                    ClawComponent loaded = ESEntityRuntime.find(again, ClawComponent.class);
                    assertEq(helper, "the coins", Round.COINS - 1, loaded.round().coins());
                    assertEq(helper, "the tries", 1, loaded.round().tries());
                    assertTrue(helper, "and the shelf", loaded.round().stands(ToyTable.kind("vase")) && loaded.round().standing() == 1);
                    done(helper, loaded, player);
                });
    }

    // ---- an arcade and people in it

    /** Plays by what the server knows: over the highest toy, and down. */
    private static final class Hand {
        private int number;
        private int target = -1;

        void plays(ClawComponent component, ServerPlayer player) {
            Arcade arcade = component.arcade();
            float x = 0f;
            float z = 0f;
            boolean pressed = false;
            switch (arcade.program.phase()) {
                case IDLE -> {
                    target = -1;
                    pressed = arcade.cabinet.toys().size() >= Arcade.HEAP && arcade.program.ticks() > 60;
                }
                case STEER -> {
                    ToyBody toy = target < 0 ? highest(arcade) : arcade.cabinet.toy(target);
                    target = toy == null ? -1 : toy.id;
                    if (toy != null) {
                        Vector3d at = toy.onTrunk(toy.kind.grip(), new Vector3d());
                        double wayX = Math.clamp(at.x, -Machine.REACH, Machine.REACH) - arcade.cabinet.crane.rail.x;
                        double wayZ = Math.clamp(at.z, -Machine.REACH, Machine.REACH) - arcade.cabinet.crane.rail.z;
                        double way = Math.hypot(wayX, wayZ);
                        if (way > 0.015) {
                            double part = Math.min(1, way * 4) / way;
                            x = (float) (wayX * part);
                            z = (float) (wayZ * part);
                        }
                        pressed = way <= 0.015 && arcade.program.ticks() > 100;
                    }
                }
                default -> {
                }
            }
            component.steer(player, new Arcade.Keys(++number, x, z, pressed));
        }

        @Nullable
        private static ToyBody highest(Arcade arcade) {
            ToyBody best = null;
            double highest = -1;
            for (ToyBody toy : arcade.cabinet.toys()) {
                Vector3d at = toy.onTrunk(toy.kind.grip(), new Vector3d());
                if (at.y > highest && Math.abs(at.x) < Machine.REACH && Math.abs(at.z) < Machine.REACH && !Machine.overChute(at.x - 0.1, at.z + 0.1)) {
                    highest = at.y;
                    best = toy;
                }
            }
            return best;
        }
    }

    private static ClawComponent arcade(GameTestHelper helper, int number) {
        return arcade(helper, number, 0);
    }

    /** @param above so far over where the arcade of that number is */
    private static ClawComponent arcade(GameTestHelper helper, int number, double above) {
        load(helper);
        StudioEntity house = new StudioEntity(ESEntities.STUDIO_ENTITY.get(), helper.getLevel());
        Vec3 corner = helper.absoluteVec(new Vec3(1, 0, 1));
        house.setPos(corner.x, corner.y + 900 + 80 * number + above, corner.z);
        house.setPrefabRef(ClawRoom.ARCADE);
        helper.getLevel().addFreshEntity(house);
        ESLevelRuntime.tick(house);
        ClawComponent arcade = ESEntityRuntime.find(house, ClawComponent.class);
        assertTrue(helper, "an arcade", arcade != null);
        return arcade;
    }

    private static ServerPlayer guest(GameTestHelper helper, ClawComponent arcade, Vector3f at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // what a guest wears is sent to every player near, whose mock connections take no attachments until told they do
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        player.setNoGravity(true);
        put(arcade, player, at);
        return player;
    }

    private static void put(ClawComponent arcade, ServerPlayer player, Vector3f at) {
        player.setPos(arcade.place().world(at));
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void ask(ClawComponent arcade, ServerPlayer player, Action action) {
        arcade.act(player, new Act(arcade.hostEntity().getId(), action, 0, 0f, 0f));
    }

    private static void shove(ClawComponent arcade, ServerPlayer player) {
        arcade.act(player, new Act(arcade.hostEntity().getId(), Action.NUDGE, 0, 0f, -1f));
    }

    private static PrizeComponent prize(ClawComponent arcade) {
        return arcade.prizes().getFirst();
    }

    /** What was sent of the machine to one whose connection takes it. */
    private static List<Frame> sentTo(ServerPlayer player) {
        EmbeddedChannel channel = (EmbeddedChannel) player.connection.getConnection().channel();
        return channel.outboundMessages().stream()
                .map(sent -> sent instanceof ClientboundCustomPayloadPacket packet && packet.payload() instanceof Moves moves ? Frame.read(moves.frame()) : null)
                .filter(Objects::nonNull).toList();
    }

    private static boolean wears(ServerPlayer player) {
        return wears(player, ClawRoom.GUEST);
    }

    private static boolean wears(ServerPlayer player, ResourceLocation prefab) {
        return IESEntity.of(player).esMounts().stream().anyMatch(mount -> mount.prefab().equals(prefab));
    }

    private static String state(ClawComponent arcade) {
        return arcade.arcade() == null ? "no machine" : arcade.arcade().program.phase() + ", " + arcade.round().tries() + " tries, "
                + arcade.round().coins() + " coins, " + arcade.arcade().cabinet.toys().size() + " toys, driver " + arcade.driver();
    }

    /** Its prizes go with the arcade. */
    private static void done(GameTestHelper helper, ClawComponent arcade, ServerPlayer... players) {
        leave(players);
        arcade.hostEntity().discard();
        helper.succeed();
    }

    private static void leave(ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.getServer().getPlayerList().remove(player);
        }
    }
}
