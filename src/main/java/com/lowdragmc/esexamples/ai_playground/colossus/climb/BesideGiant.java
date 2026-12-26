package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.core.movement.MoveEnv;
import com.lowdragmc.entitystudio.core.movement.MoveExecutor;
import com.lowdragmc.entitystudio.core.movement.MoveInput;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveState;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlockType;
import com.lowdragmc.entitystudio.core.movement.ProposedMove;
import com.lowdragmc.entitystudio.core.movement.SharedSettings;
import com.lowdragmc.entitystudio.core.movement.modes.FallingMode;
import com.lowdragmc.entitystudio.core.movement.modes.WalkingMode;
import java.util.ArrayList;
import java.util.List;

/** Walking and falling as everywhere, and then whatever of the giant is in the way or within reach. */
final class BesideGiant {

    private BesideGiant() {}

    private static <T> List<T> with(List<T> all, T one) {
        List<T> more = new ArrayList<>(all);
        more.add(one);
        return more;
    }

    static final class OnFoot extends WalkingMode {

        private final transient ClimberMovement mover;

        OnFoot(ClimberMovement mover) {
            this.mover = mover;
        }

        @Override
        public List<MoveStateBlockType<?>> stateBlocks() {
            return with(super.stateBlocks(), ClimbBlock.TYPE);
        }

        @Override
        public List<MoveIntentBlockType<?>> inputBlocks() {
            return with(super.inputBlocks(), ClimbIntent.TYPE);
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
            mover.beforeFree(state, input, proposed, false);
            super.simulate(state, input, env, settings, proposed, executor, scratch);
            mover.afterFree(state, input, proposed, executor, scratch, 0f);
        }
    }

    static final class InAir extends FallingMode {

        private final transient ClimberMovement mover;

        InAir(ClimberMovement mover) {
            this.mover = mover;
        }

        @Override
        public List<MoveStateBlockType<?>> stateBlocks() {
            return with(super.stateBlocks(), ClimbBlock.TYPE);
        }

        @Override
        public List<MoveIntentBlockType<?>> inputBlocks() {
            return with(super.inputBlocks(), ClimbIntent.TYPE);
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
            mover.beforeFree(state, input, proposed, true);
            float falling = -proposed.velocity.y;
            super.simulate(state, input, env, settings, proposed, executor, scratch);
            mover.afterFree(state, input, proposed, executor, scratch, falling);
        }
    }
}
