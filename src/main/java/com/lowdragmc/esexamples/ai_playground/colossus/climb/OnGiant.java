package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.core.tags.GameplayTag;
import com.lowdragmc.entitystudio.core.tags.GameplayTagContainer;
import com.lowdragmc.entitystudio.core.movement.CharacterMoveBlock;
import com.lowdragmc.entitystudio.core.movement.MoveEnv;
import com.lowdragmc.entitystudio.core.movement.MoveExecutor;
import com.lowdragmc.entitystudio.core.movement.MoveInput;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlockType;
import com.lowdragmc.entitystudio.core.movement.MovementMode;
import com.lowdragmc.entitystudio.core.movement.ProposedMove;
import com.lowdragmc.entitystudio.core.movement.SharedSettings;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import java.util.List;

/**
 * On the giant, on foot or gripping it: the same movement ({@link ClimberMovement#ride}) under two names, for the body is
 * drawn walking in one and climbing in the other.
 */
final class OnGiant implements MovementMode {

    static final String STAND = ColossusExample.NS + ":stand";
    static final String CLIMB = ColossusExample.NS + ":climb";

    private final transient ClimberMovement mover;
    private final transient String id;
    private final transient GameplayTagContainer tags;

    OnGiant(ClimberMovement mover, String id, GameplayTag tag) {
        this.mover = mover;
        this.id = id;
        tags = new GameplayTagContainer(List.of(tag));
    }

    static boolean is(String mode) {
        return STAND.equals(mode) || CLIMB.equals(mode);
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public GameplayTagContainer gameplayTags() {
        return tags;
    }

    @Override
    public List<MoveStateBlockType<?>> stateBlocks() {
        return List.of(CharacterMoveBlock.TYPE, ClimbBlock.TYPE);
    }

    @Override
    public List<MoveIntentBlockType<?>> inputBlocks() {
        return List.of(ClimbIntent.TYPE);
    }

    @Override
    public boolean clearsFallDistance(MoveState state) {
        return true;
    }

    @Override
    public void generateMove(MoveState state, MoveInput input, MoveEnv env, SharedSettings settings, ProposedMove out) {
        // where it goes is worked out against the giant, all at once
    }

    @Override
    public void simulate(
            MoveState state,
            MoveInput input,
            MoveEnv env,
            SharedSettings settings,
            ProposedMove proposed,
            MoveExecutor executor,
            MoveExecutor.SweepResult scratch) {
        mover.ride(state, input, proposed, executor, scratch);
    }
}
