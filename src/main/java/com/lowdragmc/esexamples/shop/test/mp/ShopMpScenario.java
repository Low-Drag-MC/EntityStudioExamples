package com.lowdragmc.esexamples.shop.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.shop.ShopAct;
import com.lowdragmc.esexamples.shop.ShopComponent;
import com.lowdragmc.esexamples.shop.ShopRoom;
import com.lowdragmc.esexamples.shop.Stock.Where;
import com.lowdragmc.esexamples.shop.rules.Errand;
import com.lowdragmc.esexamples.shop.rules.Good;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenario;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.mp.MPScenarioOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Two customers in one shop of a dedicated server, each on an errand of their own. A keeps the owl busy and B takes the jam
 * behind its back; both see where the goods are, whom it is after and whom it carries, and only B pays for it.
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

    @Nullable
    private volatile StudioEntity house;

    @Override
    public void configure(MPScenarioOptions options) {
        options.clients(BUYER, THIEF).tags("es_examples", "shop").scenarioTimeoutMs(240_000);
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
            put(sc.player(BUYER), new Vector3f(0.2f, ShopRoom.FLOOR, 0.2f));
            put(sc.player(THIEF), new Vector3f(-1.6f, ShopRoom.FLOOR, 1.0f));
        });
        s.serverSettle(5);
        s.allClients("each begins an errand", b -> b.step("ask", ctx -> ShopMpClient.ask(ShopAct.Action.BEGIN, Errand.BREAKFAST.ordinal()))
                .waitUntil("begun", ctx -> ShopMpClient.shopping(ctx) != null && ShopMpClient.shopping(ctx).isRunning()));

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
        s.server("before the jam", sc -> put(sc.player(THIEF), new Vector3f(-3.0f, ShopRoom.FLOOR, 1.2f)));
        s.client(THIEF, "on tiptoe", b -> b.step("sneak", ctx -> ShopMpClient.sneak(ctx, true)));
        s.serverWaitUntil("the owl minds its shop", sc -> shop().deal() == null && shop().keeper().at().distance(ShopRoom.HOME) < 0.1f);
        s.client(BUYER, "ask for the crystal", b -> b.step("ask", ctx -> ShopMpClient.ask(ShopAct.Action.ASK, Good.CRYSTAL.ordinal())));
        s.client(THIEF, "take the jam meanwhile", b -> b.timeoutMs(25_000).waitUntil(
                        "it reaches up", ctx -> "take_high".equals(ShopMpClient.shop().keeper().clip()))
                .step("a hand on it", ctx -> ShopMpClient.ask(ShopAct.Action.REACH, Good.JAM.ordinal()))
                .waitUntil("under the arm", ctx -> ShopMpClient.shop().stock().heldBy(ShopMpClient.self(ctx)) == Good.JAM)
                .step("upright", ctx -> ShopMpClient.sneak(ctx, false)));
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

        s.server("take the shop away", sc -> house.discard());
        s.allClients("nothing of it is left", b -> b.waitUntil("no stage", ctx -> ShopMpClient.shop() == null));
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
