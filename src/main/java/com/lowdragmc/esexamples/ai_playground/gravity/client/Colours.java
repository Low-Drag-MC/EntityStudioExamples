package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import java.util.ArrayList;
import java.util.List;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** The colours of what shines, and giving them to it. */
final class Colours {

    static final int PULSE = 0x5FE4FF;
    static final int ORB = 0x74F060;
    static final int TETHER = 0xFFC24A;
    static final int FOE = 0xFF6A2A;
    static final int TEA = 0xFF9A3A;
    static final int HIT = 0xFFF4E0;
    static final int GOLD = 0xFFC65C;
    static final int HARM = 0xFF3A2A;

    private Colours() {}

    static int of(Weapon weapon) {
        return switch (weapon) {
            case PULSE -> PULSE;
            case ORB -> ORB;
            case TETHER -> TETHER;
        };
    }

    /** All that glows under {@code root}: what shines, what is round it, and what is only lit from within. */
    static List<MeshRendererBase> glows(@Nullable ESObject root) {
        List<MeshRendererBase> found = new ArrayList<>();
        if (root != null) {
            root.getComponentsInChildren(MeshRendererBase.class, found);
            found.removeIf(mesh -> !mesh.owner().name().equals(Parts.GLOW) && !mesh.owner().name().equals(Parts.HALO));
        }
        return found;
    }

    /** @param strength how brightly it glows where it can: 1 is as made, 4 the most */
    static void paint(List<MeshRendererBase> glows, int rgb, float strength) {
        Vector4f colour = new Vector4f(part(rgb >> 16), part(rgb >> 8), part(rgb), strength);
        for (MeshRendererBase glow : glows) {
            glow.setColorParameterValueOnMaterials(RoomLook.TINT, colour);
            glow.setColorParameterValueOnMaterials(RoomLook.DYE, colour);
        }
    }

    /** As a light has it: the room's materials reckon in how much light there is, not in how bright it looks. */
    static Vector3f light(int rgb) {
        return new Vector3f(linear(rgb >> 16), linear(rgb >> 8), linear(rgb));
    }

    /** Mixed with white by {@code white}, 0 to 1. */
    static int paler(int rgb, float white) {
        int mixed = 0;
        for (int at = 0; at < 24; at += 8) {
            int part = rgb >> at & 255;
            mixed |= Math.round(part + (255 - part) * white) << at;
        }
        return mixed;
    }

    private static float linear(int colour) {
        return (float) Math.pow(part(colour), 2.2);
    }

    static float part(int colour) {
        return (colour & 255) / 255f;
    }
}
