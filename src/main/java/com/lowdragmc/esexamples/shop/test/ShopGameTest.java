package com.lowdragmc.esexamples.shop.test;

import static com.lowdragmc.esexamples.test.ExampleTests.assertEq;
import static com.lowdragmc.esexamples.test.ExampleTests.assertTrue;
import static com.lowdragmc.esexamples.test.ExampleTests.load;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESLevelRuntime;
import com.lowdragmc.entitystudio.runtime.entity.ESMount;
import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.entitystudio.runtime.entity.MountStates;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.shop.Deal;
import com.lowdragmc.esexamples.shop.Keeper;
import com.lowdragmc.esexamples.shop.KeeperBody.Gait;
import com.lowdragmc.esexamples.shop.ShopAct.Action;
import com.lowdragmc.esexamples.shop.ShopComponent;
import com.lowdragmc.esexamples.shop.ShopRoom;
import com.lowdragmc.esexamples.shop.Stock.Where;
import com.lowdragmc.esexamples.shop.rules.Errand;
import com.lowdragmc.esexamples.shop.rules.Good;
import com.lowdragmc.esexamples.shop.rules.Haggle.Answer;
import com.lowdragmc.esexamples.shop.rules.Haggle.Topic;
import com.lowdragmc.esexamples.shop.rules.Shopping;
import com.lowdragmc.esexamples.shop.rules.Title;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.payload.SyncAttachmentsPayload;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.joml.Vector3f;

/** What the shop's keeper does for its customers, and with its thieves. Each shop floats at a height of its own, away from all others. */
@GameTestHolder(ESExamples.MOD_ID)
public final class ShopGameTest {

    private static final Vector3f AT_COUNTER = new Vector3f(0.2f, ShopRoom.FLOOR, 0.2f);
    private static final Vector3f AT_JAM = new Vector3f(-3.0f, ShopRoom.FLOOR, 1.2f);
    private static final Vector3f BEHIND = new Vector3f(-4f, 0f, -11f);
    private static final Vector3f FAR = new Vector3f(-6f, 0f, -20f);

