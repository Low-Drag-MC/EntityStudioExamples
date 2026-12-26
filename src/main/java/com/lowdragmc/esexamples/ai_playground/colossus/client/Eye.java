package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.AnimationBlueprintComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.Parts;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.GiantArm;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Poser;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * This player's view in the arena: from behind them when they come in, theirs to change after that. Whoever is on the
 * giant is turned with it.
 */
final class Eye {

    private static final float ON_FOOT = 5f;
    private static final float ON_GIANT = 6.2f;
    private static final float STRIKING = 4.4f;
    /** Once the last seal is broken and it goes down with whoever is on it. */
    private static final float CARRIED = 16f;
    /** Where it looks from then, degrees: down, and to the side of where the giant looks; and from and to which tick. */
    private static final float CARRIED_DOWN = 17f;

    private static final float CARRIED_ASIDE = 38f;
    private static final float CARRIED_FROM = 2f;
    private static final float CARRIED_TO = 48f;
    /** Ticks after it has lain down until the view is the player's own again. */
    private static final int LOOKED_AT = 100;
    /** Nearer than this one's own body is in the way. */
    private static final float TOO_NEAR = 1.3f;

    /** What the view was before the arena; null outside. */
    @Nullable
    private static CameraType before;
    /** Which way the giant faced as the last frame was drawn; not a number while they are not on it. */
    private static float faced = Float.NaN;
    /** How much of the way round to the closing view is done, 0 to 1. */
    private static float round;

    private Eye() {}

    static void frame(float seconds, float partial) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClimberMovement mover = player == null ? null : ColossusClient.mover(player);
        ArenaComponent arena = mover == null ? null : mover.arena();
        if (arena == null) {
            faced = Float.NaN;
            if (before != null && (player == null || mover == null)) {
                mc.options.setCameraType(before);
                before = null;
                if (player != null) {
                    show(player, null, true);
                }
            }
            return;
        }
        if (before == null) {
            before = mc.options.getCameraType();
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        Climb c = mover.climb();
        if (c.on()) {
            float was = arena.poser().place(arena.clock() - 1).yaw();
            float faces = was + Poser.wrap(arena.poser().place(arena.clock()).yaw() - was) * partial;
            if (!Float.isNaN(faced)) {
                turn(player, -(float) Math.toDegrees(Poser.wrap(faces - faced)));
            }
            faced = faces;
        } else {
            faced = Float.NaN;
        }
        GiantArm arm = mover.owner().findByName(Parts.ARM).getComponent(GiantArm.class);
        boolean carried = arena.isWon() && c.on() && closing(player, arena, partial);
        float wants = carried ? CARRIED : c.charge > 0 ? STRIKING : c.on() ? ON_GIANT : ON_FOOT;
        arm.targetArmLength += (wants - arm.targetArmLength) * Math.min(1f, (carried ? 0.9f : 3.5f) * seconds);
        show(player, mover, mc.options.getCameraType().isFirstPerson() || arm.reach() > TOO_NEAR);
    }

    /** Comes round to before the giant as it goes down, to look back at the hill it becomes; whether that still lasts. */
    private static boolean closing(LocalPlayer player, ArenaComponent arena, float partial) {
        Act act = arena.timeline().at(arena.clock());
        float gone = arena.clock() + partial - act.start();
        if (!act.clip().equals("fall")) {
            round = 0f;
            return act.clip().equals("dead") && gone < LOOKED_AT;
        }
        float part = Math.clamp((gone - CARRIED_FROM) / (CARRIED_TO - CARRIED_FROM), 0f, 1f);
        float now = part * part * (3f - 2f * part);
        if (now > round && round < 1f) {
            float of = (now - round) / (1f - round);
            float yaw = -(float) Math.toDegrees(arena.poser().place(arena.clock()).yaw()) - CARRIED_ASIDE;
            turn(player, Mth.wrapDegrees(yaw - player.getYRot()) * of);
            float down = (CARRIED_DOWN - player.getXRot()) * of;
            player.setXRot(player.getXRot() + down);
            player.xRotO += down;
        }
        round = now;
        return true;
    }

    /** Shows or hides this player's own body and sword, on their own screen. */
    private static void show(LocalPlayer player, @Nullable ClimberMovement mover, boolean shown) {
        if (mover != null) {
            mover.owner().findByName(Parts.SWORD).setVisible(shown);
        }
        AnimationBlueprintComponent body = ESEntityRuntime.find(player, AnimationBlueprintComponent.class);
        if (body != null) {
            body.owner().tree().root().setVisible(shown);
        }
    }

    private static void turn(LocalPlayer player, float by) {
        player.setYRot(player.getYRot() + by);
        player.yRotO += by;
    }

    /** Has them look along the ground that way. */
    static void look(float x, float z) {
        LocalPlayer player = Minecraft.getInstance().player;
        turn(player, (float) Math.toDegrees(Math.atan2(-x, z)) - player.getYRot());
        player.setXRot(-8f);
        player.xRotO = -8f;
    }
}
