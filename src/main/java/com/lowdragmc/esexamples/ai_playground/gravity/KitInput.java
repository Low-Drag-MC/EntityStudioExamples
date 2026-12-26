package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.movement.MoveFlags;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBuilder;
import com.lowdragmc.entitystudio.core.movement.Orientation;
import com.lowdragmc.entitystudio.runtime.control.PlayerInputComponent;
import com.lowdragmc.entitystudio.runtime.input.BuiltinInputs;
import com.lowdragmc.entitystudio.runtime.input.InputValue;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponentType;
import org.joml.Vector3f;

/**
 * Walks and jumps the one who wears the kit. The base component leaves that to a script, and with none listening it says
 * nothing at all: not even where the player looks.
 */
public final class KitInput extends PlayerInputComponent {

    public static final String TYPE = "es_examples_gravity:kit_input";

    /** Pressed since the last request: a tap may be over before the tick it falls in. */
    private transient boolean jumps;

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
        jumps |= action(BuiltinInputs.JUMP).value().x() != 0f;
    }

    @Override
    protected void onProduceInput(int simTick, MoveIntentBuilder out) {
        super.onProduceInput(simTick, out);
        out.look(controlYaw(), controlPitch());
        InputValue move = action(BuiltinInputs.MOVE).value();
        out.move(move.x(), move.y());
        out.flag(MoveFlags.JUMP, jumps || action(BuiltinInputs.JUMP).value().x() != 0f);
        jumps = false;
        produceOrientation(out);
    }

    /** Who holds a gun faces what they aim at, standing still as well: the default leaves the body as it last walked. */
    @Override
    protected void produceOrientation(MoveIntentBuilder out) {
        Vector3f ahead = Orientation.forward(controlYaw(), 0f, new Vector3f());
        out.orientTo(ahead.x, ahead.y, ahead.z);
    }
}
