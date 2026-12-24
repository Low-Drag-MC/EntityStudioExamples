package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.collision.HitResult;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceOrigin;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How the bow finishes the dragon ({@code dev/BowFinishStage} makes the sequences): thrown back by the arrow, or shot
 * down out of the air, it lies there while one more is sent up, and the sky opens over it and comes down.
 *
 * <p>Whoever shot it stays where they are, near or far: half of the cameras are laid out round them, half round the
 * dragon. Which of the two sequences it is goes by where the dragon was; they are one but for how it comes to the ground.
 */
public final class BowFinish extends DragonFinish {

    public static final String ID = CinderfallExample.NS + ":xingqi_finish";
    public static final GameplayTag ABILITY = GameplayTag.of("ability.finisher.xingqi");

    /** How the dragon comes to the ground, and what it plays from there to its end. */
    public enum Fall {
        THROWN("xingqi_finish_dreadmaw"),
        SHOT_DOWN("xingqi_shot_down_dreadmaw");

        private final String file;

        Fall(String file) {
            this.file = file;
        }

        public String file() {
            return file;
        }

        public String sequence() {
            return BladeMoves.ref("sequence/" + file + ".es_sequence.nbt");
        }

        public String montage() {
            return BladeMoves.ref("anim/" + file + ".es_montage.nbt");
        }
    }

    public static final String STRIKER_MONTAGE = BladeMoves.ref("anim/xingqi_finish.es_montage.nbt");
    /** Seconds into it: the arrow on the string, and let go. */
    public static final float NOCKS = 1.87f;

    public static final float LOOSES = 3f;

    /** The nearest and the furthest whoever shot it may be from where it lies, blocks. */
    private static final double LEAST_APART = 13;

    private static final double MOST_APART = 52;
    /** Nor may they be higher or lower than this. */
    private static final double LEVEL = 8;

    /** The cameras about the mark, where each has the view from at first; and those about whoever shot it, as it faces. */
    public static final List<Vector3fc> MARK_CAMERAS = List.of(
            new Vector3f(9.5f, 1.3f, 13.5f), new Vector3f(-8.6f, 1.1f, 11.6f), new Vector3f(-4.5f, 0.7f, 11.5f));

    public static final List<Vector3fc> SHOOTER_CAMERAS =
            List.of(new Vector3f(-2f, 0.8f, -2.4f), new Vector3f(-1f, 0.55f, 3.3f), new Vector3f(1.5f, 2f, 3.4f));

    /** How far on it is thrown, or falls, and turned how far from straight on; the first that will do. */
    private static final float[] ON = {5f, 2.5f, 8f, 11f, 14f};

    private static final float[] TURNS = {0f, 30f, -30f, 65f, -65f, 100f, -100f, 140f, -140f, 180f};
    /** It is never higher than this over its ground. */
    private static final double HIGHEST = 48;

    static AbilitySettings settings() {
        return settings(ABILITY, BowMoves.BLOW);
    }

    @Override
    protected GameplayTagContainer cuts() {
        return GameplayTagContainer.of(EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_BLOCK,
                EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_SKILL, EsGameplayTags.ABILITY_REACTION);
    }

    @Override
    public void preload(PreloadContext context) {
        for (Fall fall : Fall.values()) {
            context.asset(ESAssetKinds.SEQUENCE, fall.sequence());
        }
    }

    @Nullable
    @Override
    protected SequencePlayer play(ServerPlayer striker, LivingEntity dragon) {
        boolean aloft = DragonLeaps.isAloft(dragon);
        SequenceOrigin mark = mark(striker, dragon, aloft);
        return mark == null ? null : play((aloft ? Fall.SHOT_DOWN : Fall.THROWN).sequence(), striker, dragon, mark);
    }

    /**
     * Where it comes to lie, its head to whoever shot it: on from where it is, away from them, or the way it was flying.
     * A place every camera has a clear view of before one they have not.
     */
    @Nullable
    private static SequenceOrigin mark(LivingEntity striker, LivingEntity dragon, boolean aloft) {
        Vec3 away = dragon.position().subtract(striker.position());
        float straight = aloft || away.horizontalDistanceSqr() < 1e-4 ? dragon.yBodyRot : yaw(away);
        LairComponent lair = ESEntityRuntime.find(dragon, LairComponent.class);
        SequenceOrigin unseen = null;
        for (float on : ON) {
            for (float turn : TURNS) {
                Vec3 at = dragon.position().add(Vec3.directionFromRotation(0f, straight + turn).scale(on));
                if (lair != null) {
                    at = lair.within(at, 0f);
                }
                Vec3 ground = aloft ? ground(dragon, at) : new Vec3(at.x, dragon.getY(), at.z);
                if (ground == null) {
                    continue;
                }
                Vec3 to = striker.position().subtract(ground);
                double apart = to.horizontalDistance();
                if (apart < LEAST_APART || apart > MOST_APART || Math.abs(to.y) > LEVEL) {
                    continue;
                }
                SequenceOrigin mark = SequenceOrigin.at(ground, yaw(to));
                Vec3 middle = mark.toLevel(0, 2, 4);
                if (!hasRoom(dragon, mark)
                        || !isClear(dragon, striker.getEyePosition(), middle)
                        || !isClear(dragon, dragon.position().add(0, 3, 0), mark.toLevel(0, 3, 0))) {
                    continue;
                }
                if (isSeen(dragon, mark, middle, ground, MARK_CAMERAS)
                        && isSeen(dragon, mark, striker.getEyePosition(), striker.position(), SHOOTER_CAMERAS)) {
                    return mark;
                }
                unseen = unseen == null ? mark : unseen;
            }
        }
        return unseen;
    }

    private static float yaw(Vec3 way) {
        return (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
    }

    /** The floor under {@code at}, or null. */
    @Nullable
    private static Vec3 ground(LivingEntity dragon, Vec3 at) {
        HitResult floor = Collision.trace(dragon.level(), at.add(0, 0.5, 0), at.subtract(0, HIGHEST, 0))
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(dragon)
                .single();
        return floor == null || !floor.blocking() ? null : floor.impactPoint();
    }
}
