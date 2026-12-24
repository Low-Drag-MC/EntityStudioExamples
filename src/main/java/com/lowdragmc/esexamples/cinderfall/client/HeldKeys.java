package com.lowdragmc.esexamples.cinderfall.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * The movement keys as they are held this moment. A move begins between two ticks, and the body has only been told the
 * keys of the last one: a dodge pressed together with its way would go the way of a moment ago.
 */
public final class HeldKeys {

    /** No movement key is held, or they cancel out. */
    public static final int NONE = -1;

    private HeldKeys() {}

    /** The way the keys push this client's player, by eighths from ahead round to the right; {@link #NONE} for none. */
    public static int way() {
        Options keys = Minecraft.getInstance().options;
        int ahead = held(keys.keyUp) - held(keys.keyDown);
        int right = held(keys.keyRight) - held(keys.keyLeft);
        if (ahead == 0 && right == 0) {
            return NONE;
        }
        return Math.floorMod((int) Math.round(Math.atan2(right, ahead) / (Math.PI / 4)), 8);
    }

    private static int held(KeyMapping key) {
        return key.isDown() ? 1 : 0;
    }
}
