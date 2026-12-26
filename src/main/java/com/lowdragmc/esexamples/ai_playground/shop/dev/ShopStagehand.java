package com.lowdragmc.esexamples.ai_playground.shop.dev;

import com.lowdragmc.entitystudio.client.simulation.GameSelection;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.esexamples.ai_playground.shop.Customer;
import com.lowdragmc.esexamples.ai_playground.shop.Deal;
import com.lowdragmc.esexamples.ai_playground.shop.Place;
import com.lowdragmc.esexamples.ai_playground.shop.ShopComponent;
import com.lowdragmc.esexamples.ai_playground.shop.ShopRoom;
import com.lowdragmc.esexamples.ai_playground.shop.Stock;
import com.lowdragmc.esexamples.ai_playground.shop.Stock.Where;
import com.lowdragmc.esexamples.ai_playground.shop.client.ShopStage;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Good;
import com.lowdragmc.esexamples.ai_playground.shop.rules.Shopping;
import com.lowdragmc.lowdraglib2.gui.holder.ModularUIScreen;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Slider;
import com.lowdragmc.lowdraglib2.uitest.ElementBounds;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** What the scenarios and videos of the shop share: a lawn for it, and ways to stand and look about in it. */
final class ShopStagehand {

    private static final String MIDDLE = "shop.middle";
    /** Which place of a good is flawed when a scenario says so. */
    private static final int FLAWED = 0;

    private ShopStagehand() {}

    /** The shop on a lawn high up, put there by the command a player would give, at {@code time} of the day. */
    static void open(ScenarioBuilder s, int time) {
        s.setGameMode(GameType.CREATIVE).server("a lawn high up", sc -> {
            sc.level().setDayTime(time);
            BlockPos floor = sc.player().blockPosition().above(60);
            for (BlockPos at : BlockPos.betweenClosed(floor.offset(-30, 0, -30), floor.offset(30, 0, 30))) {
                sc.level().setBlock(at, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            }
            Vec3 middle = Vec3.atBottomCenterOf(floor.above());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x, middle.y, middle.z + 16, 180, 0);
        });
        s.step("no lessons for a new player over the picture", ctx -> {
            ctx.mc().getTutorial().setStep(TutorialSteps.NONE);
            ctx.mc().options.hideGui = false;
        });
        s.ticks(30);
        build(s);
    }

    /** Puts a shop onto the lawn, where the last one was. */
    static void build(ScenarioBuilder s) {
        s.server("a shop on it", sc -> {
            Vec3 at = middle(sc);
            sc.server().getCommands().performPrefixedCommand(
                    sc.player().createCommandSourceStack().withPosition(at).withRotation(Vec2.ZERO), "es spawn " + ShopRoom.SHOP);
        });
        s.waitUntil("the shop is shown", ctx -> !ShopStage.shown().isEmpty());
        s.server("the shop stands where it was put", sc -> sc.put(MIDDLE, shop(sc).hostEntity().position()));
    }

    static void gone(ScenarioBuilder s) {
        s.server("take the shop away", sc -> shop(sc).hostEntity().discard());
        s.waitUntil("and all that was in it", ctx -> ShopStage.shown().isEmpty());
    }

    /** Waits until the owl is at its place, and no good is in anybody's hands: after a hunt it has some to put away. */
    static void minds(ScenarioBuilder s) {
        s.timeoutMs(60_000).waitUntil("the owl has put everything away", ctx -> {
            Stock stock = shop().stock();
            return shop().keeper().at().distance(ShopRoom.HOME) < 0.1f
                    && Arrays.stream(Good.values()).allMatch(good -> stock.isOnShelf(good) || stock.where(good) == Where.GONE);
        });
    }

    /** Where the shop stands, or stood. */
    static Vec3 middle(ServerContext sc) {
        return sc.get(MIDDLE);
    }

    static ShopComponent shop(ServerContext sc) {
        Vec3 at = middle(sc);
        List<StudioEntity> shops = sc.level().getEntities(
                ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(24), entity -> ESEntityRuntime.find(entity, ShopComponent.class) != null);
        return ESEntityRuntime.find(shops.getFirst(), ShopComponent.class);
    }

    static ShopStage stage() {
        return ShopStage.shown().getFirst();
    }

    static ShopComponent shop() {
        return stage().shop();
    }

    /** Puts the player's feet at {@code from} and has them look at {@code at}, both places in the shop. */
    static void stand(ScenarioBuilder s, String label, Vector3f from, Vector3f at) {
        s.server("stand " + label, sc -> stand(shop(sc), sc.player(), from, at)).ticks(3);
    }

