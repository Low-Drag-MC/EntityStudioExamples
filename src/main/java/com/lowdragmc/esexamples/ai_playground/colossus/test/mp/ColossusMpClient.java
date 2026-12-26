package com.lowdragmc.esexamples.ai_playground.colossus.test.mp;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.dev.Meter;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** The client's half of {@link ColossusMpScenario}: a class of its own, for the dedicated server loads the scenario too. */
final class ColossusMpClient {

    private ColossusMpClient() {}

    @Nullable
    static ArenaComponent arena() {
        ClimberMovement mover = mover(Minecraft.getInstance().player);
        return mover == null ? null : mover.arena();
    }

    @Nullable
    static ClimberMovement mover(@Nullable Player player) {
        return player != null && ESEntityRuntime.drivingMover(player) instanceof ClimberMovement mover ? mover : null;
    }

    static Player self() {
        return Minecraft.getInstance().player;
    }

    /** The other one, as this client has them. */
    @Nullable
    static Player other() {
        for (Player player : Minecraft.getInstance().level.players()) {
            if (player != self()) {
                return player;
            }
        }
        return null;
    }

    static boolean is(@Nullable Player player, Climb.Phase phase) {
        ClimberMovement mover = mover(player);
        return mover != null && mover.climb().phase == phase;
    }

    static boolean on(@Nullable Player player) {
        ClimberMovement mover = mover(player);
        return mover != null && mover.climb().on();
    }

    /** Whether the giant stands at its full height, as this client has it. */
    static boolean stands() {
        ArenaComponent arena = arena();
        if (arena == null) {
            return false;
        }
        Act act = arena.timeline().at(arena.clock());
        return act.clip().equals("idle") && arena.clock() - act.start() > 30;
    }

    static void ready(TestContext ctx) {
        ctx.mc().options.hideGui = false;
        ctx.mc().options.renderDistance().set(10);
        ctx.mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
    }

    /** Whether the other one's arms are held up with the sword. */
    static boolean otherRaises() {
        return other() != null && Meter.holds(other(), Parts.RAISE);
    }

    /** Through one's own eyes at the other one. */
    static void watch() {
        Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        self().lookAt(EntityAnchorArgument.Anchor.EYES, other().getEyePosition());
    }

    static void hold(String key, boolean down) {
        ClientKeys.hold(KeySpec.vanilla(key), down ? 1f : 0f);
    }

    /** Looks at the giant from the ground, or ahead with it from its back. */
    static void face() {
        Player self = self();
        ArenaComponent arena = arena();
        var giant = arena.poser().place(arena.clock());
        if (on(self)) {
            self.setYRot(180f - (float) Math.toDegrees(giant.yaw()));
            self.setXRot(0f);
            return;
        }
        double x = arena.origin().x + giant.x() - self.getX();
        double z = arena.origin().z + giant.z() - self.getZ();
        self.setYRot((float) Math.toDegrees(Math.atan2(-x, z)));
        self.setXRot(-20f);
    }

    /** Both write down where the climber is on their screen: {@code own_} by themselves, {@code seen_} by the other. */
    static void measured(ScenarioBuilder s, String climber, String name, int millis) {
        s.step("measure " + name, ctx -> {
            boolean own = self().getScoreboardName().equals(climber) || on(self()) && !on(other());
            Meter.start((own ? "own_" : "seen_") + name, own ? self() : other());
        });
        s.waitMs(millis).step("measured", ctx -> Meter.stop());
    }

    static void letGo() {
        Meter.stop();
        ClientKeys.clearOverrides();
    }
}
