package com.lowdragmc.esexamples.ai_playground.shop.test.mp;

import com.lowdragmc.entitystudio.runtime.entity.IESEntity;
import com.lowdragmc.esexamples.ai_playground.shop.Customer;
import com.lowdragmc.esexamples.ai_playground.shop.ShopAct;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopExample;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.client.ShopStage;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Errand;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** The client's half of {@link ShopMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class ShopMpClient {

    /** What is heard of a shop in which nothing happens: its loops, and the owl on its way. */
    private static final Set<String> GOES_ON = Set.of("ambience", "music_shop", "music_chase", "wing_flap", "talon_step");

    /** The shop's sounds since {@link #listen}. */
    private static final List<String> HEARD = new ArrayList<>();
    private static final Consumer<PlaySoundEvent> EAR = event -> {
        ResourceLocation sound = event.getOriginalSound().getLocation();
        if (sound.getNamespace().equals(ShopExample.NS)) {
            HEARD.add(sound.getPath());
        }
    };

    /** The server they have left. */
    @Nullable
    private static ServerData left;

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

    // ---- away and back

    static void leave(ScenarioBuilder b) {
        b.step("leave", ctx -> {
            Minecraft mc = ctx.mc();
            left = mc.getCurrentServer();
            // not in the middle of a frame, where a step is
            mc.tell(() -> {
                mc.level.disconnect();
                mc.disconnect(new TitleScreen());
            });
        });
        b.timeoutMs(20_000).waitUntil("out of the world, and of the shop", ctx -> ctx.level() == null && shop() == null);
    }

    static void comeBack(ScenarioBuilder b) {
        b.step("connect", ShopMpClient::connect);
        b.timeoutMs(60_000).waitUntil("in the world", ctx -> ctx.player() != null && ctx.level() != null && ctx.mc().screen == null);
    }

    private static void connect(TestContext ctx) {
        ctx.mc().tell(() -> ConnectScreen.startConnecting(
                new TitleScreen(), ctx.mc(), ServerAddress.parseString(left.ip), left, false, null));
    }

    /** When it broke off while they were away they come back, for the scenarios after this one. */
    static void tidy(ScenarioBuilder b) {
        b.step("deaf and back", ctx -> {
            deaf();
            // as every scenario finds it
            ctx.mc().options.hideGui = true;
            if (ctx.level() == null && left != null) {
                if (ctx.firstAttempt()) {
                    connect(ctx);
                }
                ctx.repeat("the world");
            }
        });
    }

    static void listen(TestContext ctx) {
        deaf();
        HEARD.clear();
        NeoForge.EVENT_BUS.addListener(PlaySoundEvent.class, EAR);
    }

    static void deaf() {
        NeoForge.EVENT_BUS.unregister(EAR);
    }

    static boolean hears(String sound) {
        return HEARD.contains(sound);
    }

    /** What went on before the shop was shown is not heard now. */
    static void hearsNothingOld(ScenarioBuilder b) {
        b.ticks(6).check("only what goes on is heard", ctx -> {
            ctx.log("heard " + HEARD);
            // the loop is there to show that it would be heard
            return hears("ambience") && GOES_ON.containsAll(HEARD);
        });
    }

    static boolean wearsTheList(TestContext ctx) {
        return IESEntity.of(ctx.requirePlayer()).esMounts().stream().anyMatch(mount -> mount.prefab().equals(ShopRoom.CUSTOMER));
    }

    /** Gives up what they are on. */
    static void giveUp(ScenarioBuilder b) {
        b.step("give up", ctx -> ask(ShopAct.Action.GIVE_UP, 0))
                .waitUntil("over", ctx -> !shopping(ctx).isRunning())
                .step("done", ctx -> ask(ShopAct.Action.DONE, 0))
                .waitUntil("on nothing", ctx -> shopping(ctx) == null);
    }

    static void begin(ScenarioBuilder b) {
        b.step("ask", ctx -> ask(ShopAct.Action.BEGIN, Errand.BREAKFAST.ordinal()))
                .waitUntil("begun", ctx -> shopping(ctx) != null && shopping(ctx).isRunning());
    }

    static void askFor(ScenarioBuilder b, Good good) {
        b.step("ask for the " + good.id(), ctx -> ask(ShopAct.Action.ASK, good.ordinal()));
        b.timeoutMs(30_000).waitUntil("it is on the counter", ctx -> shop().deal() != null && shop().deal().good() == good);
    }
}
