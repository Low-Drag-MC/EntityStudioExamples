package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.effects.EffectContext;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.collision.Body;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.cue.GameplayCueParameters;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabClass;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * What the weapons send out, an arrow or a cut that flies: there are two of each, the server's, which hurts, and one
 * every client draws from its cue. What the two are begun with, and how far the server believes the client about it.
 */
public final class Projectiles {

    /** Something may leave this far from the eyes of whoever sent it: a drawn arrow's tip, and how far they have moved. */
    private static final double REACH = 3.5;
    /** How long it has flown before the server hears of it is made up for, at most, seconds. */
    private static final float MOST_AHEAD = 0.15f;

    private Projectiles() {}

    /** The turn that puts a thing's +Z along {@code way}, its +Y as near up as that lets it. */
    static Quaternionf along(Vec3 way) {
        double flat = Math.sqrt(way.x * way.x + way.z * way.z);
        return new Quaternionf()
                .rotationYXZ((float) Math.atan2(way.x, way.z), (float) -Math.atan2(way.y, flat), 0f);
    }

    /** Whether {@code body} is still there: a player who has gone to another dimension is the same one, elsewhere. */
    static boolean isIn(Level level, @Nullable Entity body) {
        return body != null && !body.isRemoved() && body.level() == level;
    }

    /**
     * The one that hurts, on the server, which no player is told of. It is no body to anything: a prefab's answers what
     * an attack looks for even with no size of its own, and it would strike itself.
     */
    @Nullable
    static ESObject send(Entity sender, ResourceLocation prefab, Vec3 from, Quaternionf turn) {
        ESObject root = ESObject.spawnPrefab(sender.level(), PrefabClass.of(prefab), from, turn, true, sender);
        Entity body = root == null ? null : root.hostEntity();
        if (body != null) {
            Body.of(body).setCollisionEnabled(false);
        }
        return root;
    }

    /** Where a client says something left {@code body} from, as far as it can have been. */
    public static Vec3 believed(Entity body, Vec3 tip) {
        Vec3 eyes = body.getEyePosition();
        Vec3 off = tip.subtract(eyes);
        return unblocked(body, off.length() > REACH ? eyes.add(off.normalize().scale(REACH)) : tip);
    }

    /** {@code tip}, or this side of a wall it is held through. */
    static Vec3 unblocked(Entity body, Vec3 tip) {
        return unblocked(body, body.getEyePosition(), tip);
    }

    /** {@code tip}, or this side of a wall between it and the {@code eyes} of what sends it. */
    static Vec3 unblocked(Entity body, Vec3 eyes, Vec3 tip) {
        HitResult wall = Collision.trace(body.level(), eyes, tip)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(body)
                .single();
        return wall == null ? tip : wall.impactPoint().subtract(tip.subtract(eyes).normalize().scale(0.1));
    }

    /** Seconds ago the player let go of what the server hears of now. */
    static float ahead(Entity body) {
        return body instanceof ServerPlayer player
                ? Math.min(MOST_AHEAD, player.connection.latency() / 2000f)
                : 0f;
    }

    /** What a cue is told: two places or a place and a way, and which of its kinds it is. */
    static GameplayCueParameters cue(
            AbilityActivation run, float strength, float raw, Vec3 at, Vec3 normal, int kind, EffectContext context) {
        return new GameplayCueParameters(
                strength,
                raw,
                context,
                new Vector3d(at.x, at.y, at.z),
                new Vector3d(normal.x, normal.y, normal.z),
                kind,
                1,
                null,
                null,
                null,
                null,
                null);
    }

    /** What {@code run}'s effects and cues are told, naming who it goes after: a cue is told bodies by it. */
    static EffectContext after(AbilityActivation run, @Nullable Entity target) {
        EffectContext context = run.makeEffectContext();
        return target == null
                ? context
                : new EffectContext(
                        context.instigatorId(),
                        context.causerId(),
                        context.abilityId(),
                        context.abilityLevel(),
                        null,
                        null,
                        List.of(target.getId()),
                        null);
    }
}
