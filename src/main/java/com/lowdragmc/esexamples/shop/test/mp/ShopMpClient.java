package com.lowdragmc.esexamples.shop.test.mp;

import com.lowdragmc.esexamples.shop.Customer;
import com.lowdragmc.esexamples.shop.ShopAct;
import com.lowdragmc.esexamples.shop.ShopComponent;
import com.lowdragmc.esexamples.shop.client.ShopStage;
import com.lowdragmc.esexamples.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The client's half of {@link ShopMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class ShopMpClient {

    private ShopMpClient() {}

    @Nullable
    static ShopComponent shop() {
        return ShopStage.shown().isEmpty() ? null : ShopStage.shown().getFirst().shop();
    }

    static void ask(ShopAct.Action action, int number) {
        PacketDistributor.sendToServer(new ShopAct(shop().hostEntity().getId(), action, number));
    }

    /** What this client knows of its own errand. */
    @Nullable
    static Shopping shopping(TestContext ctx) {
        Customer me = shop() == null ? null : shop().customer(ctx.requirePlayer());
        return me == null ? null : me.shopping();
    }

    static int self(TestContext ctx) {
        return ctx.requirePlayer().getId();
    }

    static void sneak(TestContext ctx, boolean on) {
        ctx.mc().options.keyShift.setDown(on);
    }
}
