package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.client.camera.ViewOverlays;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.runtime.camera.ViewOffset;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Aim;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * The player's view while the room turns, in first person. By itself EntityStudio keeps the angles of a look and turns
 * what they are measured from: after a turn one looks somewhere else. Here one goes on looking at the same spot of the
 * room, and the picture rolls over about it: the angles are set anew as the up changes, and what the view jumped by is
 * laid over it and taken back within {@link #TURN}.
 *
 * <p>In third person the view is left to EntityStudio.
 */
final class Eyes implements ViewOverlays.Overlay {

    /** How long the view takes to come over, ticks. */
    static final float TURN = 12f;
    /** How long the jump itself takes: the view's frame goes over within the tick after. */
    private static final float JUMP = 2f;

    private final Vector3f up = new Vector3f(0f, 1f, 0f);
    private boolean known;

    /** Where the view was drawn from and how it was turned in the last frame. */
    private final Vector3d drawnAt = new Vector3d();
    private final Quaternionf drawn = new Quaternionf();

    private final Vector3d fromAt = new Vector3d();
    private final Quaternionf from = new Quaternionf();
    /** What is laid over the view at the start of the turn: in the lens' space, and in the level's. */
    private final Quaternionf turn = new Quaternionf();
    private final Vector3d shift = new Vector3d();
    private int age = Integer.MAX_VALUE;

    /** Called with the view as it will be drawn, to put the gun into it. */
    interface Follower {
        void follow(Vector3d at, Quaternionf turned, float partialTicks);
    }

    private final Follower follower;
    private boolean on;

    Eyes(Follower follower) {
        this.follower = follower;
    }

    void open() {
        if (!on) {
            on = true;
            ViewOverlays.add(this);
        }
    }

    void close() {
        on = false;
        ViewOverlays.remove(this);
    }

    static Vector3f up(Entity entity) {
        MovementComponent mover = ESEntityRuntime.drivingMover(entity);
        return mover == null ? new Vector3f(0f, 1f, 0f) : mover.upDirection(new Vector3f());
    }

    static boolean isFirstPerson() {
        return Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    /** Whether the picture is still coming over. */
    boolean isTurning() {
        return age < TURN;
    }

    void afterTick() {
        LocalPlayer player = Minecraft.getInstance().player;
        MovementComponent mover = player == null ? null : ESEntityRuntime.drivingMover(player);
        if (mover == null) {
            return;
        }
        // in first person the turn is ours, and nobody sees the body
        mover.setUpBlendTime(isFirstPerson() ? 0f : TURN / 20f);
        if (age < TURN) {
            age++;
        }
        Vector3f now = mover.upDirection(new Vector3f());
        if (known && !now.equals(up, 1e-3f) && isFirstPerson()) {
            from.set(drawn);
            fromAt.set(drawnAt);
            age = 0;
            look(player, Aim.after(
                    drawn.transform(new Vector3f(0f, 0f, -1f)), drawn.transform(new Vector3f(0f, 1f, 0f)), now, Aim.STEEPEST), now);
        }
        up.set(now);
        known = true;
    }

    /** Turns the player's look to {@code way}, for one whose up is {@code up}. */
    private static void look(LocalPlayer player, Vector3f way, Vector3f up) {
        Vector3f own = MovementUtils.worldToGravity(up, new Quaternionf()).conjugate().transform(way);
        float yaw = (float) Math.toDegrees(Math.atan2(-own.x, own.z));
        float pitch = (float) -Math.toDegrees(Math.asin(Math.clamp(own.y, -1f, 1f)));
        player.setYRot(yaw);
        player.setXRot(pitch);
        player.yRotO = yaw;
        player.xRotO = pitch;
        player.setYHeadRot(yaw);
        player.yHeadRotO = yaw;
        player.yBob = player.yBobO = yaw;
        player.xBob = player.xBobO = pitch;
    }

    @Override
    public boolean add(float partialTicks, ViewOffset dest) {
        if (!on) {
            return false;
        }
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Quaternionf base = new Quaternionf(camera.rotation());
        Vec3 position = camera.getPosition();
        Vector3d at = new Vector3d(position.x, position.y, position.z);
        float time = age + partialTicks;
        if (age < TURN && time < TURN && isFirstPerson()) {
            if (time < JUMP) {
                new Quaternionf(base).conjugate().mul(from, turn);
                fromAt.sub(at, shift);
            }
            float left = 1f - time / TURN;
            left = left * left * (3f - 2f * left);
            Vector3f offset = new Vector3f((float) shift.x, (float) shift.y, (float) shift.z).mul(left);
            new Quaternionf(base).conjugate().transform(offset);
            dest.position.add(offset);
            dest.rotation.mul(new Quaternionf().slerp(turn, left));
        }
        drawnAt.set(new Vector3d(base.transform(new Vector3f(dest.position)))).add(at);
        drawn.set(base).mul(dest.rotation);
        follower.follow(drawnAt, drawn, partialTicks);
        return true;
    }

    /** Where the picture is taken from, and where the middle of it points. */
    Vector3d at() {
        return new Vector3d(drawnAt);
    }

    Vector3f way() {
        return drawn.transform(new Vector3f(0f, 0f, -1f));
    }

    Quaternionf turned() {
        return new Quaternionf(drawn);
    }
}