    static void stand(ShopComponent shop, ServerPlayer player, Vector3f from, Vector3f at) {
        Place place = shop.place();
        Vec3 feet = place.world(from);
        Vec3 way = place.world(at).subtract(feet.add(0, player.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        player.connection.teleport(feet.x, feet.y, feet.z, yaw, pitch);
    }

    /** From {@code from} looking at {@code at} as nobody whom the owl would see. */
    static void shot(ScenarioBuilder s, String name, Vector3f from, Vector3f at) {
        s.setGameMode(GameType.SPECTATOR);
        s.server("to look at " + name, sc -> stand(shop(sc), sc.player(), new Vector3f(from).sub(0f, 1.62f, 0f), at));
        s.waitMs(500).screenshot(name);
    }

    /** Presses the using key once. */
    static void use(ScenarioBuilder s) {
        s.step("use", ctx -> KeyMapping.click(ctx.mc().options.keyUse.getKey())).ticks(3);
    }

    /** Where a place of the shop is on the screen, in the interface's pixels. */
    static float[] pixel(Vec3 at) {
        double[] seen = GameSelection.toPicture(at);
        var window = Minecraft.getInstance().getWindow();
        return new float[] {(float) seen[0] * window.getGuiScaledWidth(), (float) seen[1] * window.getGuiScaledHeight()};
    }

    // ---- at the counter

    /** Steps up to the counter, as one stands before it. */
    static void talk(ScenarioBuilder s) {
        use(s);
        s.awaitScreen(ModularUIScreen.class).waitMs(1100);
    }

    /** Clicks on something that may be gone by the time the button is let go. */
    static ScenarioBuilder click(ScenarioBuilder s, String selector) {
        return s.click(selector, ctx -> ctx.el(selector).element(), 0);
    }

    /** Sees to it that {@code good} is one with a flaw; whoever asks for it after that may point at it. */
    static void flaw(ScenarioBuilder s, Good good) {
        s.server("one that is flawed", sc -> shop(sc).stock().setFlaw(good, FLAWED));
    }

    /** Asks for {@code good} on the board, one that is flawed on the side one sees, and waits until its price is named. */
    static void ask(ScenarioBuilder s, Good good, Runnable meanwhile) {
        flaw(s, good);
        click(s, "#good_" + good.id());
        meanwhile.run();
        s.timeoutMs(25_000).waitUntil(good + " is on the counter", ctx -> haggled() != null && haggled().good() == good && !haggled().isOver());
        s.waitUntil("and the haggling may begin", ctx -> ctx.exists("#offer") && ctx.el("#offer").element().isDisplayed());
    }

    /** Takes the good in one's hands, turns it by so many pixels and shows the owl its flaw. */
    static void point(ScenarioBuilder s, float round, @Nullable String picture) {
        click(s, "#turn").waitMs(900);
        s.drag("the good round", ctx -> ctx.el(".counter").element(), ctx -> {
            ElementBounds all = ElementBounds.of(ctx.el(".counter").element());
            return new float[] {all.centerX() + round, all.centerY()};
        });
        s.waitMs(300);
        if (picture != null) {
            s.screenshot(picture);
        }
        s.clickAt("the flaw", ctx -> pixel(stage().spot(haggled().good(), FLAWED)), 0);
        s.waitUntil("the owl admits it", ctx -> haggled() != null && haggled().flawShown());
        s.waitMs(700);
    }

    /** Thinks of a sum, by the slider. */
    static void think(ScenarioBuilder s, String what, ToIntFunction<Deal> sum) {
        s.step("think of " + what, ctx -> ((Slider) ctx.el(".slider").element()).setValue((float) sum.applyAsInt(haggled())));
    }

    /** Offers what the owl would take and a coin more, turns to go, and pays what it asks then, with the mouse on the buttons. */
    static void haggle(ScenarioBuilder s) {
        long[] next = new long[1];
        float[][] down = new float[1][];
        int[] offers = new int[1];
        s.timeoutMs(40_000).step("haggle", ctx -> {
            if (ctx.firstAttempt()) {
                next[0] = 0;
                offers[0] = 0;
                down[0] = null;
            }
            if (down[0] != null) {
                ctx.input().mouseUp(down[0][0], down[0][1], 0);
                down[0] = null;
                next[0] = ctx.elapsedMs() + 1100;
            }
            Deal deal = haggled();
            if (deal == null || deal.isOver()) {
                return;
            }
            ctx.repeat("a price for both");
            if (ctx.elapsedMs() < next[0]) {
                return;
            }
            boolean near = deal.offered() > 0 && deal.ask() > deal.least() && deal.ask() - deal.offered() <= deal.good().price() * 0.24f;
            String button = "#pay";
            if (!deal.firm() && offers[0] < 2) {
                ((Slider) ctx.el(".slider").element()).setValue((float) Math.max(deal.least(), deal.offered() + 1));
                button = "#offer";
                offers[0]++;
            } else if (near && offers[0] < 3) {
                button = "#walk_away";
                offers[0] = 3;
            }
            ElementBounds bounds = ElementBounds.of(ctx.el(button).element());
            down[0] = new float[] {bounds.centerX(), bounds.centerY()};
            ctx.input().moveTo(down[0][0], down[0][1]);
            ctx.input().mouseDown(down[0][0], down[0][1], 0);
        });
    }

    @Nullable
    static Deal haggled() {
        return shop().deal();
    }

    /** This player, as the shop knows them. */
    @Nullable
    static Customer me() {
        return shop().customer(Minecraft.getInstance().player);
    }

    /** This player's errand. */
    @Nullable
    static Shopping shopping() {
        Customer me = me();
        return me == null ? null : me.shopping();
    }
}
