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
import com.lowdragmc.entitystudio.runtime.ability.AbilitySystems;
import com.lowdragmc.entitystudio.runtime.ability.GameplayAbility;
import com.lowdragmc.entitystudio.runtime.collision.Collision;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.sequence.SequenceOrigin;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.tags.EsGameplayTags;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3fc;

/**
 * A weapon's way of finishing the dragon: a sequence for the two of them, played when the blow that kills it is one of
 * the weapon's. What the blade's ({@link BladeFinish}) and the bow's ({@link BowFinish}) have in common.
 *
 * <p>It is the weapon's own: an ability its set grants, started by the kill ({@code event.kill}) when the blow carries
 * the weapon's tag and whom it killed is a {@link DragonMoves#KIND dragon}. The dragon knows of no weapon — dying, it
 * goes along with whatever sequence has it by then, and by itself when none has ({@link DragonMoves#DOWN_EVENT}).
 *
 * <p>The dragon is brought to a mark, and the sequence is laid out from there: +Z ahead of the dragon, towards whoever
 * struck it, +X its left. With no place that will do there is no finish, and it dies as it does to anything else.
 * Whoever struck it sees the sequence through its cameras and cannot be hurt meanwhile; everybody else sees the two of
 * them at it.
 */
abstract class DragonFinish implements GameplayAbility {

    /** The sequence's roles. */
    public static final String STRIKER = "striker";

    public static final String DRAGON = "dragon";

    /** Its trunk and its head, off the floor. */
    private static final EsShape ROOM = EsShape.box(2.2f, 1.6f, 5f);
    /** Along these there has to be a floor, that near under it. */
    private static final float[] FOOTINGS = {-4f, 0f, 4f, 7f, 10f};

    private static final double FOOTING = 1.2;

    @Nullable
    private SequencePlayer playing;

    /**
     * On its own client too, though it does nothing there: for as long as it runs, none of the weapon's moves starts, and
     * a press is not even predicted.
     *
     * @param blow what the weapon's damage is tagged with
     */
    static AbilitySettings settings(GameplayTag ability, GameplayTag blow) {
        return new AbilitySettings(
                        GameplayTagContainer.of(ability),
                        null,
                        GameplayTagContainer.of(EsGameplayTags.STATE_ACTING),
                        null,
                        GameplayTagContainer.of(EsGameplayTags.ABILITY_ATTACK, EsGameplayTags.ABILITY_BLOCK,
                                EsGameplayTags.ABILITY_DODGE, EsGameplayTags.ABILITY_SKILL, ability),
                        "",
                        "",
                        null,
                        List.of(AbilityTrigger.onEvent(EsGameplayTags.EVENT_KILL.name())),
                        AbilityNetSettings.DEFAULT.withExecutionPolicy(NetExecutionPolicy.SERVER_INITIATED),
                        holding(blow),
                        holding(DragonMoves.KIND));
    }

    private static GameplayTagRequirements holding(GameplayTag tag) {
        return new GameplayTagRequirements(GameplayTagContainer.of(tag), GameplayTagContainer.EMPTY, null);
    }

    /** Starts the sequence, or null where there is no place for it. Both are in one level and free to take part. */
    @Nullable
    protected abstract SequencePlayer play(ServerPlayer striker, LivingEntity dragon);

    /** What whoever struck it is broken off for the sequence, are they still at it. With no sequence they go on. */
    protected GameplayTagContainer cuts() {
        return GameplayTagContainer.EMPTY;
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
                        && !striker.isPassenger()
                        && !Sequences.holds(striker)
                        && striker.level() == dragon.level()
                        && ESEntityRuntime.find(dragon, MotionWarpingComponent.class) != null
                ? play(striker, dragon)
                : null;
        if (started == null || started.isFinished()) {
            run.end(true);
            return;
        }
        playing = started;
        started.onFinished(played -> run.end(!played));
    }

    /** The sequence is stopped if this is over before it: the weapon put away, whoever holds it gone. */
    @Override
    public void onEnd(AbilityActivation run, boolean cancelled) {
        if (playing != null && !playing.isFinished()) {
            playing.stop();
        }
        playing = null;
    }

    /** {@code sequence} for the two of them, the dragon's way in it ending on {@code mark}. */
    @Nullable
    protected final SequencePlayer play(
            String sequence, ServerPlayer striker, LivingEntity dragon, SequenceOrigin mark) {
        MotionWarpingComponent warping = ESEntityRuntime.find(dragon, MotionWarpingComponent.class);
        if (warping == null || !(dragon.level() instanceof ServerLevel level)) {
            return null;
        }
        AbilitySystems.of(striker).cancelAbilitiesWithTags(cuts());
        DragonLeaps.offItsWings(dragon);
        Vec3 at = mark.position();
        warping.addOrUpdateWarpTargetFromLocationAndYaw(DragonLeaps.STRIKE, at.x, at.y, at.z, mark.yaw());
        return Sequences.play(level, sequence)
                .bind(STRIKER, striker)
                .bind(DRAGON, dragon)
                .origin(mark)
                .viewers(striker)
                .protect(STRIKER)
                .start();
    }

    // ---- whether a mark will do

    /** Whether it can lie there: on its own ground, all of it on a floor and none of it in a wall. */
    static boolean hasRoom(LivingEntity dragon, SequenceOrigin mark) {
        LairComponent lair = ESEntityRuntime.find(dragon, LairComponent.class);
        if (lair != null && !lair.within(mark.position(), 0f).closerThan(mark.position(), 0.01)) {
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
                .anyTest();
    }

    /** Whether each of {@code cameras}, by where it is from {@code from} with the mark's turn, sees {@code whom}. */
    static boolean isSeen(
            LivingEntity dragon, SequenceOrigin mark, Vec3 whom, Vec3 from, Collection<? extends Vector3fc> cameras) {
        SequenceOrigin laid = new SequenceOrigin(from, mark.rotation());
        return cameras.stream()
                .allMatch(camera -> isClear(dragon, whom, laid.toLevel(camera.x(), camera.y(), camera.z())));
    }

    /** Whether nothing of the world stands between the two. */
    static boolean isClear(LivingEntity dragon, Vec3 from, Vec3 to) {
        return !Collision.trace(dragon.level(), from, to)
                .byObjectTypes(CollisionChannels.WORLD_ID)
                .ignore(dragon)
                .test();
    }
}
