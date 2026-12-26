package com.lowdragmc.esexamples.ai_playground.fishing.dev;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.entity.ESEntities;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.entity.StudioEntity;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.esexamples.ai_playground.fishing.BottleComponent;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingAct.Action;
import com.lowdragmc.esexamples.ai_playground.fishing.FishingExample;
import com.lowdragmc.esexamples.ai_playground.fishing.Place;
import com.lowdragmc.esexamples.ai_playground.fishing.client.SeaView;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Bottle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ServerContext;
import java.util.List;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** What the scenarios and videos of the bottle share: a place for it, and ways to look about and to use one's hands in it. */
final class FishingStagehand {

    static final String ATTACK = "key.attack";
    static final String USE = "key.use";
    private static final String MIDDLE = "fishing.middle";

    private FishingStagehand() {}

    /** The bottle on the plain, put there by the command a player would give, at {@code time} of the day. */
    static void open(ScenarioBuilder s, int time) {
        s.setGameMode(GameType.CREATIVE).server("a day, and room", sc -> {
            sc.level().setDayTime(time);
            // not where the player is: another scenario may have left them high up
            Vec3 middle = Vec3.atBottomCenterOf(sc.level().getSharedSpawnPos());
            sc.put(MIDDLE, middle);
            sc.player().connection.teleport(middle.x + 24, middle.y + 9, middle.z - 36, 38, 0);
        });
        s.step("room to see it in", ctx -> {
            ctx.mc().getTutorial().setStep(TutorialSteps.NONE);
            ctx.mc().options.hideGui = false;
            ctx.mc().options.renderDistance().set(10);
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.ticks(30).server("the bottle", sc -> sc.server().getCommands().performPrefixedCommand(
                sc.player().createCommandSourceStack().withPosition(sc.get(MIDDLE)).withRotation(Vec2.ZERO), "es spawn " + FishingExample.BOTTLE));
        s.timeoutMs(30_000).waitUntil("the bottle is shown", ctx -> SeaView.any() != null);
    }

    static void gone(ScenarioBuilder s) {
        s.teardown("hands off", ctx -> {
            letGo();
            ctx.mc().options.setCameraType(CameraType.FIRST_PERSON);
        });
        s.teardownServer("take the bottle away", sc -> bottle(sc).hostEntity().discard());
    }

    /** Through the glass, as a click on it does. */
    static void enter(ScenarioBuilder s) {
        s.server("into the bottle", sc -> bottle(sc).act(sc.player(), Action.ENTER, 0, 0f));
        s.timeoutMs(20_000).waitUntil("on the pier", ctx -> SeaView.mine() != null && SeaView.mine().me() != null && SeaView.mine().knows());
    }

    /** Beside that boat, and into it, as the using key does it. */
    static void board(ScenarioBuilder s, int boat) {
        s.server("to the boat", sc -> {
            Vec3 at = bottle(sc).place().level(0f, Bottle.DECK, voyage(sc).boats[boat].z);
            sc.player().connection.teleport(at.x, at.y, at.z, 0f, 0f);
        });
        s.ticks(4).server("step in", sc -> bottle(sc).act(sc.player(), Action.BOARD, boat, 0f));
        s.waitUntil("sits", ctx -> view().me() != null && view().me().boat() == boat && ctx.mc().player.isPassenger());
        s.ticks(3);
    }

    static BottleComponent bottle(ServerContext sc) {
        return bottle(sc.player(), sc.get(MIDDLE));
    }

    static BottleComponent bottle(ServerPlayer near, Vec3 at) {
        List<StudioEntity> found = near.serverLevel().getEntities(
                ESEntities.STUDIO_ENTITY.get(), new AABB(at, at).inflate(8), entity -> ESEntityRuntime.find(entity, BottleComponent.class) != null);
        return ESEntityRuntime.find(found.getFirst(), BottleComponent.class);
    }

    static Voyage voyage(ServerContext sc) {
        return bottle(sc).game().voyage();
    }

    static SeaView view() {
        return SeaView.mine();
    }

    static Place place() {
        return SeaView.any().place();
    }

    // ---- where one stands and looks, in the places of the rules

    /** The eye at {@code from}, looking at {@code at}: for somebody who flies. */
    static void shot(ScenarioBuilder s, String name, Vector3f from, Vector3f at) {
        s.server("to look at " + name, sc -> {
            sc.player().getAbilities().flying = true;
            sc.player().onUpdateAbilities();
            Place place = bottle(sc).place();
            Vec3 eye = place.level(from);
            Vec3 way = place.level(at).subtract(eye);
            sc.player().connection.teleport(eye.x, eye.y - sc.player().getEyeHeight(), eye.z,
                    (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        });
        s.waitMs(500).screenshot(name);
    }

    static void look(Vector3f at) {
        LocalPlayer player = Minecraft.getInstance().player;
        Vec3 way = place().level(at).subtract(player.getEyePosition());
        look((float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    static void look(float yaw, float pitch) {
        LocalPlayer player = Minecraft.getInstance().player;
        player.setYRot(yaw);
        player.setXRot(Math.clamp(pitch, -89f, 89f));
    }

    // ---- hands

    static void hold(String key, boolean down) {
        ClientKeys.hold(key.startsWith("key.keyboard.") ? KeySpec.raw(key) : KeySpec.vanilla(key), down ? 1f : 0f);
    }

    /** The keys one walks and rows with. */
    static void walks(boolean ahead, boolean back, boolean left, boolean right) {
        var options = Minecraft.getInstance().options;
        options.keyUp.setDown(ahead);
        options.keyDown.setDown(back);
        options.keyLeft.setDown(left);
        options.keyRight.setDown(right);
    }

    static void letGo() {
        ClientKeys.clearOverrides();
        walks(false, false, false, false);
    }

    /** On a button that takes its sheet away with it: there is nothing left to let go of. */
    static void clickAway(ScenarioBuilder s, String selector) {
        s.hover(selector).step("press " + selector, ctx -> {
            var at = ctx.el(selector).bounds();
            ctx.input().mouseDown(at.centerX(), at.centerY(), 0);
            ctx.input().mouseUp(at.centerX(), at.centerY(), 0);
        });
    }

    static void press(ScenarioBuilder s, String key, String what) {
        s.step(what, ctx -> hold(key, true)).waitMs(120).step("let go", ctx -> hold(key, false)).waitMs(80);
    }
}
