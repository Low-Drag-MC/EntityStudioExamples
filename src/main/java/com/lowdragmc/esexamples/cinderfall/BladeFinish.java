package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceOrigin;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How the blade finishes the dragon ({@code dev/BladeFinishStage} makes the sequence): thrown back from the blow to a
 * mark {@link #APART} before whoever struck it, it is leapt at and cut down. Up in the air, or struck from farther off
 * than the mark, it dies its own death.
 */
public final class BladeFinish extends DragonFinish {

    public static final String ID = CinderfallExample.NS + ":zuijin_finish";
    public static final GameplayTag ABILITY = GameplayTag.of("ability.finisher.zuijin");

    public static final String SEQUENCE = BladeMoves.ref("sequence/zuijin_finish_dreadmaw.es_sequence.nbt");
    /** What each of the two plays in it. */
    public static final String STRIKER_MONTAGE = BladeMoves.ref("anim/zuijin_finish.es_montage.nbt");

    public static final String DRAGON_MONTAGE = BladeMoves.ref("anim/zuijin_finish_dreadmaw.es_montage.nbt");

    /** How far before the mark whoever struck it stands, blocks. */
    public static final float APART = 12.5f;

    /** The sequence's cameras, one after another: where each has the view from at first. */
    public static final List<Vector3fc> CAMERAS = List.of(
            new Vector3f(11.6f, 1.6f, 15f),
            new Vector3f(-1.9f, 1.2f, 16.4f),
            new Vector3f(2.7f, 0.45f, 8.3f),
            new Vector3f(2.4f, 1.1f, 11.2f),
            new Vector3f(5.5f, 0.8f, 13.5f),
            new Vector3f(-4.5f, 0.7f, 11.5f),
            new Vector3f(1.6f, 1.4f, 13.2f));

    /** The way the dragon is driven back, turned so far from straight away from the blow, degrees; the first that will do. */
    private static final float[] TURNS = {0f, 25f, -25f, 50f, -50f, 80f, -80f, 110f, -110f, 145f, -145f, 180f};

    /** Higher or lower than the dragon than this, whoever struck it is not where the sequence needs them. */
    private static final double LEVEL = 1.2;

    static AbilitySettings settings() {
        return settings(ABILITY, BladeMoves.BLOW);
    }

    @Override
    public void preload(PreloadContext context) {
        context.asset(ESAssetKinds.SEQUENCE, SEQUENCE);
    }

    @Nullable
    @Override
    protected SequencePlayer play(ServerPlayer striker, LivingEntity dragon) {
        if (DragonLeaps.isAloft(dragon)
                || Math.abs(striker.getY() - dragon.getY()) > LEVEL
                || striker.position().subtract(dragon.position()).horizontalDistance() > APART) {
            return null;
        }
        SequenceOrigin mark = mark(striker, dragon);
        return mark == null ? null : play(SEQUENCE, striker, dragon, mark);
    }

    /** Where the dragon is driven back to: a place its cameras have a clear view of before one they have not. */
    @Nullable
    private static SequenceOrigin mark(LivingEntity striker, LivingEntity dragon) {
        Vec3 away = dragon.position().subtract(striker.position());
        float straight = away.horizontalDistanceSqr() < 1e-4
                ? striker.getYRot()
                : (float) Math.toDegrees(Mth.atan2(-away.x, away.z));
        SequenceOrigin unseen = null;
        for (float turn : TURNS) {
            Vec3 at = striker.position().add(Vec3.directionFromRotation(0f, straight + turn).scale(APART));
            SequenceOrigin mark = SequenceOrigin.at(
                    new Vec3(at.x, dragon.getY(), at.z), Mth.wrapDegrees(straight + turn + 180f));
            if (!hasRoom(dragon, mark)
                    || !isClear(dragon, mark.toLevel(0, 1.2f, APART), mark.toLevel(0, 1.2f, 0))
                    || !isClear(dragon, dragon.position().add(0, 3, 0), mark.toLevel(0, 3, 0))) {
                continue;
            }
            if (isSeen(dragon, mark, mark.toLevel(0, 2, 4), mark.position(), CAMERAS)) {
                return mark;
            }
            unseen = unseen == null ? mark : unseen;
        }
        return unseen;
    }
}
