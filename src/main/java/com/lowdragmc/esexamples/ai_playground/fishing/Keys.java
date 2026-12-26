package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.entitystudio.runtime.input.InputActionDef;
import com.lowdragmc.entitystudio.runtime.input.InputActions;
import com.lowdragmc.entitystudio.runtime.input.InputBinding;
import com.lowdragmc.entitystudio.runtime.input.InputContextDef;
import com.lowdragmc.entitystudio.runtime.input.InputContexts;
import com.lowdragmc.entitystudio.runtime.input.InputMappingDef;
import com.lowdragmc.entitystudio.runtime.input.InputValueType;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.entitystudio.runtime.input.VanillaInteraction;

/**
 * The keys of the game. The lures are the first three slots of the hotbar, by its keys; the wheel lets the lure down and up,
 * and two keys do for who has none. The oars are the keys one walks with.
 */
public final class Keys {

    /** Throws, strikes, reels. */
    public static final String PULL = "es_examples_fishing_pull";
    /** Lets the lure dance, gives line, and is the hand: boats, counter, message. */
    public static final String HAND = "es_examples_fishing_hand";
    public static final String DEEPER = "es_examples_fishing_deeper";
    public static final String HIGHER = "es_examples_fishing_higher";
    public static final String ALBUM = "es_examples_fishing_album";
    public static final String LEAVE = "es_examples_fishing_leave";

    public static final String CONTEXT = "es_examples_fishing_keys";

    private Keys() {}

    /** Both sides, from common setup. */
    static void register() {
        for (String action : new String[] {PULL, HAND, DEEPER, HIGHER, ALBUM, LEAVE}) {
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
        keys.bind(new InputBinding(KeySpec.vanilla("key.attack"), new InputMappingDef(PULL)));
        keys.bind(new InputBinding(KeySpec.vanilla("key.use"), new InputMappingDef(HAND)));
        keys.bind(new InputBinding(KeySpec.raw("key.keyboard.g"), new InputMappingDef(DEEPER)));
        keys.bind(new InputBinding(KeySpec.raw("key.keyboard.r"), new InputMappingDef(HIGHER)));
        keys.bind(new InputBinding(KeySpec.raw("key.keyboard.b"), new InputMappingDef(ALBUM)));
        keys.bind(new InputBinding(KeySpec.raw("key.keyboard.x"), new InputMappingDef(LEAVE)));
        InputContexts.register(CONTEXT, keys);
    }
}
