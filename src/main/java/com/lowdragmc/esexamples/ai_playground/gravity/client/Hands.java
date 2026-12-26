package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.ESTransform;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * How the player of this machine holds their gun in view: it kicks as it is shot, lags behind the look, swings with their
 * steps, floats up while they fall and dips as they land.
 */
final class Hands {

    /** Where a gun is held in the view: to the right, down and ahead of the eye, blocks. */
    private static final Vector3f HELD = new Vector3f(0.235f, -0.205f, -0.40f);

    /** Something that is pulled back to nothing, and swings a little past it. */
    private static final class Spring {
        private final float stiff;
        private final float damp;
        float at;
        float speed;

        Spring(float stiff, float damp) {
            this.stiff = stiff;
            this.damp = damp;
        }

        void frame(float seconds, float to) {
            for (float left = seconds; left > 0f; left -= 0.008f) {
                float step = Math.min(left, 0.008f);
                speed += ((to - at) * stiff - speed * damp) * step;
                at += speed * step;
            }
        }
    }

    private final KitComponent kit;
    private final ESObject view;
    private final Spring back = new Spring(320f, 24f);
    private final Spring lift = new Spring(260f, 19f);
    private final Spring roll = new Spring(220f, 16f);
    private final Spring aside = new Spring(120f, 15f);
    private final Spring down = new Spring(120f, 15f);
    private final Spring fall = new Spring(110f, 13f);
    private final Quaternionf last = new Quaternionf();
    private final Vector3f turned = new Vector3f();
    private float drawn = 1f;
    private float walked;
    private float sway;
    private float time;
    private boolean fell;

    Hands(KitComponent kit, ESObject view) {
        this.kit = kit;
        this.view = view;
    }

    void draw() {
        drawn = 0f;
    }

    void kick(Weapon weapon) {
        float hard = switch (weapon) {
            case PULSE -> 0.55f;
            case ORB -> 1.7f;
            case TETHER -> 0.8f;
        };
        back.speed += 2.3f * hard;
        lift.speed += 210f * hard;
        roll.speed += (Minecraft.getInstance().player.getRandom().nextFloat() - 0.5f) * 240f * hard;
    }

    /** Puts its back to it for each step and each landing. */
    void tick() {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean falls = !player.onGround();
        Vector3f up = Eyes.up(player);
        var speed = player.getDeltaMovement();
        float drops = -(float) (speed.x * up.x + speed.y * up.y + speed.z * up.z) * 20f;
        if (fell && !falls) {
            fall.speed -= Math.min(2.4f, lastDrop * 0.11f);
            if (lastDrop > 7f) {
                Effects.tell("land", Math.min(0.9f, lastDrop / 24f));
            }
        } else if (!fell && falls && drops < -4f) {
            Effects.tell("jump", 0.4f);
        }
        fell = falls;
        lastDrop = falls ? Math.max(0f, drops) : 0f;
    }

    private float lastDrop;

    void frame(float seconds) {
        time += seconds;
        LocalPlayer player = Minecraft.getInstance().player;
        drawn = Math.min(1f, drawn + seconds * 4.5f);
        back.frame(seconds, 0f);
        lift.frame(seconds, 0f);
        roll.frame(seconds, 0f);
        aside.frame(seconds, Math.clamp(-turned.y * 0.10f, -0.05f, 0.05f));
        down.frame(seconds, Math.clamp(-turned.x * 0.10f, -0.05f, 0.05f));
        fall.frame(seconds, player.onGround() ? 0f : Math.clamp(lastDrop * 0.0035f, 0f, 0.07f));
        turned.mul((float) Math.exp(-seconds * 18f));
        var speed = player.getDeltaMovement();
        float going = player.onGround() ? (float) speed.length() * 20f : 0f;
        walked += going * seconds;
        sway += (Math.min(1f, going / Parts.PLAYER_SPEED) - sway) * Math.min(1f, seconds * 8f);
    }

    /** Puts the guns where the eye that looks {@code look} from {@code at} has them, as it is drawn in this frame. */
    void holdBefore(Vector3d at, Quaternionf look, float partialTicks) {
        Quaternionf moved = new Quaternionf(last).conjugate().mul(look);
        last.set(look);
        // about the lens' own axes, radians since the last frame; a jump is none
        if (moved.w > 0.9f) {
            turned.add(2f * moved.x, 2f * moved.y, 0f);
        }
        float away = (1f - drawn) * (1f - drawn);
        float step = walked * 1.9f;
        Vector3f place = new Vector3f(HELD).add(
                (float) Math.sin(step) * 0.011f * sway + aside.at,
                -(float) Math.abs(Math.cos(step)) * 0.012f * sway - 0.34f * away + down.at + fall.at + 0.0022f * (float) Math.sin(time * 1.7f),
                back.at);
        Matrix4f wanted = new Matrix4f()
                .rotate(look)
                .translate(place)
                .rotateX((float) Math.toRadians(lift.at - 55f * away + 160f * down.at))
                .rotateY((float) Math.toRadians(3.5f + 150f * aside.at))
                .rotateZ((float) Math.toRadians(roll.at * 0.5f + 22f * away - 120f * aside.at));
        Matrix4f parent = kit.owner().root().levelMatrix(new Matrix4f(), partialTicks, at.x, at.y, at.z);
        Matrix4f local = parent.invert().mul(wanted);
        view.transform().setLocalPosition(local.getTranslation(new Vector3f()), true);
        view.transform().setLocalRotationDegrees(ESTransform.degrees(local.getNormalizedRotation(new Quaternionf())), true);
    }

    /** Where the gun ends in the level. */
    Vector3d muzzle(Eyes eyes, Weapon weapon) {
        ESObject gun = view.findByName(weapon.name().toLowerCase());
        ESObject end = gun == null ? null : gun.findByName(Parts.MUZZLE);
        Vector3f tip = end == null ? new Vector3f(0f, 0.05f, -0.35f) : new Vector3f(end.transform().localPosition());
        Matrix4f of = new Matrix4f()
                .rotate(eyes.turned())
                .translate(new Vector3f(HELD).add(aside.at, down.at, back.at))
                .rotateX((float) Math.toRadians(lift.at));
        return new Vector3d(of.transformPosition(tip)).add(eyes.at());
    }
}
