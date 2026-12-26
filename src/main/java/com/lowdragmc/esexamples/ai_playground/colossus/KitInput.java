package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.entitystudio.core.movement.MoveFlags;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBuilder;
import com.lowdragmc.entitystudio.runtime.control.PlayerInputComponent;
import com.lowdragmc.entitystudio.runtime.input.BuiltinInputs;
import com.lowdragmc.entitystudio.runtime.input.InputValue;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimbIntent;

/** Turns the keys into what the mover is asked for, with the giant's tick their player sees. */
public final class KitInput extends PlayerInputComponent {

    public static final String TYPE = ColossusExample.NS + ":kit_input";

    /** Pressed since the last request: a tap may be over before the tick it falls in. */
    private transient boolean jumps;

    private transient boolean drops;

    static ESComponentType declare() {
        return declare(TYPE, KitInput::new);
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void updateFrame(float deltaSeconds) {
        super.updateFrame(deltaSeconds);
        jumps |= held(BuiltinInputs.JUMP);
        drops |= held(Keys.DROP);
    }

    private boolean held(String action) {
        return action(action).value().x() != 0f;
    }

    @Override
    protected void onProduceInput(int simTick, MoveIntentBuilder out) {
        super.onProduceInput(simTick, out);
        KitComponent kit = owner().getComponent(KitComponent.class);
        ArenaComponent arena = kit == null ? null : kit.arena();
        InputValue move = action(BuiltinInputs.MOVE).value();
        boolean jump = jumps || held(BuiltinInputs.JUMP);
        out.look(controlYaw(), controlPitch());
        out.move(move.x(), move.y());
        out.flag(MoveFlags.JUMP, jump);
        if (arena != null) {
            ClimbIntent asks = out.block(ClimbIntent.TYPE);
            asks.tick = arena.clock();
            asks.want.ahead = move.x();
            asks.want.right = -move.y();
            asks.want.yaw = controlYaw();
            asks.want.jump = jump;
            asks.want.hold = held(Keys.HOLD);
            asks.want.drop = drops || held(Keys.DROP);
            asks.want.strike = held(Keys.STRIKE);
        }
        jumps = false;
        drops = false;
        produceOrientation(out);
    }
}
