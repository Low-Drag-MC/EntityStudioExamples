package com.lowdragmc.esexamples.ai_playground.fishing.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.load;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingSounds;
import com.lowdragmc.esexamples.ai_playground.fishing.Hands;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Angler;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Angler.Skill;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Kind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Mate;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage.Ware;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Random;
import java.util.TreeSet;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;

/** The server's half of a bottle: who may do what, and where they are put. Each bottle floats at a height of its own, away from all others. */
@GameTestHolder(ESExamples.MOD_ID)
public final class FishingGameTest {

    private FishingGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 3600)
    @PrefixGameTestTemplate(false)
    public static void aFishIsCaughtWeighedAndSold(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 0);
        ServerPlayer player = player(helper, bottle);
        bottle.act(player, Action.ENTER, 0, 0f);
        Voyage voyage = bottle.voyage();
        Fisher one = voyage.fishers[0];
        ashore(bottle, player, 1.2f, 9.5f);
        Angler hands = new Angler(Skill.MASTER, new Random(4));
        int[] strikesAt = {-1};
        boolean[] sails = new boolean[1];
        helper.runAtTickTime(3500, () -> helper.fail("nothing caught in time: " + one.tackle.state + ", landed " + one.landed + ", lost " + one.lost));
        helper.onEachTick(() -> {
            if (!sails[0]) {
                bottle.act(player, Action.BOARD, 0, 0f);
                if (one.boat != 0) {
                    return;
                }
                sails[0] = true;
                assertTrue(helper, "he sits in it", player.getVehicle() == bottle.hostEntity());
                bottle.act(player, Action.LURE, LureKind.CRUMB.ordinal(), 0f);
                bottle.act(player, Action.DEPTH, 0, 2f);
            }
            if (one.landed > 0) {
                bottle.act(player, Action.WEIGH, 0, 0f);
                assertEq(helper, "nothing is weighed out at sea", 0, voyage.pearls);
                bottle.act(player, Action.ASHORE, 0, 0f);
                assertTrue(helper, "he is on the pier", !player.isPassenger() && one.boat < 0);
                ashore(bottle, player, 1.35f, 3.4f);
                one.eye.set(bottle.place().rules(player.getEyePosition()));
                one.bag.add(new Fisher.Catch(Kind.PIKE, 1.1f));
                bottle.act(player, Action.BUY, Ware.LINE.ordinal(), 0f);
                assertEq(helper, "no line without pearls", 0, voyage.wares[Ware.LINE.ordinal()]);
                bottle.act(player, Action.WEIGH, 0, 0f);
                assertTrue(helper, "it is weighed", voyage.pearls > 0 && one.bag.isEmpty());
                voyage.pearls = 12;
                bottle.act(player, Action.BUY, Ware.LINE.ordinal(), 0f);
                assertEq(helper, "and a line bought for it", 1, voyage.wares[Ware.LINE.ordinal()]);
                assertEq(helper, "at its price", 0, voyage.pearls);
                assertTrue(helper, "all may read it off the bottle", bottle.chart().found() == 1 && bottle.chart().step(Ware.LINE) == 1);
                done(helper, bottle, player);
                return;
            }
            if (one.fight != null) {
                hands.watch(one.fight);
                float yaw = (float) Math.atan2(one.fight.fish.x - one.eye.x, one.fight.fish.z - one.eye.z) + 0.6f * hands.lean;
                tell(bottle, player, 0, 0, 0, hands.reel, hands.give, yaw);
                return;
            }
            tell(bottle, player, 0, 0, 0, false, false, 0.2f);
            if (one.tackle.state == Tackle.State.HOME) {
                bottle.act(player, Action.CAST, 0, 0.7f);
            } else if (one.tackle.state == Tackle.State.SWIMS) {
                boolean bites = voyage.sea.fish.stream().anyMatch(fish -> fish.mood == Fish.Mood.BITES);
                strikesAt[0] = bites ? strikesAt[0] < 0 ? voyage.tick + 4 : strikesAt[0] : -1;
                if (strikesAt[0] >= 0 && voyage.tick >= strikesAt[0]) {
                    bottle.act(player, Action.STRIKE, voyage.tick, 0f);
                    strikesAt[0] = -1;
                }
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void fourSailAndNobodyElseDoesAnything(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 1);
        ServerPlayer[] all = new ServerPlayer[5];
        for (int i = 0; i < all.length; i++) {
            all[i] = player(helper, bottle);
            bottle.act(all[i], Action.ENTER, 0, 0f);
        }
        assertEq(helper, "four are in", 4, bottle.chart().crew().size());
        assertEq(helper, "the fifth is not", GameType.SURVIVAL, all[4].gameMode.getGameModeForPlayer());
        Voyage voyage = bottle.voyage();
        bottle.act(all[4], Action.BOARD, 0, 0f);
        bottle.act(all[4], Action.CAST, 0, 1f);
        bottle.act(all[4], Action.AGAIN, 0, 0f);
        assertTrue(helper, "whose word counts for nothing", bottle.voyage() == voyage && bottle.chart().on(0, 0) == null);
        bottle.act(all[0], Action.BOARD, 0, 0f);
        assertTrue(helper, "a boat is not boarded from afar", bottle.chart().on(0, 0) == null);
        for (int i = 0; i < 4; i++) {
            ashore(bottle, all[i], i < 2 ? 1f : -1f, 10.5f);
        }
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    for (int i = 0; i < 4; i++) {
                        bottle.act(all[i], Action.BOARD, i / 2, 0f);
                    }
                    for (int boat = 0; boat < 2; boat++) {
                        for (int seat = 0; seat < 2; seat++) {
                            assertTrue(helper, "each seat has its own", bottle.chart().on(boat, seat) != null);
                        }
                    }
                    assertEq(helper, "and all ride", 4, bottle.hostEntity().getPassengers().size());
                    bottle.act(all[0], Action.PLUCK, 0, 0f);
                    assertTrue(helper, "there is no message without its keeper", bottle.chart().phase() == Voyage.Phase.FISHING);
                    // one goes, and the other sits alone
                    bottle.act(all[1], Action.LEAVE, 0, 0f);
                    assertTrue(helper, "one is out", !all[1].isPassenger() && bottle.chart().crew().size() == 3);
                    bottle.act(all[4], Action.ENTER, 0, 0f);
                    assertEq(helper, "and there is room for the fifth", 4, bottle.chart().crew().size());
                })
                .thenExecuteAfter(3, () -> done(helper, bottle, all));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoFallsInIsPutOnThePier(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 2);
        ServerPlayer player = player(helper, bottle);
        bottle.act(player, Action.ENTER, 0, 0f);
        Vec3 into = bottle.place().level(5f, -1f, 15f);
        player.setPos(into);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    var at = bottle.place().rules(player.position());
                    assertTrue(helper, "he is on the pier again: " + at, Bottle.onPier(at.x, at.z, 0f) && at.y > 0.5f);
                    assertEq(helper, "unhurt", player.getMaxHealth(), player.getHealth());
                    ashore(bottle, player, 1f, 10.5f);
                })
                .thenExecuteAfter(2, () -> {
                    bottle.act(player, Action.BOARD, 0, 0f);
                    assertTrue(helper, "he sits in the boat", player.isPassenger());
                    // out in the middle of the sea there is no pier
                    bottle.voyage().boats[0].z = 30f;
                    bottle.act(player, Action.ASHORE, 0, 0f);
                    var at = bottle.place().rules(player.position());
                    assertTrue(helper, "and is brought to the pier: " + at, !player.isPassenger() && Bottle.onPier(at.x, at.z, 0f));
                })
                .thenExecuteAfter(2, () -> done(helper, bottle, player));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoLeavesIsWhatTheyWereWhereTheyWere(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 3);
        ServerPlayer one = player(helper, bottle);
        ServerPlayer other = player(helper, bottle);
        Vec3 from = one.position();
        bottle.act(one, Action.ENTER, 0, 0f);
        bottle.act(other, Action.ENTER, 0, 0f);
        assertEq(helper, "no blocks are broken in there", GameType.ADVENTURE, one.gameMode.getGameModeForPlayer());
        assertTrue(helper, "he wears the kit", wears(one));
        ashore(bottle, one, 1f, 10.5f);
        ashore(bottle, other, 1f, 10.5f);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    bottle.act(one, Action.BOARD, 0, 0f);
                    bottle.act(other, Action.BOARD, 0, 0f);
                    bottle.act(one, Action.LEAVE, 0, 0f);
                    assertTrue(helper, "back where he was", one.position().distanceTo(from) < 0.1 && !one.isPassenger());
                    assertEq(helper, "as he was", GameType.SURVIVAL, one.gameMode.getGameModeForPlayer());
                    assertTrue(helper, "without the kit", !wears(one));
                    bottle.hostEntity().discard();
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "who was in a bottle that was taken away is out as well", !other.isPassenger() && !wears(other));
                    assertEq(helper, "as they were", GameType.SURVIVAL, other.gameMode.getGameModeForPlayer());
                    done(helper, bottle, one, other);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 14000)
    @PrefixGameTestTemplate(false)
    public static void theOldOneGivesTheMessageBackAndAllBeginsAnew(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 4);
        ServerPlayer player = player(helper, bottle);
        bottle.setSeed(11);
        bottle.act(player, Action.ENTER, 0, 0f);
        Voyage voyage = bottle.voyage();
        Fisher one = voyage.fishers[0];
        for (int i = 0; i < Voyage.NEEDS; i++) {
            voyage.album[i] = new Voyage.Page(1, 1f, 0);
        }
        voyage.wares[0] = voyage.wares[1] = 2;
        ashore(bottle, player, 1f, 10.5f);
        Mate mate = new Mate(voyage, one, Skill.MASTER, new Random(5));
        int[] stroke = new int[1];
        int[] boat = {-1};
        helper.runAtTickTime(13_900, () -> helper.fail("not won in time: " + voyage.phase + ", " + voyage.old.phase + ", " + voyage.old.stamina));
        helper.onEachTick(() -> {
            if (voyage.phase == Voyage.Phase.DAWN) {
                assertTrue(helper, "it is won, and all know it", bottle.chart().phase() == Voyage.Phase.DAWN && bottle.chart().took() > 0);
                bottle.act(player, Action.AGAIN, 0, 0f);
                assertTrue(helper, "a new voyage", bottle.voyage() != voyage && bottle.chart().phase() == Voyage.Phase.FISHING && bottle.chart().found() == 0);
                assertTrue(helper, "with the same crew, on the pier", bottle.chart().sailor(player) != null && !player.isPassenger());
                done(helper, bottle, player);
                return;
            }
            if (one.boat < 0) {
                ashore(bottle, player, 1f, 10.5f);
                bottle.act(player, Action.BOARD, voyage.sunk[0] > 0 ? 1 : 0, 0f);
                return;
            }
            if (boat[0] != one.boat) {
                boat[0] = one.boat;
                stroke[0] = 0;
            }
            voyage.news.forEach(mate::hear);
            mate.step();
            tell(bottle, player, ++stroke[0], mate.ahead, mate.turn, one.pulls, one.gives, one.yaw);
        });
    }

    /** What the code names and what there is to be heard are the same, each with its files and its words. */
    @GameTest(template = "empty")
    @PrefixGameTestTemplate(false)
    public static void everySoundIsThereAndIsUsed(GameTestHelper helper) throws Exception {
        String at = "/assets/" + FishingExample.NS + "/";
        JsonObject sounds = read(at + "sounds.json");
        assertEq(helper, "the names of the code and of the file", new TreeSet<>(FishingSounds.NAMES), new TreeSet<>(sounds.keySet()));
        // an enum of the client's, which has nothing of the client in it
        for (Object cue : Class.forName("com.lowdragmc.esexamples.ai_playground.fishing.client.Effects$Cue").getEnumConstants()) {
            assertTrue(helper, "a sound for " + cue, sounds.has(cue.toString().toLowerCase(Locale.ROOT)));
        }
        JsonObject english = read(at + "lang/en_us.json");
        JsonObject chinese = read(at + "lang/zh_cn.json");
        for (String name : sounds.keySet()) {
            JsonObject event = sounds.getAsJsonObject(name);
            for (JsonElement each : event.getAsJsonArray("sounds")) {
                String file = each.getAsJsonObject().get("name").getAsString().split(":")[1];
                assertTrue(helper, "the file " + file, FishingGameTest.class.getResource(at + "sounds/" + file + ".ogg") != null);
            }
            if (event.has("subtitle")) {
                String key = event.get("subtitle").getAsString();
                assertTrue(helper, "words for " + key, english.has(key) && chinese.has(key));
            }
        }
        helper.succeed();
    }

    /** Who has the Old One at the line goes, by the door and by the wire: the others go on, and there is room for another. */
    @GameTest(template = "empty", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void whoHoldsTheOldOneGoesAndTheOthersGoOn(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 5);
        ServerPlayer rows = player(helper, bottle);
        ServerPlayer sits = player(helper, bottle);
        ServerPlayer comes = player(helper, bottle);
        for (ServerPlayer each : new ServerPlayer[] {rows, sits}) {
            bottle.act(each, Action.ENTER, 0, 0f);
            ashore(bottle, each, 1f, 10.5f);
        }
        Voyage voyage = bottle.voyage();
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    bottle.act(rows, Action.BOARD, 0, 0f);
                    bottle.act(sits, Action.BOARD, 0, 0f);
                    voyage.storm();
                    voyage.boats[0].z = 30f;
                    takes(voyage, 0);
                    bottle.act(rows, Action.AGAIN, 0, 0f);
                    assertTrue(helper, "nobody begins anew over the others' heads", bottle.voyage() == voyage);
                })
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "it is on", voyage.old.isOn());
                    bottle.act(rows, Action.LEAVE, 0, 0f);
                    assertTrue(helper, "it is off with who held it", !voyage.old.isOn() && !rows.isPassenger());
                    assertTrue(helper, "the other sits there still", sits.isPassenger() && bottle.chart().sailor(sits).boat() == 0);
                    bottle.act(sits, Action.BOARD, 0, 0f);
                    assertEq(helper, "and takes the oars", 0, bottle.chart().sailor(sits).seat());
                    // in the middle of the storm
                    bottle.act(comes, Action.ENTER, 0, 0f);
                    assertEq(helper, "one comes in", 2, bottle.chart().crew().size());
                    ashore(bottle, comes, -1f, 10.5f);
                })
                .thenExecuteAfter(2, () -> {
                    bottle.act(comes, Action.BOARD, 1, 0f);
                    assertTrue(helper, "and into the other boat", comes.isPassenger());
                    takes(voyage, voyage.fishers[0] != null && voyage.fishers[0].boat == 0 ? 0 : 1);
                })
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "it is on again", voyage.old.isOn());
                    sits.getServer().getPlayerList().remove(sits);
                })
                .thenExecuteAfter(3, () -> {
                    assertTrue(helper, "whose wire is cut is out, and it is off", !voyage.old.isOn() && bottle.chart().crew().size() == 1);
                    assertTrue(helper, "it is the same voyage", bottle.voyage() == voyage && voyage.phase == Voyage.Phase.STORM);
                    done(helper, bottle, rows, comes);
                });
    }

    /** A boat goes down with two in it, one of whom has a fish on: both are on the pier, and sail again as soon as it is back. */
    @GameTest(template = "empty", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void aBoatGoesDownAndItsCrewSailsAgain(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 6);
        ServerPlayer rows = player(helper, bottle);
        ServerPlayer sits = player(helper, bottle);
        for (ServerPlayer each : new ServerPlayer[] {rows, sits}) {
            bottle.act(each, Action.ENTER, 0, 0f);
            ashore(bottle, each, 1f, 10.5f);
        }
        Voyage voyage = bottle.voyage();
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    bottle.act(rows, Action.BOARD, 0, 0f);
                    bottle.act(sits, Action.BOARD, 0, 0f);
                    voyage.storm();
                    voyage.boats[0].z = 30f;
                    takes(voyage, 0);
                    bites(voyage, 1);
                    assertTrue(helper, "the other has a fish", voyage.fishers[1].fight != null);
                    voyage.planks[0] = 0;
                })
                .thenExecuteAfter(3, () -> {
                    for (ServerPlayer each : new ServerPlayer[] {rows, sits}) {
                        var at = bottle.place().rules(each.position());
                        assertTrue(helper, "on the pier: " + at, !each.isPassenger() && Bottle.onPier(at.x, at.z, 0f) && at.y > 0.5f);
                    }
                    assertTrue(helper, "with nothing at their lines", !voyage.old.isOn() && voyage.fishers[1].fight == null && voyage.fishers[1].hooked == null
                            && voyage.fishers[1].tackle.state == Tackle.State.HOME);
                    ashore(bottle, rows, 1f, 10.5f);
                    ashore(bottle, sits, -1f, 10.5f);
                })
                .thenExecuteAfter(2, () -> {
                    bottle.act(rows, Action.BOARD, 0, 0f);
                    assertTrue(helper, "there is no boat yet", !rows.isPassenger());
                    bottle.act(sits, Action.BOARD, 1, 0f);
                    assertTrue(helper, "but the other one", sits.isPassenger());
                })
                .thenExecuteAfter(130, () -> {
                    bottle.act(rows, Action.BOARD, 0, 0f);
                    assertTrue(helper, "and there it is again, whole", rows.isPassenger() && voyage.planks[0] == Voyage.PLANKS);
                    done(helper, bottle, rows, sits);
                });
    }

    /** The last one goes, whatever is going on: the bottle is as before, and whoever comes next begins a voyage of their own. */
    @GameTest(template = "empty", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void theLastWhoGoesEndsItWhateverIsGoingOn(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 7);
        ServerPlayer player = player(helper, bottle);
        var sequence = helper.startSequence();
        for (int turn = 0; turn < 4; turn++) {
            int now = turn;
            Voyage[] was = new Voyage[1];
            sequence.thenExecuteAfter(3, () -> {
                        bottle.act(player, Action.ENTER, 0, 0f);
                        assertEq(helper, "a voyage from its beginning", Voyage.Phase.FISHING, bottle.voyage().phase);
                        assertEq(helper, "and its number", now + 1, bottle.chart().number());
                        ashore(bottle, player, 1f, 10.5f);
                    })
                    .thenExecuteAfter(2, () -> {
                        bottle.act(player, Action.BOARD, 0, 0f);
                        Voyage voyage = was[0] = bottle.voyage();
                        voyage.boats[0].z = 30f;
                        switch (now) {
                            case 0 -> bites(voyage, 0);
                            case 1 -> {
                                voyage.storm();
                                takes(voyage, 0);
                            }
                            case 2 -> voyage.phase = Voyage.Phase.DAWN;
                            default -> bottle.act(player, Action.CAST, 0, 1f);
                        }
                    })
                    .thenExecuteAfter(4, () -> {
                        assertTrue(helper, "it goes on until then: " + now, bottle.voyage() == was[0]);
                        bottle.act(player, Action.LEAVE, 0, 0f);
                        assertTrue(helper, "nobody sails: " + now, bottle.voyage() == null && bottle.chart().crew().isEmpty());
                        assertTrue(helper, "and he is out: " + now, !player.isPassenger() && !wears(player)
                                && player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL && !bottle.place().isInside(player.position(), 0f));
                    });
        }
        sequence.thenExecuteAfter(3, () -> done(helper, bottle, player));
    }

    /** Who dies in there, or is taken to another world, is out of it as what they were, and stays where they went. */
    @GameTest(template = "empty", timeoutTicks = 300)
    @PrefixGameTestTemplate(false)
    public static void whoDiesOrIsTakenElsewhereIsOutOfIt(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 8);
        ServerPlayer dies = player(helper, bottle);
        ServerPlayer goes = player(helper, bottle);
        ServerPlayer stays = player(helper, bottle);
        for (ServerPlayer each : new ServerPlayer[] {dies, goes, stays}) {
            bottle.act(each, Action.ENTER, 0, 0f);
            ashore(bottle, each, 1f, 10.5f);
        }
        Voyage voyage = bottle.voyage();
        ServerPlayer[] anew = new ServerPlayer[1];
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    bottle.act(dies, Action.BOARD, 0, 0f);
                    bottle.act(goes, Action.BOARD, 0, 0f);
                    dies.kill();
                    assertTrue(helper, "that no bottle keeps off", dies.isDeadOrDying());
                    anew[0] = dies.getServer().getPlayerList().respawn(dies, false, Entity.RemovalReason.KILLED);
                    goes.stopRiding();
                    goes.teleportTo(goes.getServer().getLevel(Level.NETHER), 0.5, 90, 0.5, 0f, 0f);
                })
                .thenExecuteAfter(3, () -> {
                    assertEq(helper, "one is left", 1, bottle.chart().crew().size());
                    assertTrue(helper, "in the same voyage", bottle.voyage() == voyage && bottle.chart().sailor(stays) != null);
                    for (ServerPlayer each : new ServerPlayer[] {anew[0], goes}) {
                        assertTrue(helper, "without the kit", !wears(each));
                        assertEq(helper, "as they were", GameType.SURVIVAL, each.gameMode.getGameModeForPlayer());
                    }
                    assertTrue(helper, "and stays there", goes.level().dimension() == Level.NETHER);
                    done(helper, bottle, anew[0], goes, stays);
                });
    }

    /** A command or a warp in the same world gets one out of there, off the pier and out of a boat, and one has one's things again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoIsCalledAwayInTheSameWorldStaysThere(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 9);
        ServerPlayer walks = player(helper, bottle);
        ServerPlayer sits = player(helper, bottle);
        walks.getInventory().selected = 6;
        Vec3 there = bottle.place().origin().add(150, 5, 0);
        bottle.act(walks, Action.ENTER, 0, 0f);
        bottle.act(sits, Action.ENTER, 0, 0f);
        walks.getInventory().selected = 1;
        ashore(bottle, sits, 1f, 10.5f);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    bottle.act(sits, Action.BOARD, 0, 0f);
                    assertTrue(helper, "one sits in a boat", sits.isPassenger());
                })
                .thenExecuteAfter(4, () -> {
                    assertTrue(helper, "and stays in it", sits.isPassenger());
                    walks.teleportTo(helper.getLevel(), there.x, there.y, there.z, 0f, 0f);
                    sits.teleportTo(helper.getLevel(), there.x, there.y, there.z, 0f, 0f);
                })
                .thenExecuteAfter(3, () -> {
                    for (ServerPlayer each : new ServerPlayer[] {walks, sits}) {
                        assertTrue(helper, "is where they were called", each.position().distanceTo(there) < 1);
                        assertTrue(helper, "and rides nothing", !each.isPassenger() && !wears(each));
                        assertEq(helper, "as they were", GameType.SURVIVAL, each.gameMode.getGameModeForPlayer());
                    }
                    assertEq(helper, "with the same thing in hand", 6, walks.getInventory().selected);
                    assertTrue(helper, "and nobody sails", bottle.voyage() == null);
                    done(helper, bottle, walks, sits);
                });
    }

    /** The bottle is saved with one sitting in it, too, and before the server stops everybody is put back where they were. */
    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void aServerThatStopsKeepsTheBottle(GameTestHelper helper) {
        BottleComponent bottle = bottle(helper, 10);
        ServerPlayer player = player(helper, bottle);
        Vec3 from = player.position();
        bottle.act(player, Action.ENTER, 0, 0f);
        ashore(bottle, player, 1f, 10.5f);
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    bottle.act(player, Action.BOARD, 0, 0f);
                    assertTrue(helper, "one rides it, and it is saved", player.isPassenger() && bottle.hostEntity().shouldBeSaved());
                    bottle.sendHome();
                    assertTrue(helper, "he is back where he was", player.position().distanceTo(from) < 0.1 && !wears(player));
                    done(helper, bottle, player);
                });
    }

    /** With four in it there is no room, and who sails in one bottle leaves it for the other. */
    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void nobodyIsInTwoBottles(GameTestHelper helper) {
        BottleComponent one = bottle(helper, 11);
        BottleComponent other = bottle(helper, 12);
        ServerPlayer player = player(helper, one);
        one.act(player, Action.ENTER, 0, 0f);
        player.setPos(other.place().origin());
        other.act(player, Action.ENTER, 0, 0f);
        assertTrue(helper, "out of the first", one.voyage() == null);
        assertEq(helper, "into the second", 1, other.chart().crew().size());
        assertTrue(helper, "with the kit on", wears(player));
        one.hostEntity().discard();
        done(helper, other, player);
    }

    // ---- a bottle and people in it

    /** The Old One is at the line of {@code who}, who sits in a boat. */
    private static void takes(Voyage voyage, int who) {
        voyage.fishers[who].tackle.become(Tackle.State.FAST);
        voyage.old.at.set(0f, -3f, 42f);
        voyage.old.who = who;
        voyage.old.boat = voyage.fishers[who].boat;
        voyage.old.phase = OldOne.Phase.DRAGS;
    }

    /** A bream is on the hook of {@code who}. */
    private static void bites(Voyage voyage, int who) {
        Fish fish = voyage.sea.fish.stream().filter(each -> each.kind == Kind.BREAM).findFirst().orElseThrow();
        fish.at.set(3f, -3f, 36f);
        voyage.hook(voyage.fishers[who], fish);
    }

    private static JsonObject read(String path) throws IOException {
        try (InputStream in = FishingGameTest.class.getResourceAsStream(path)) {
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static BottleComponent bottle(GameTestHelper helper, int number) {
        load(helper);
        StudioEntity host = new StudioEntity(ESEntities.STUDIO_ENTITY.get(), helper.getLevel());
        Vec3 corner = helper.absoluteVec(new Vec3(1, 0, 1));
        host.setPos(corner.x, corner.y + 500 + 60 * number, corner.z);
        host.setPrefabRef(FishingExample.BOTTLE);
        helper.getLevel().addFreshEntity(host);
        ESLevelRuntime.tick(host);
        BottleComponent bottle = ESEntityRuntime.find(host, BottleComponent.class);
        assertTrue(helper, "there is a bottle", bottle != null);
        return bottle;
    }

    private static ServerPlayer player(GameTestHelper helper, BottleComponent bottle) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        // what one wears is sent to every player near, whose mock connections take no attachments until told they do
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        Vec3 by = bottle.place().origin();
        player.setPos(by.x + 20, by.y + 2, by.z);
        return player;
    }

    private static void ashore(BottleComponent bottle, ServerPlayer player, float x, float z) {
        player.setPos(bottle.place().level(x, Bottle.DECK, z));
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void tell(BottleComponent bottle, ServerPlayer player, int stroke, int ahead, int turn, boolean reels, boolean gives, float yaw) {
        int keys = (ahead > 0 ? Hands.AHEAD : ahead < 0 ? Hands.BACK : 0) | (turn > 0 ? Hands.LEFT : turn < 0 ? Hands.RIGHT : 0)
                | (reels ? Hands.REELS : 0) | (gives ? Hands.GIVES : 0);
        bottle.hands(player, new Hands(bottle.hostEntity().getId(), stroke, keys, yaw, -0.05f));
    }

    private static boolean wears(ServerPlayer player) {
        return IESEntity.of(player).esMounts().stream().anyMatch(mount -> mount.prefab().equals(FishingExample.KIT));
    }

    private static void done(GameTestHelper helper, BottleComponent bottle, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.getServer().getPlayerList().remove(player);
        }
        if (bottle.hostEntity() != null) {
            bottle.hostEntity().discard();
        }
        helper.succeed();
    }
}
