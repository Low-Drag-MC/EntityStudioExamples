package com.lowdragmc.esexamples.ai_playground.shop.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.shop.ShopAct;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import java.util.Arrays;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Two customers in one shop of a dedicated server, each on an errand of their own. A keeps the owl busy and B takes the jam
 * behind its back; both see where the goods are, whom it is after and whom it carries, and only B pays for it. Then B quits in
 * the owl's talons and comes back, and comes late once more as it has A: what went on before is seen and not heard.
 */
@LDLRegister(
        name = "es_examples_mp_shop",
        group = "es_examples",
        registry = MPScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class ShopMpScenario implements MPScenario {

    private static final String BUYER = "A";
    private static final String THIEF = "B";
    /** The shop's middle, on the flat world's grass, which tops out at -61. */
    private static final Vec3 MIDDLE = new Vec3(40.5, -60, 40.5);
    /** Further off than a shop is shown. */
    private static final int FAR = 400;
    private static final Vector3f AT_COUNTER = new Vector3f(0.2f, ShopRoom.FLOOR, 0.2f);
    private static final Vector3f AT_JAM = new Vector3f(-3.0f, ShopRoom.FLOOR, 1.2f);
    private static final String LEFT = "shop.left";

    @Nullable
    private volatile StudioEntity house;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(BUYER, THIEF).tags("es_examples", "shop").scenarioTimeoutMs(480_000);
    }

    @Override
    public void define(MPScenarioBuilder s) {
        s.server("a shop, and both in it", sc -> {
            ServerLevel level = sc.server().overworld();
            StudioEntity made = ESEntities.STUDIO_ENTITY.get().create(level);
            sc.check("a studio entity", made != null);
            made.moveTo(MIDDLE.x, MIDDLE.y, MIDDLE.z, 0f, 0f);
            level.addFreshEntity(made);
            made.setPrefabRef(ShopRoom.SHOP);
            house = made;
            for (ServerPlayer player : sc.players()) {
                player.setGameMode(GameType.SURVIVAL);
                player.teleportTo(level, MIDDLE.x, MIDDLE.y + 1, MIDDLE.z + 14, 180f, 0f);
            }
        });
        s.serverWaitUntil("it has its keeper", sc -> shop() != null);
        s.allClients("the shop is shown", b -> b.timeoutMs(20_000).waitUntil("a stage", ctx -> ShopMpClient.shop() != null));
        s.server("step in", sc -> {
            put(sc.player(BUYER), AT_COUNTER);
            put(sc.player(THIEF), new Vector3f(-1.6f, ShopRoom.FLOOR, 1.0f));
        });
        s.serverSettle(5);
        s.allClients("each begins an errand", b -> ShopMpClient.begin(b));

        // one buys, and the other can neither pay for it nor speak of it
        s.client(BUYER, "ask for the bread", b -> b.step("ask", ctx -> ShopMpClient.ask(ShopAct.Action.ASK, Good.BREAD.ordinal())));
        s.allClients("both see it on the counter", b -> b.timeoutMs(25_000).waitUntil(
                "there", ctx -> ShopMpClient.shop().stock().where(Good.BREAD) == Where.COUNTER && ShopMpClient.shop().deal() != null));
        s.client(THIEF, "pay for it", b -> b.step("ask", ctx -> ShopMpClient.ask(ShopAct.Action.ACCEPT, 0)));
        s.serverSettle(10);
        s.server("it is not theirs to pay", sc -> sc.check("still on the counter", shop().stock().where(Good.BREAD) == Where.COUNTER));
        s.client(BUYER, "pay for it", b -> b.step("ask", ctx -> ShopMpClient.ask(ShopAct.Action.ACCEPT, 0))
                .waitUntil("bought", ctx -> ShopMpClient.shopping(ctx).has(Good.BREAD)));
        s.client(THIEF, "it is gone here too", b -> b.waitUntil("gone", ctx -> ShopMpClient.shop().stock().where(Good.BREAD) == Where.GONE)
                .check("but not theirs", ctx -> !ShopMpClient.shopping(ctx).has(Good.BREAD)));

        // one asks for something high up, the other has a hand on the jam
        takesTheJam(s, THIEF);
        s.client(BUYER, "sees who has it", b -> b.waitUntil(
                "under the other's arm", ctx -> ShopMpClient.shop().stock().where(Good.JAM) == Where.THIEF
                        && ShopMpClient.shop().stock().holder(Good.JAM) != ShopMpClient.self(ctx)));
        s.client(THIEF, "is caught", b -> b.timeoutMs(40_000).waitUntil(
                "carried off", ctx -> ShopMpClient.shop().keeper().carried() == ShopMpClient.self(ctx)));
        s.client(BUYER, "sees them carried off", b -> b.waitUntil("the other", ctx -> ShopMpClient.shop().keeper().carried() >= 0
                && ShopMpClient.shop().keeper().carried() != ShopMpClient.self(ctx)));
        s.client(THIEF, "is wet and poorer", b -> b.timeoutMs(20_000).waitUntil("a strike", ctx -> ShopMpClient.shopping(ctx).strikes() == 1)
                .check("without the jam", ctx -> !ShopMpClient.shopping(ctx).has(Good.JAM)));
        s.client(BUYER, "is not", b -> b.check("no strike", ctx -> ShopMpClient.shopping(ctx).strikes() == 0));
        s.allClients("the jam is on its shelf again for both", b -> b.timeoutMs(30_000).waitUntil(
                "there", ctx -> ShopMpClient.shop().stock().isOnShelf(Good.JAM)));

        quitsInItsTalons(s);
        comesLate(s);

        s.server("take the shop away", sc -> house.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no stage", ctx -> ShopMpClient.shop() == null));
        s.teardownClient(THIEF, "as before", b -> ShopMpClient.tidy(b));
        s.teardownServer("take the shop away", sc -> {
            if (house != null) {
                house.discard();
            }
        });
    }

    /** While the owl gets something high up for A, {@code thief} has a hand on the jam. */
    private void takesTheJam(MPScenarioBuilder s, String thief) {
        s.server("before the jam", sc -> put(sc.player(thief), AT_JAM));
        s.client(thief, "on tiptoe", b -> b.step("sneak", ctx -> ShopMpClient.sneak(ctx, true)));
        minds(s);
        s.client(BUYER, "ask for the crystal", b -> b.step("ask", ctx -> ShopMpClient.ask(ShopAct.Action.ASK, Good.CRYSTAL.ordinal())));
        s.client(thief, "take the jam meanwhile", b -> b.timeoutMs(25_000).waitUntil(
                        "it reaches up", ctx -> "take_high".equals(ShopMpClient.shop().keeper().clip()))
                .step("a hand on it", ctx -> ShopMpClient.ask(ShopAct.Action.REACH, Good.JAM.ordinal()))
                .waitUntil("under the arm", ctx -> ShopMpClient.shop().stock().heldBy(ShopMpClient.self(ctx)) == Good.JAM)
                .step("upright", ctx -> ShopMpClient.sneak(ctx, false)));
    }

    /** B leaves the game in the air. The shop stays, and B comes back to one where a good is missing and another on the counter. */
    private void quitsInItsTalons(MPScenarioBuilder s) {
        takesTheJam(s, THIEF);
        s.server("remember them", sc -> sc.put(LEFT, sc.player(THIEF)));
        s.client(THIEF, "quits in the air", b -> {
            b.timeoutMs(40_000).waitUntil("carried up", ctx -> ShopMpClient.shop().keeper().carried() == ShopMpClient.self(ctx)
                    && ShopMpClient.shop().keeper().at().y > 4.5f);
            ShopMpClient.leave(b);
        });
        s.serverWaitUntil("B is gone", sc -> sc.players().size() == 1);
        s.server("the shop is not", sc -> {
            sc.check("it is there, and would be saved", !house.isRemoved() && house.shouldBeSaved());
            sc.check("the owl carries nobody", shop().keeper().carried() < 0);
            sc.check("they were caught all the same", shop().customer(sc.<ServerPlayer>get(LEFT)).shopping().strikes() == 2);
        });
        s.client(BUYER, "the jam is on its shelf again", b -> b.timeoutMs(30_000).waitUntil(
                "there", ctx -> ShopMpClient.shop() != null && ShopMpClient.shop().stock().isOnShelf(Good.JAM)));

        minds(s);
        s.server("A at the counter", sc -> put(sc.player(BUYER), AT_COUNTER));
        s.serverSettle(5);
        s.client(BUYER, "rings, buys the cheese and asks for the jam", b -> {
            // with a full purse
            ShopMpClient.giveUp(b);
            ShopMpClient.begin(b);
            b.step("ring", ctx -> ShopMpClient.ask(ShopAct.Action.RING, 0));
            ShopMpClient.askFor(b, Good.CHEESE);
            b.step("pay", ctx -> ShopMpClient.ask(ShopAct.Action.ACCEPT, 0))
                    .waitUntil("bought", ctx -> ShopMpClient.shopping(ctx).has(Good.CHEESE));
            ShopMpClient.askFor(b, Good.JAM);
        });
        s.client(THIEF, "comes back", b -> {
            b.step("listen", ShopMpClient::listen);
            ShopMpClient.comeBack(b);
            b.timeoutMs(30_000).waitUntil("the shop is shown", ctx -> ShopMpClient.shop() != null);
            ShopMpClient.hearsNothingOld(b);
            b.check("the cheese is missing", ctx -> ShopMpClient.shop().stock().where(Good.CHEESE) == Where.GONE);
            b.check("the jam is on the counter", ctx -> ShopMpClient.shop().stock().where(Good.JAM) == Where.COUNTER);
            b.check("they sit on nothing and are in no wall", ctx -> !ctx.requirePlayer().isPassenger() && !ctx.requirePlayer().isInWall());
            b.check("struck off twice", ctx -> ShopMpClient.shopping(ctx).strikes() == 2);
            b.waitUntil("the list is on their screen", ShopMpClient::wearsTheList);
            b.step("show it", ctx -> ctx.mc().options.hideGui = false).waitMs(800).screenshot("back_after_quitting");
        });
        s.server("into the door", sc -> put(sc.player(THIEF), new Vector3f(0f, ShopRoom.FLOOR, 6.8f)));
        s.client(THIEF, "looks in", b -> b.waitMs(800).screenshot("late_at_the_counter"));
        s.client(BUYER, "rings again", b -> b.step("ring", ctx -> ShopMpClient.ask(ShopAct.Action.RING, 0)));
        s.client(THIEF, "hears that", b -> b.waitUntil("the bell", ctx -> ShopMpClient.hears("counter_bell")));
    }

    /** B comes from far off as the owl has A in its talons. */
    private void comesLate(MPScenarioBuilder s) {
        s.client(BUYER, "leaves the jam", b -> ShopMpClient.giveUp(b));
        s.server("B far off", sc -> sc.player(THIEF).teleportTo(
                sc.server().overworld(), MIDDLE.x + FAR, MIDDLE.y, MIDDLE.z, 180f, 0f));
        s.client(THIEF, "sees no shop", b -> b.timeoutMs(20_000).waitUntil("no stage", ctx -> ShopMpClient.shop() == null)
                .step("listen", ShopMpClient::listen));
        // before that the owl would go on haggling over the jam
        minds(s);
        s.client(BUYER, "begins once more", b -> ShopMpClient.begin(b));
        takesTheJam(s, BUYER);
        s.timeoutMs(40_000).serverWaitUntil("it has A", sc -> shop().keeper().carried() == sc.player(BUYER).getId());
        s.server("B before the shop", sc -> {
            Vec3 to = shop().place().world(new Vector3f(1.5f, 0f, 18f));
            // with an eye on what is over the trough
            sc.player(THIEF).teleportTo(sc.server().overworld(), to.x, to.y, to.z, 180f, -15f);
        });
        s.client(THIEF, "sees them in the air", b -> {
            b.timeoutMs(20_000).waitUntil("the shop is shown", ctx -> ShopMpClient.shop() != null);
            b.check("the owl has the other", ctx -> ShopMpClient.shop().keeper().carried() >= 0
                    && ShopMpClient.shop().keeper().carried() != ShopMpClient.self(ctx));
            ShopMpClient.hearsNothingOld(b);
            // out by the door first, then up and over the trough
            b.waitMs(1200).screenshot("late_out_of_the_door").waitMs(1200).screenshot("late_in_the_air");
        });
        s.client(BUYER, "is wet and poorer", b -> b.timeoutMs(20_000).waitUntil(
                "a strike", ctx -> ShopMpClient.shopping(ctx).strikes() == 1));
    }

    /** Waits until the owl is at its place, and no good is in anybody's hands. */
    private void minds(MPScenarioBuilder s) {
        s.timeoutMs(60_000).serverWaitUntil("the owl minds its shop", sc -> shop().deal() == null
                && shop().keeper().at().distance(ShopRoom.HOME) < 0.1f
                && Arrays.stream(Good.values()).allMatch(good -> shop().stock().isOnShelf(good) || shop().stock().where(good) == Where.GONE));
    }

    private void put(ServerPlayer player, Vector3f at) {
        Vec3 to = shop().place().world(at);
        player.teleportTo(player.serverLevel(), to.x, to.y, to.z, 180f, 0f);
    }

    @Nullable
    private ShopComponent shop() {
        StudioEntity made = house;
        return made == null ? null : ESEntityRuntime.find(made, ShopComponent.class);
    }
}