    private ShopGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 2400)
    @PrefixGameTestTemplate(false)
    public static void anErrandIsBoughtAtTheCounter(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 0);
        ServerPlayer player = customer(helper, shop, AT_COUNTER);
        shop.act(player, Action.ASK, Good.BREAD.ordinal());
        assertTrue(helper, "nothing is fetched for who has no errand", shop.stock().isOnShelf(Good.BREAD) && shop.deal() == null);
        begin(helper, shop, player, Errand.BREAKFAST);
        int[] sold = new int[1];
        helper.runAtTickTime(2300, () -> helper.fail("not bought in time: " + state(shop)));
        helper.onEachTick(() -> {
            Shopping shopping = shop.customer(player).shopping();
            if (shopping.state() == Shopping.State.WON) {
                assertEq(helper, "none was stolen", 0, shopping.stolen());
                assertTrue(helper, "it was cheaper than the list", shopping.paid() < Errand.BREAKFAST.listPrice());
                assertEq(helper, "the purse is what is left", Errand.BREAKFAST.purse() - shopping.paid(), shopping.purse());
                assertTrue(helper, "a star for the goods and one for being honest", shopping.stars() >= 2);
                assertTrue(helper, "it is known what one was called", shopping.title() == Title.SILVER_TONGUE || shopping.title() == Title.HONEST_SOUL);
                assertEq(helper, "the stars are kept", shopping.stars(), shop.customer(player).best(Errand.BREAKFAST));
                assertEq(helper, "three were sold", 3, sold[0]);
                shop.act(player, Action.DONE, 0);
                assertTrue(helper, "the next errand may begin", shop.customer(player).shopping() == null);
                done(helper, shop, player);
                return;
            }
            assertTrue(helper, "the errand goes on: " + shopping.state(), shopping.isRunning());
            Deal deal = shop.deal();
            if (deal == null) {
                Errand.BREAKFAST.list().stream().filter(shopping::wants).findFirst()
                        .filter(good -> shop.stock().isOnShelf(good) && shop.keeper().gait() == Gait.STAND)
                        .ifPresent(good -> shop.act(player, Action.ASK, good.ordinal()));
            } else if (!deal.isOver()) {
                assertEq(helper, "it is on the counter", Where.COUNTER, shop.stock().where(deal.good()));
                haggle(shop, player, deal);
                if (shop.deal().isOver()) {
                    sold[0]++;
                }
            }
        });
    }

    /** Shows it its flaw, says two kind words, and offers what the owl would take and a coin more each time. */
    private static void haggle(ShopComponent shop, ServerPlayer player, Deal deal) {
        int flaw = shop.stock().flaw(deal.good());
        if (flaw >= 0 && !deal.flawShown()) {
            shop.act(player, Action.POINT, flaw);
        } else if (deal.praised() == 0) {
            shop.act(player, Action.PRAISE, Topic.FEATHERS.ordinal());
        } else if (deal.answer() == Answer.UNMOVED && deal.praised() == 1 << Topic.FEATHERS.ordinal()) {
            shop.act(player, Action.PRAISE, Topic.SHOP.ordinal());
        } else if (!deal.firm()) {
            shop.act(player, Action.OFFER, Math.max(deal.least(), deal.offered() + 1));
        } else {
            shop.act(player, Action.ACCEPT, 0);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void whatIsTakenBehindItsBackIsStolen(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 1);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        takeUnseen(helper, shop, decoy, thief)
                .thenExecute(() -> {
                    assertTrue(helper, "it is under the arm", shop.stock().heldBy(thief.getId()) == Good.JAM);
                    assertTrue(helper, "and nobody has seen it", shop.keeper().hunted() < 0);
                    // in no time out and round the house
                    put(shop, thief, BEHIND);
                })
                .thenExecuteAfter(4, () -> {
                    assertTrue(helper, "not theirs so near to the shop", shop.customer(thief).shopping().wants(Good.JAM));
                    put(shop, thief, FAR);
                })
                .thenExecuteAfter(4, () -> {
                    Shopping shopping = shop.customer(thief).shopping();
                    assertTrue(helper, "far off it is", shopping.has(Good.JAM) && shopping.wasStolen(Good.JAM));
                    assertEq(helper, "for nothing", Errand.BREAKFAST.purse(), shopping.purse());
                    assertEq(helper, "it is gone from the shop", Where.GONE, shop.stock().where(Good.JAM));
                    done(helper, shop, decoy, thief);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void aThiefItSeesEndsInTheTrough(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 2);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        double[] highest = new double[1];
        takeUnseen(helper, shop, decoy, thief)
                // and they stay where they are, with it under the arm
                .thenWaitUntil(() -> assertEq(helper, "it is after them", thief.getId(), shop.keeper().hunted()))
                .thenExecute(() -> assertTrue(helper, "who was served has to wait", shop.deal() == null))
                .thenWaitUntil(() -> assertEq(helper, "it has them", thief.getId(), shop.keeper().carried()))
                .thenExecute(() -> {
                    assertTrue(helper, "they hang from it", thief.getVehicle() == shop.hostEntity());
                    thief.setShiftKeyDown(true);
                    thief.stopRiding();
                    assertTrue(helper, "and do not get away", thief.getVehicle() == shop.hostEntity());
                    assertEq(helper, "it has its jam again", Where.KEEPER, shop.stock().where(Good.JAM));
                })
                .thenWaitUntil(() -> {
                    highest[0] = Math.max(highest[0], shop.keeper().at().y);
                    assertTrue(helper, "it lets go", shop.keeper().carried() < 0);
                })
                .thenExecute(() -> {
                    assertTrue(helper, "it went up with them: " + highest[0], highest[0] > 5);
                    Vector3f at = shop.place().local(thief.position());
                    assertTrue(helper, "over the trough: " + at, Math.hypot(at.x - ShopRoom.TROUGH.x, at.z - ShopRoom.TROUGH.z) < 1.2);
                    assertTrue(helper, "they are free", !thief.isPassenger());
                })
                .thenWaitUntil(() -> assertEq(helper, "a strike", 1, shop.customer(thief).shopping().strikes()))
                .thenExecute(() -> assertEq(
                        helper, "and a fine", Errand.BREAKFAST.purse() - Shopping.FINE, shop.customer(thief).shopping().purse()))
                .thenWaitUntil(() -> assertTrue(helper, "the jam is on its shelf again", shop.stock().isOnShelf(Good.JAM)))
                .thenWaitUntil(() -> assertTrue(helper, "it is home: " + shop.keeper().at(), shop.keeper().at().distance(ShopRoom.HOME) < 0.1f))
                .thenExecute(() -> done(helper, shop, decoy, thief));
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void whoDodgesItThreeTimesKeepsTheGood(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 3);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        int[] dodged = new int[1];
        Keeper.Dive[] was = {Keeper.Dive.NONE};
        takeUnseen(helper, shop, decoy, thief)
                .thenWaitUntil(() -> assertEq(helper, "it is after them", thief.getId(), shop.keeper().hunted()))
                .thenExecute(() -> put(shop, thief, new Vector3f(0f, 0f, 11f)))
                .thenWaitUntil(() -> {
                    Keeper.Dive now = shop.keeper().dive();
                    if (now == Keeper.Dive.COMES && was[0] != now) {
                        // a leap to one side as it comes
                        dodged[0]++;
                        Vector3f at = shop.place().local(thief.position());
                        put(shop, thief, new Vector3f(at.x > 0 ? at.x - 4f : at.x + 4f, 0f, at.z));
                    }
                    was[0] = now;
                    assertTrue(helper, "it goes home", shop.keeper().hunted() < 0);
                })
                .thenExecute(() -> {
                    assertEq(helper, "it came three times", 3, dodged[0]);
                    Shopping shopping = shop.customer(thief).shopping();
                    assertTrue(helper, "the jam is theirs", shopping.wasStolen(Good.JAM));
                    assertEq(helper, "without a strike", 0, shopping.strikes());
                    done(helper, shop, decoy, thief);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    @PrefixGameTestTemplate(false)
    public static void aHandOnTheGoodsBeforeItsEyesIsLetGo(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 4);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, thief, Errand.BREAKFAST);
        thief.setShiftKeyDown(true);
        helper.startSequence()
                .thenWaitUntil(() -> assertEq(helper, "it looks at them", thief.getId(), shop.keeper().lookAt()))
                .thenExecuteAfter(10, () -> shop.act(thief, Action.REACH, Good.JAM.ordinal()))
                .thenWaitUntil(() -> assertTrue(helper, "it sees the hand", shop.customer(thief).suspected() > 0.3f))
                .thenWaitUntil(() -> assertTrue(helper, "and it is taken off", shop.customer(thief).reaching() == null))
                .thenExecute(() -> {
                    assertTrue(helper, "nothing is stolen", shop.stock().isOnShelf(Good.JAM));
                    assertTrue(helper, "nobody is hunted for that", shop.keeper().hunted() < 0);
                    assertEq(helper, "nor struck off", 0, shop.customer(thief).shopping().strikes());
                    done(helper, shop, thief);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoIsNotThereAsksForNothing(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 5);
        ServerPlayer player = customer(helper, shop, new Vector3f(0f, 0f, 12f));
        shop.act(player, Action.BEGIN, Errand.BREAKFAST.ordinal());
        assertTrue(helper, "no errand from outside", shop.customer(player).shopping() == null);
        put(shop, player, AT_COUNTER);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    shop.act(player, Action.BEGIN, 17);
                    assertTrue(helper, "none that there is not", shop.customer(player).shopping() == null);
                    begin(helper, shop, player, Errand.BREAKFAST);
                    shop.act(player, Action.OFFER, 3);
                    shop.act(player, Action.ACCEPT, 0);
                    shop.act(player, Action.ASK, 99);
                    shop.act(player, Action.REACH, Good.BREAD.ordinal());
                    assertTrue(helper, "a hand reaches no further than an arm", shop.customer(player).reaching() == null);
                    assertEq(helper, "nothing is paid for nothing", Errand.BREAKFAST.purse(), shop.customer(player).shopping().purse());
                    assertTrue(helper, "one wears the list", wornBy(player) != null);
                    shop.act(player, Action.GIVE_UP, 0);
                    assertEq(helper, "given up", Shopping.State.GIVEN_UP, shop.customer(player).shopping().state());
                    shop.act(player, Action.DONE, 0);
                    put(shop, player, new Vector3f(0f, 0f, 45f));
                })
                .thenExecuteAfter(5, () -> {
                    assertTrue(helper, "and not far from the shop", wornBy(player) == null);
                    done(helper, shop, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 800)
    @PrefixGameTestTemplate(false)
    public static void anErrandIsStillThereAfterTheShopWasUnloaded(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 6);
        ServerPlayer player = customer(helper, shop, AT_COUNTER);
        begin(helper, shop, player, Errand.BREAKFAST);
        shop.act(player, Action.ASK, Good.CHEESE.ordinal());
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "the cheese is on the counter: " + state(shop), shop.deal() != null))
                .thenExecute(() -> shop.act(player, Action.ACCEPT, 0))
                .thenWaitUntil(() -> assertTrue(helper, "it is theirs", shop.customer(player).shopping().has(Good.CHEESE)))
                .thenExecute(() -> {
                    int purse = shop.customer(player).shopping().purse();
                    ShopComponent loaded = reloaded(helper, shop);
                    Shopping shopping = loaded.customer(player) == null ? null : loaded.customer(player).shopping();
                    assertTrue(helper, "the errand goes on", shopping != null && shopping.isRunning() && shopping.errand() == Errand.BREAKFAST);
                    assertTrue(helper, "with what was bought", shopping.has(Good.CHEESE) && !shopping.has(Good.JAM));
                    assertEq(helper, "and paid", purse, shopping.purse());
                    assertEq(helper, "the cheese is out of the shop", Where.GONE, loaded.stock().where(Good.CHEESE));
                    done(helper, loaded, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void nothingIsLostWhenTheShopIsUnloadedInTheMiddle(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 7);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        takeUnseen(helper, shop, decoy, thief)
                .thenWaitUntil(() -> assertEq(helper, "it has the astrolabe", Where.KEEPER, shop.stock().where(Good.ASTROLABE)))
                .thenExecute(() -> {
                    assertEq(helper, "and the thief the jam", Where.THIEF, shop.stock().where(Good.JAM));
                    ShopComponent loaded = reloaded(helper, shop);
                    assertTrue(helper, "what it had is on its shelf", loaded.stock().isOnShelf(Good.ASTROLABE));
                    assertTrue(helper, "what the thief had, too", loaded.stock().isOnShelf(Good.JAM));
                    assertTrue(helper, "the errands go on", loaded.customer(decoy).isOnErrand() && loaded.customer(thief).isOnErrand());
                    done(helper, loaded, decoy, thief);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void whoLeavesInItsTalonsLeavesTheShopBehind(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 8);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        Entity house = shop.hostEntity();
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        takeUnseen(helper, shop, decoy, thief)
                .thenWaitUntil(() -> assertEq(helper, "it has them", thief.getId(), shop.keeper().carried()))
                .thenExecute(() -> {
                    thief.getServer().getPlayerList().remove(thief);
                    assertTrue(helper, "the shop does not go with them", !house.isRemoved() && house.shouldBeSaved());
                    assertTrue(helper, "it carries nobody", shop.keeper().carried() < 0);
                    assertEq(helper, "they were caught all the same", 1, shop.customer(thief).shopping().strikes());
                })
                .thenWaitUntil(() -> assertTrue(helper, "the jam is on its shelf again", shop.stock().isOnShelf(Good.JAM)))
                .thenExecute(() -> done(helper, shop, decoy));
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void whoIsCalledAwayOutOfItsTalonsIsGone(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 9);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        takeUnseen(helper, shop, decoy, thief)
                .thenWaitUntil(() -> assertEq(helper, "it has them", thief.getId(), shop.keeper().carried()))
                .thenExecute(() -> {
                    thief.setShiftKeyDown(false);
                    Vec3 to = shop.place().world(FAR);
                    thief.teleportTo(helper.getLevel(), to.x, to.y, to.z, 0f, 0f);
                })
                .thenExecuteAfter(4, () -> {
                    assertTrue(helper, "they do not hang from it", !thief.isPassenger());
                    Vector3f at = shop.place().local(thief.position());
                    assertTrue(helper, "they are where they were called: " + at, at.distance(FAR) < 1f);
                    assertTrue(helper, "it carries nobody", shop.keeper().carried() < 0);
                    assertEq(helper, "they were caught all the same", 1, shop.customer(thief).shopping().strikes());
                })
                .thenWaitUntil(() -> assertTrue(helper, "the jam is on its shelf again", shop.stock().isOnShelf(Good.JAM)))
                .thenExecute(() -> done(helper, shop, decoy, thief));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoWasSavedInItsTalonsIsPutBeforeTheDoor(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 10);
        ServerPlayer player = customer(helper, shop, AT_COUNTER);
        // as Minecraft puts one back onto what one was saved on
        assertTrue(helper, "they sit in the shop", player.startRiding(shop.hostEntity(), true));
        helper.startSequence()
                .thenExecuteAfter(4, () -> {
                    assertTrue(helper, "they are off", !player.isPassenger());
                    Vector3f at = shop.place().local(player.position());
                    assertTrue(helper, "before the door: " + at, at.distance(ShopRoom.BEFORE_DOOR) < 0.5f);
                    done(helper, shop, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 1600)
    @PrefixGameTestTemplate(false)
    public static void whatAHuntLeftOnTheCounterIsPutAway(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 11);
        ServerPlayer decoy = customer(helper, shop, AT_COUNTER);
        ServerPlayer thief = customer(helper, shop, AT_JAM);
        begin(helper, shop, decoy, Errand.FESTIVAL);
        begin(helper, shop, thief, Errand.BREAKFAST);
        takeUnseen(helper, shop, decoy, thief)
                .thenWaitUntil(() -> assertEq(helper, "it is after them", thief.getId(), shop.keeper().hunted()))
                .thenExecute(() -> {
                    assertEq(helper, "it has let go of the astrolabe", Where.COUNTER, shop.stock().where(Good.ASTROLABE));
                    shop.act(thief, Action.PUT_BACK, 0);
                    assertTrue(helper, "the jam is given back", shop.stock().isOnShelf(Good.JAM));
                })
                .thenWaitUntil(() -> assertTrue(helper, "the astrolabe is put away: " + state(shop), shop.stock().isOnShelf(Good.ASTROLABE)))
                .thenExecute(() -> shop.act(decoy, Action.ASK, Good.ASTROLABE.ordinal()))
                .thenWaitUntil(() -> assertTrue(
                        helper, "and can be asked for again: " + state(shop), shop.deal() != null && shop.deal().good() == Good.ASTROLABE))
                .thenExecute(() -> done(helper, shop, decoy, thief));
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    @PrefixGameTestTemplate(false)
    public static void whatIsSoldIsPaidForBeforeTheNextIsFetched(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 12);
        ServerPlayer player = customer(helper, shop, AT_COUNTER);
        begin(helper, shop, player, Errand.BREAKFAST);
        shop.act(player, Action.ASK, Good.CHEESE.ordinal());
        helper.startSequence()
                .thenWaitUntil(() -> assertTrue(helper, "the cheese is on the counter: " + state(shop), shop.deal() != null))
                .thenExecute(() -> {
                    shop.act(player, Action.ACCEPT, 0);
                    shop.act(player, Action.ASK, Good.JAM.ordinal());
                })
                .thenWaitUntil(() -> assertTrue(
                        helper, "the jam is on the counter: " + state(shop), shop.deal() != null && shop.deal().good() == Good.JAM))
                .thenExecute(() -> {
                    Shopping shopping = shop.customer(player).shopping();
                    assertTrue(helper, "the cheese is theirs", shopping.has(Good.CHEESE));
                    assertTrue(helper, "and paid for", shopping.paid() > 0);
                    done(helper, shop, player);
                });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    @PrefixGameTestTemplate(false)
    public static void whoComesBackWearsTheListAgain(GameTestHelper helper) {
        ShopComponent shop = shop(helper, 13);
        ServerPlayer player = customer(helper, shop, AT_COUNTER);
        begin(helper, shop, player, Errand.BREAKFAST);
        helper.startSequence()
                .thenExecuteAfter(4, () -> {
                    assertTrue(helper, "one wears the list", wornBy(player) != null);
                    // as it is taken off who logs in
                    IESEntity.of(player).removeESMount(wornBy(player).id());
                    assertTrue(helper, "it is off", wornBy(player) == null);
                })
                .thenExecuteAfter(4, () -> {
                    assertTrue(helper, "and on again", wornBy(player) != null);
                    done(helper, shop, player);
                });
    }

    // ---- a shop and people in it

    /** The shop's list as {@code player} wears it, or null. */
    private static ESMount wornBy(ServerPlayer player) {
        return IESEntity.of(player).esMounts().stream().filter(mount -> mount.prefab().equals(ShopRoom.CUSTOMER)).findFirst().orElse(null);
    }

    /** The shop saved, gone, and loaded again. */
    private static ShopComponent reloaded(GameTestHelper helper, ShopComponent shop) {
        CompoundTag saved = new CompoundTag();
        assertTrue(helper, "it is saved", shop.hostEntity().save(saved));
        shop.hostEntity().discard();
        Entity again = EntityType.create(saved, helper.getLevel()).orElseThrow();
        helper.getLevel().addFreshEntity(again);
        ESLevelRuntime.tick(again);
        MountStates.applyPending(again);
        return ESEntityRuntime.find(again, ShopComponent.class);
    }

    /** One before the counter asks for something, and while it is taken from its shelf another takes the jam. */
    private static GameTestSequence takeUnseen(
            GameTestHelper helper, ShopComponent shop, ServerPlayer decoy, ServerPlayer thief) {
        thief.setShiftKeyDown(true);
        return helper.startSequence()
                .thenExecuteAfter(4, () -> shop.act(decoy, Action.ASK, Good.ASTROLABE.ordinal()))
                .thenWaitUntil(() -> assertEq(helper, "it reaches for the top shelf", "take_high", shop.keeper().clip()))
                .thenExecute(() -> {
                    shop.act(thief, Action.REACH, Good.JAM.ordinal());
                    assertEq(helper, "a hand is on the jam", Good.JAM, shop.customer(thief).reaching());
                })
                .thenExecuteAfter(ShopComponent.REACH_TICKS + 1, () -> assertEq(
                        helper, "it is taken", thief.getId(), shop.stock().holder(Good.JAM)));
    }

    /** What a customer wears is sent to every player near, whose mock connections take no attachments until told they do. */
    private static void takeAttachments(GameTestHelper helper) {
        for (ServerPlayer each : helper.getLevel().getServer().getPlayerList().getPlayers()) {
            ChannelAttributes.getOrCreateCommonChannels(each.connection.getConnection(), ConnectionProtocol.PLAY)
                    .add(SyncAttachmentsPayload.TYPE.id());
        }
    }

    private static ShopComponent shop(GameTestHelper helper, int number) {
        // the tests beside this one bring players of their own at any time
        helper.onEachTick(() -> takeAttachments(helper));
        load(helper);
        StudioEntity house = new StudioEntity(ESEntities.STUDIO_ENTITY.get(), helper.getLevel());
        Vec3 corner = helper.absoluteVec(new Vec3(1, 0, 1));
        house.setPos(corner.x, corner.y + 60 + 80 * number, corner.z);
        house.setPrefabRef(ShopRoom.SHOP);
        helper.getLevel().addFreshEntity(house);
        ESLevelRuntime.tick(house);
        ShopComponent shop = ESEntityRuntime.find(house, ShopComponent.class);
        assertTrue(helper, "the shop has a keeper", shop != null);
        return shop;
    }

    private static ServerPlayer customer(GameTestHelper helper, ShopComponent shop, Vector3f at) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        takeAttachments(helper);
        player.setNoGravity(true);
        put(shop, player, at);
        // it gets to know them as it does everybody who asks for something
        shop.act(player, Action.LEAVE, 0);
        return player;
    }

    private static String state(ShopComponent shop) {
        Keeper keeper = shop.keeper();
        return keeper.gait() + " " + keeper.clip() + " at " + keeper.at() + ", tick " + shop.hostEntity().tickCount + ", " + shop.deal();
    }

    private static void put(ShopComponent shop, ServerPlayer player, Vector3f at) {
        Vec3 to = shop.place().world(at);
        player.setPos(to);
        player.setDeltaMovement(Vec3.ZERO);
    }

    private static void begin(GameTestHelper helper, ShopComponent shop, ServerPlayer player, Errand errand) {
        shop.act(player, Action.BEGIN, errand.ordinal());
        assertTrue(helper, "an errand begins", shop.customer(player).isOnErrand());
    }

    private static void done(GameTestHelper helper, ShopComponent shop, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            player.getServer().getPlayerList().remove(player);
        }
        shop.hostEntity().discard();
        helper.succeed();
    }
}
