package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.esexamples.ai_playground.claw.ClawSounds;
import com.lowdragmc.esexamples.ai_playground.claw.PrizeComponent;
import com.lowdragmc.esexamples.ai_playground.claw.sim.ToyPose;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A prize as this client shows it: lying about, or hanging in somebody's arms. */
final class PrizeStage implements PrizeComponent.View {

    static final List<PrizeStage> ALL = new ArrayList<>();

    private static final int HUG = 14;
    private static final Vector3f NONE = new Vector3f();
    private static final Quaternionf STRAIGHT = new Quaternionf();
    /** Turned a little out of the holder's arms, so that one sees its face from the side too. */
    private static final float LOOKS = (float) Math.toRadians(155);

    private final PrizeComponent prize;
    private final Level level;
    /** All places of the physics are counted from here. */
    private final Vec3 zero;
    private final ToyModel model;
    private final Floppy floppy;
    private final Effects effects;
    @Nullable
    private Lamps lamps;
    private int hugs;
    private int hugged;
    private double lastY;
    private double fell;

    PrizeStage(PrizeComponent prize) {
        this.prize = prize;
        level = prize.level();
        zero = prize.hostEntity().position();
        model = new ToyModel(level, prize.kind());
        floppy = new Floppy(prize.kind());
        effects = new Effects(prize.owner().root().tree(), level);
        hugs = prize.hugs();
        ALL.add(this);
    }

    PrizeComponent prize() {
        return prize;
    }

    /** What this client's player has in their arms. */
    @Nullable
    static PrizeStage mine() {
        Player player = Minecraft.getInstance().player;
        for (PrizeStage each : ALL) {
            if (player != null && each.prize.holder() == player.getId()) {
                return each;
            }
        }
        return null;
    }

    Vec3 at() {
        return prize.hostEntity().position();
    }

    @Nullable
    private Player holder() {
        return prize.holder() >= 0 && level.getEntity(prize.holder()) instanceof Player player ? player : null;
    }

    /** Where the trunk is to be, at a part of the tick. */
    private Vec3 trunk(float partialTicks) {
        Player holder = holder();
        if (holder == null) {
            return prize.hostEntity().getPosition(partialTicks);
        }
        Vec3 at = PrizeComponent.chest(holder, holder.getPosition(partialTicks), holder.getViewYRot(partialTicks));
        if (hugged <= 0) {
            return at;
        }
        double squeeze = Math.sin(Math.PI * (hugged - partialTicks) / HUG) * 0.14;
        double yaw = Math.toRadians(holder.getViewYRot(partialTicks));
        return at.add(Math.sin(yaw) * squeeze, squeeze * 0.9, -Math.cos(yaw) * squeeze);
    }

    private Quaternionf turned() {
        Player holder = holder();
        return holder == null ? prize.turned(1f)
                : new Quaternionf().rotationY((float) Math.toRadians(-holder.getViewYRot(1f)) + LOOKS);
    }

    @Override
    public void tick() {
        ClawStage arcade = ClawClient.nearest();
        if (arcade != null && arcade.lamps() != lamps) {
            lamps = arcade.lamps();
            model.lit(lamps);
        }
        hugged = Math.max(0, hugged - 1);
        Player holder = holder();
        if (prize.hugs() != hugs) {
            hugs = prize.hugs();
            hugged = HUG;
            if (holder != null) {
                effects.play("loves", trunk(1f));
            }
        }
        Vec3 at = trunk(1f);
        double falls = lastY - at.y;
        if (holder == null && fell > 0.12 && falls < fell * 0.4) {
            level.playLocalSound(at.x, at.y, at.z, ClawSounds.of("land"), SoundSource.PLAYERS, (float) Math.min(1, fell * 2), 1f, false);
            effects.play("land", at.subtract(0, 0.1, 0));
        }
        fell = holder == null ? falls : 0;
        lastY = at.y;
        double floor = level.clip(new ClipContext(at.add(0, 0.1, 0), at.add(0, -3, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, prize.hostEntity())).getLocation().y;
        if (holder == null) {
            // the arcade's floor is no block: what lies still lies on something
            floor = Math.max(floor, at.y - model.kind.trunk().at().y());
        }
        Vec3 from = at.subtract(zero);
        floppy.tick(new Vector3d(from.x, from.y, from.z), turned(), floor - zero.y);
    }

    @Override
    public void frame(float seconds) {
        if (!floppy.isStarted()) {
            return;
        }
        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        ToyPose pose = floppy.pose(partialTicks);
        // the arms go with the eye, which turns between the ticks
        Vector3f aside = NONE;
        if (holder() != null) {
            Vec3 there = trunk(partialTicks).subtract(zero);
            aside = there.toVector3f().sub(pose.trunk);
        }
        float squash = hugged > 0 ? (float) Math.sin(Math.PI * (hugged - partialTicks) / HUG) : 0f;
        model.scale(1f - 0.12f * squash);
        model.show(pose, zero, STRAIGHT, aside);
        Player holder = holder();
        model.setVisible(holder == null || !ClawClient.isHidden(holder));
        if (holder != null) {
            Arms.hold(holder, trunk(partialTicks), partialTicks);
        }
    }

    @Override
    public void close() {
        ALL.remove(this);
        model.remove();
        floppy.close();
    }
}
