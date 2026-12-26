package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.esexamples.ai_playground.tabletop.rules.BuildingType;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Goods;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Side;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * What everything but units looks like, by the names of its models. All of them stand on the floor with their origin in the
 * middle of their foot, their front to who looks at the board; what is thrown has its origin in its own middle.
 */
public final class PropLook {

    /** What lies on the floor and is seen from above only: a flat square of one block whose figure a shader draws. */
    public static final String MARK = "mark";
    /** What one unit or building has left: an upright square of one block. */
    public static final String BAR = "bar";
    /** Stands on a camp in the colour of who has it, and where a building sends its units. */
    public static final String FLAG = "flag";
    /** What a building wears that is not there yet. */
    public static final String GHOST = "file(./ldlib2/assets/" + TabletopExample.NS + "/material/ghost.es_material.nbt)";

    /** What a model's own data say of it: a flash as it is hit, how much of it is not built yet, the seconds since it fell. */
    public static final int FLASH = 0;
    public static final int UNBUILT = 1;
    public static final int FALLEN = 2;
    /** How far fire has eaten it; how much it takes on a colour, and which. */
    public static final int BURNS = 3;
    public static final int DYED = 4;
    public static final int DYE = 5;

    /** Where a mark's shader finds what to draw in its square's own data. */
    public static final int MARK_COLOUR = 0;
    public static final int MARK_FIGURE = 4;
    public static final int MARK_PART = 5;
    /** The same for a bar. */
    public static final int BAR_COLOUR = 0;
    public static final int BAR_PART = 4;

    /** The figures a mark can be, each drawn over those before it. */
    public enum Figure {
        /** The base a unit stands on, in its side's colour. */
        BASE,
        /** Round one's own feet: this one is selected. */
        RING,
        /** The same for a building. */
        FRAME,
        /** Runs outwards: go there, strike there. */
        PULSE,
        /** Where a building may stand, or not. */
        SITE,
        /** A camp's floor, as much of its rim lit as somebody has of it. */
        CAMP,
        /** How far something shoots. */
        REACH
    }

    private PropLook() {}

    public static ResourceLocation prefab(String name) {
        return TabletopExample.id("thing/" + name);
    }

    public static String of(Side side, BuildingType type) {
        return side.name().toLowerCase(Locale.ROOT) + "_" + type.name().toLowerCase(Locale.ROOT);
    }

    public static String of(Goods goods) {
        return goods.name().toLowerCase(Locale.ROOT);
    }

    /** What flies from who strikes from afar; {@code by} is null for a building. */
    public static String shot(Side side, @Nullable Role by) {
        return by == Role.SIEGE ? "cannonball" : side == Side.TOYS && by != null ? "bullet" : "pebble";
    }

    /** How high over the floor a building's bar floats. */
    public static float height(BuildingType type) {
        return switch (type) {
            case KEEP -> 1.95f;
            case BARRACKS -> 1.25f;
            case WORKSHOP -> 1.0f;
            case TOWER -> 1.65f;
            case SUPPLY -> 0.5f;
        };
    }

    /** From where a building shoots. */
    public static float muzzle(BuildingType type) {
        return type == BuildingType.KEEP ? 1.25f : 1.45f;
    }

    /** Every model that stands alone, for who makes the files. */
    public static List<String> all() {
        List<String> all = new ArrayList<>();
        for (Side side : Side.values()) {
            for (BuildingType type : BuildingType.values()) {
                all.add(of(side, type));
            }
        }
        for (Goods goods : Goods.values()) {
            all.add(of(goods));
        }
        all.addAll(List.of(FLAG, "camp", "book", "block", "ball", "crayon", "bullet", "pebble", "cannonball"));
        return all;
    }
}
