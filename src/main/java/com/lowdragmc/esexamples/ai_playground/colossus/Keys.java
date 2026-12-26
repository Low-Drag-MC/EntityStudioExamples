package com.lowdragmc.esexamples.ai_playground.colossus;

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

/** The keys of the game: walking and jumping as everywhere, and three of its own. */
public final class Keys {

    /** Held: the sword goes up. Let go: it goes in. */
    public static final String STRIKE = "es_examples_colossus_strike";
    /** Held: hangs on tight. */
    public static final String HOLD = "es_examples_colossus_hold";
    /** Lets go of the giant; on the ground, rolls. */
    public static final String DROP = "es_examples_colossus_drop";

    public static final String CONTEXT = "es_examples_colossus_keys";

    private Keys() {}

    /** Both sides, from common setup. */
    static void register() {
        for (String action : new String[] {STRIKE, HOLD, DROP}) {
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
                        VanillaInteraction.PICK_BLOCK,
                        VanillaInteraction.SCROLL_HOTBAR);
        keys.bind(new InputBinding(KeySpec.vanilla("key.forward"), new InputMappingDef(BuiltinInputs.MOVE)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.back"), new InputMappingDef(BuiltinInputs.MOVE).modifier(back())));
        keys.bind(new InputBinding(
                KeySpec.vanilla("key.left"), new InputMappingDef(BuiltinInputs.MOVE).modifier(sideways())));
        keys.bind(new InputBinding(
                KeySpec.vanilla("key.right"),
                new InputMappingDef(BuiltinInputs.MOVE).modifier(back()).modifier(sideways())));
        keys.bind(new InputBinding(KeySpec.vanilla("key.jump"), new InputMappingDef(BuiltinInputs.JUMP)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.attack"), new InputMappingDef(STRIKE)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.use"), new InputMappingDef(HOLD)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.sneak"), new InputMappingDef(DROP)));
        InputContexts.register(CONTEXT, keys);
    }

    private static NegateModifier back() {
        NegateModifier back = new NegateModifier();
        back.y = false;
        back.z = false;
        return back;
    }

    private static SwizzleModifier sideways() {
        SwizzleModifier swizzle = new SwizzleModifier();
        swizzle.order = SwizzleModifier.Order.YXZ;
        return swizzle;
    }
}
