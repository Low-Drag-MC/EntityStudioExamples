package com.lowdragmc.esexamples.ai_playground.band.client;

import com.lowdragmc.esexamples.ai_playground.band.BandExample;
import com.lowdragmc.esexamples.ai_playground.band.rules.Note;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** The keys of a show: one for each string, and one for the great croak. They are the player's to choose; the arrows always do too. */
final class BandKeys {

    private static final String GROUP = "key.categories." + BandExample.NS;

    static final List<KeyMapping> LANES = List.of(
            key("string1", GLFW.GLFW_KEY_D), key("string2", GLFW.GLFW_KEY_F), key("string3", GLFW.GLFW_KEY_J), key("string4", GLFW.GLFW_KEY_K));
    static final KeyMapping CROAK = key("croak", GLFW.GLFW_KEY_SPACE);
    private static final List<Integer> ARROWS = List.of(GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_RIGHT);

    private BandKeys() {}

    private static KeyMapping key(String name, int key) {
        return new KeyMapping("key." + BandExample.NS + "." + name, KeyConflictContext.GUI, InputConstants.Type.KEYSYM, key, GROUP);
    }

    static void register(RegisterKeyMappingsEvent event) {
        LANES.forEach(event::register);
        event.register(CROAK);
    }

    /** Which string a key is for, or -1. */
    static int lane(int key, int scan) {
        for (int lane = 0; lane < Note.LANES; lane++) {
            if (LANES.get(lane).matches(key, scan)) {
                return lane;
            }
        }
        return ARROWS.indexOf(key);
    }
}
