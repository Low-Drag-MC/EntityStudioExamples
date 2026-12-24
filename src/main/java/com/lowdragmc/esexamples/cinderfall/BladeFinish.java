package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.ability.AbilityNetSettings;
import com.lowdragmc.entitystudio.core.ability.AbilitySettings;
import com.lowdragmc.entitystudio.core.ability.AbilityTrigger;
import com.lowdragmc.entitystudio.core.ability.GameplayEventData;
import com.lowdragmc.entitystudio.core.ability.NetExecutionPolicy;
import com.lowdragmc.entitystudio.core.collision.CollisionChannels;
import com.lowdragmc.entitystudio.core.collision.EsShape;
import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.tags.GameplayTagRequirements;
import com.lowdragmc.entitystudio.runtime.ability.AbilityActivation;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESAssetKinds;
import com.lowdragmc.entitystudio.runtime.preload.PreloadContext;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceOrigin;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * How the blade finishes the dragon: a sequence for the two of them ({@code dev/BladeFinishStage} makes it), played when
 * the blow that kills it is one of the blade's.
 *
 * <p>It is the blade's own: an ability its set grants, started by the kill ({@code event.kill}) when the blow carries
 * {@link BladeMoves#BLOW} and whom it killed is a {@link DragonMoves#KIND dragon}. The dragon knows of no weapon — dying,
 * it goes along with whatever sequence has it by then, and by itself when none has ({@link DragonMoves#DOWN_EVENT}) — so
 * another weapon's finish is another ability with a sequence of its own.
 *
 * <p>The dragon leaps back from the blow to a mark {@link #APART} before whoever struck it, and there the two face each
 * other: the sequence is laid out from the mark. With no such place on its ground, clear and with a floor, the dragon up
 * in the air, or whoever struck it farther off than the mark, there is no finish, and it dies as it does to anything
 * else. Whoever struck it sees the sequence through its cameras and cannot be hurt meanwhile; everybody else sees the two
 * of them at it.
 */
public final class BladeFinish {

    public static final String ID = CinderfallExample.NS + ":zuijin_finish";
    public static final GameplayTag ABILITY = GameplayTag.of("ability.finisher.zuijin");

    public static final String SEQUENCE = BladeMoves.ref("sequence/zuijin_finish_dreadmaw.es_sequence.nbt");
    /** What each of the two plays in it. */
    public static final String STRIKER_MONTAGE = BladeMoves.ref("anim/zuijin_finish.es_montage.nbt");

    public static final String DRAGON_MONTAGE = BladeMoves.ref("anim/zuijin_finish_dreadmaw.es_montage.nbt");

    /** The sequence's roles. */
    public static final String STRIKER = "striker";

    public static final String DRAGON = "dragon";

    // ---- where, from the mark: +Z ahead of the dragon, towards whoever strikes it, +X its left. Blocks

    /** How far before the mark whoever struck it stands. */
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

    /** Its trunk and its head, off the floor. */
    private static final EsShape ROOM = EsShape.box(2.2f, 1.6f, 5f);
    /** Along these there has to be a floor, that near under it. */
    private static final float[] FOOTINGS = {-4f, 0f, 4f, 7f, 10f};

    private static final double FOOTING = 1.2;
    /** Higher or lower than the dragon than this, whoever struck it is not where the sequence needs them. */
    private static final double LEVEL = 1.2;

    private BladeFinish() {}

    /**
     * On its own client too, though it does nothing there: for as long as it runs, none of the blade's moves starts, and
     * a press is not even predicted.
     */
    static AbilitySettings settings() {
        return new AbilitySettings(
                        GameplayTagContainer.of(ABILITY),
                        null,
                        GameplayTagContainer.of(EsGameplayTags.STATE_ACTING),
                        null,
                        GameplayTagContainer.of(EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_BLOCK,
                                EsGameplayTags.ABILITY_DODGE, ABILITY),
                        "",
                        "",
                        null,
                        List.of(AbilityTrigger.onEvent(EsGameplayTags.EVENT_KILL.name())),
                        AbilityNetSettings.DEFAULT.withExecutionPolicy(NetExecutionPolicy.SERVER_INITIATED),
                        holding(BladeMoves.BLOW),
                        holding(DragonMoves.KIND));
    }

    private static GameplayTagRequirements holding(GameplayTag tag) {
        return new GameplayTagRequirements(GameplayTagContainer.of(tag), GameplayTagContainer.EMPTY, null);
    }

    /** The sequence for as long as it runs, which is stopped if this is over before it: the blade put away, whoever holds it gone. */
    static final class Finish implements GameplayAbility {
        @Nullable
        private SequencePlayer playing;

        @Override
        public void preload(PreloadContext context) {
            context.asset(ESAssetKinds.SEQUENCE, SEQUENCE);
        }

        @Override
        public void onActivate(AbilityActivation run) {
            if (!run.hasAuthority()) {
                return;
            }
            GameplayEventData kill = run.event();
            SequencePlayer started = kill != null
                            && run.system().hostEntity() instanceof ServerPlayer striker
                            && kill.target() instanceof LivingEntity dragon
                    ? play(striker, dragon)
                    : null;
            if (started == null || started.isFinished()) {
                run.end(true);
                return;
            }
            playing = started;
            started.onFinished(played -> run.end(!played));
        }

        @Override
        public void onEnd(AbilityActivation run, boolean cancelled) {
            if (playing != null && !playing.isFinished()) {
                playing.stop();
            }
            playing = null;
        }
    }

    @Nullable
    private static SequencePlayer play(ServerPlayer striker, LivingEntity dragon) {
        MotionWarpingComponent warping = ESEntityRuntime.find(dragon, MotionWarpingComponent.class);
        if (warping == null
                || DragonLeaps.isAloft(dragon)
                || striker.isPassenger()
                || Sequences.holds(striker)
                || !(dragon.level() instanceof ServerLevel level)
                || striker.level() != level
                || striker.position().subtract(dragon.position()).horizontalDistance() > APART) {
            return null;
        }
        SequenceOrigin mark = mark(striker, dragon);
        if (mark == null) {
            return null;
        }
        DragonLeaps.offItsWings(dragon);
        Vec3 at = mark.position();
        warping.addOrUpdateWarpTargetFromLocationAndYaw(DragonLeaps.STRIKE, at.x, at.y, at.z, mark.yaw());
        return Sequences.play(level, SEQUENCE)
                .bind(STRIKER, striker)
                .bind(DRAGON, dragon)
                .origin(mark)
                .viewers(striker)
                .protect(STRIKER)
                .start();
    }

    /**
     * Where the dragon is driven back to, facing as it does there: one its cameras have a clear view of before one they
     * have not. Null where there is no room for it at all.
     */
    @Nullable
    private static SequenceOrigin mark(LivingEntity striker, LivingEntity dragon) {
        if (Math.abs(striker.getY() - dragon.getY()) > LEVEL) {
            return null;
        }
        Vec3 away = dragon.position().subtract(striker.position());
        float straight = away.horizontalDistanceSqr() < 1e-4
                ? striker.getYRot()
                : (float) Math.toDegrees(Mth.atan2(-away.x, away.z));
        SequenceOrigin unseen = null;
        for (float turn : TURNS) {
            Vec3 at = striker.position().add(Vec3.directionFromRotation(0f, straight + turn).scale(APART));
            SequenceOrigin mark = SequenceOrigin.at(
                    new Vec3(at.x, dragon.getY(), at.z), Mth.wrapDegrees(straight + turn + 180f));
            if (!hasRoom(dragon, mark)) {
                continue;
            }
            if (isSeen(dragon, mark)) {
                return mark;
            }
            unseen = unseen == null ? mark : unseen;
        }
        return unseen;
    }

    private static boolean hasRoom(LivingEntity dragon, SequenceOrigin mark) {
        LairComponent lair = ESEntityRuntime.find(dragon, LairComponent.class);
        if (lair != null && !lair.within(mark.position(), 0f).equals(mark.position())) {
            return false;
        }
        for (float ahead : FOOTINGS) {
            if (!DragonLeaps.hasFloor(dragon, mark.toLevel(0, 0, ahead), FOOTING)) {
                return false;
            }
        }
        return !Collision.overlap(dragon.level(), ROOM, new Quaternionf(mark.rotation()), mark.toLevel(0, 2.6f, 1))
                        .byObjectTypes(CollisionChannels.WORLD_ID)
                        .ignore(dragon)
                        .anyTest()
                && isClear(dragon, mark.toLevel(0, 1.2f, APART), mark.toLevel(0, 1.2f, 0))
                && isClear(dragon, dragon.position().add(0, 3, 0), mark.toLevel(0, 3, 0));
    }

    private static boolean isSeen(LivingEntity dragon, SequenceOrigin mark) {
        Vec3 middle = mark.toLevel(0, 2, 4);
        return CAMERAS.stream()
                .allMatch(camera -> isClear(dragon, middle, mark.toLevel(camera.x(), camera.y(), camera.z())));
    }

    /** Whether nothing of the world stands between the two. */
    private static boolean isClear(LivingEntity dragon, Vec3 from, Vec3 to) {
        return !Collision.trace(dragon.level(), from, to)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(dragon)
                .test();
    }
}
