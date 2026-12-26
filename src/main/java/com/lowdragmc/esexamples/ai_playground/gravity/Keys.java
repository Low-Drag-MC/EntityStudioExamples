package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.runtime.input.ActionAccumulation;
import com.lowdragmc.entitystudio.runtime.input.BuiltinInputs;
import com.lowdragmc.entitystudio.runtime.input.InputActionDef;
import com.lowdragmc.entitystudio.runtime.input.InputActions;
import com.lowdragmc.entitystudio.runtime.input.InputBinding;
import com.lowdragmc.entitystudio.runtime.input.InputContextDef;
import com.lowdragmc.entitystudio.runtime.input.InputContexts;
import com.lowdragmc.entitystudio.runtime.input.InputMappingDef;
import com.lowdragmc.entitystudio.runtime.input.InputValueType;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.VanillaInteraction;
import com.lowdragmc.entitystudio.runtime.input.modifiers.NegateModifier;
import com.lowdragmc.entitystudio.runtime.input.modifiers.SwizzleModifier;

/** The keys of the game. The guns are the first three slots of the hotbar, by its keys and the wheel. */
public final class Keys {

    public static final String FIRE = "es_examples_gravity_fire";
    public static final String DROP = "es_examples_gravity_drop";
    public static final String AGAIN = "es_examples_gravity_again";
    public static final String LEAVE = "es_examples_gravity_leave";

    public static final String CONTEXT = "es_examples_gravity_keys";

    private Keys() {}

    /** Both sides, from common setup. */
    static void register() {
        for (String action : new String[] {FIRE, DROP, AGAIN, LEAVE}) {
            InputActions.register(action, new InputActionDef().valueType(InputValueType.BOOL));
        }
        InputContextDef keys = new InputContextDef()
                .priority(10)
                .suppressing(
                        VanillaInteraction.BREAK_BLOCK,
                        VanillaInteraction.ATTACK_ENTITY,
                        VanillaInteraction.SWING_AT_NOTHING,
                        VanillaInteraction.USE_BLOCK,
                        VanillaInteraction.INTERACT_ENTITY,
                        VanillaInteraction.USE_ITEM,
                        VanillaInteraction.PICK_BLOCK);
        // walking and jumping as everywhere, but no sprint, no sneaking and no flight: one speed, and it is a run
        NegateModifier back = new NegateModifier();
        back.y = false;
        back.z = false;
        keys.bind(new InputBinding(KeySpec.vanilla("key.forward"), new InputMappingDef(BuiltinInputs.MOVE)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.back"), new InputMappingDef(BuiltinInputs.MOVE).modifier(back)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.left"), new InputMappingDef(BuiltinInputs.MOVE).modifier(sideways())));
        keys.bind(new InputBinding(
                KeySpec.vanilla("key.right"),
                new InputMappingDef(BuiltinInputs.MOVE).modifier(back).modifier(sideways())));
        keys.bind(new InputBinding(KeySpec.vanilla("key.jump"), new InputMappingDef(BuiltinInputs.JUMP)));

        keys.bind(new InputBinding(KeySpec.vanilla("key.attack"), new InputMappingDef(FIRE)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.use"), new InputMappingDef(DROP)));
        keys.bind(new InputBinding(KeySpec.raw("key.keyboard.r"), new InputMappingDef(AGAIN)));
        keys.bind(new InputBinding(KeySpec.raw("key.keyboard.x"), new InputMappingDef(LEAVE)));
        InputContexts.register(CONTEXT, keys);
    }

    private static SwizzleModifier sideways() {
        SwizzleModifier swizzle = new SwizzleModifier();
        swizzle.order = SwizzleModifier.Order.YXZ;
        return swizzle;
    }
}
