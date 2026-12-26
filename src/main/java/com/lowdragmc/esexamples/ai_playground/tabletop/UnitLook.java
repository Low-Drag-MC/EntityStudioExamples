package com.lowdragmc.esexamples.ai_playground.tabletop;

import com.lowdragmc.esexamples.ai_playground.tabletop.rules.Role;
import com.lowdragmc.esexamples.ai_playground.tabletop.rules.UnitType;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * What a kind of unit looks like: its model, how tall it is, and what its clips are called. A new model needs the same clip
 * names; when a strike hits is the rules' ({@link UnitType#hitTicks}) and has to be where the clip shows it.
 *
 * @param height in blocks, over which its bar floats
 * @param walkSpeed the ground its walk covers a second, at which its feet do not slide
 */
public record UnitLook(UnitType type, float height, float walkSpeed) {

    /** The blueprint's variables: how fast it goes, whether it carries something, and what it is busy with. */
    public static final String SPEED = "Speed";
    public static final String LADEN = "Laden";
    public static final String BUSY = "Busy";

    /** What a unit is busy with by itself, over and over, as {@link #BUSY} counts it. */
    public enum Busy {
        /** Stands or walks. */
        NOTHING,
        GATHER,
        BUILD,
        CHEER
    }

    /** What a model's own data say of it: a flash as it is hit. */
    public static final int FLASH = 0;

    /** Clips played once. */
    public static final String STRIKE = "strike";
    public static final String DIE = "die";

    /** The cat, and what wakes it a little. */
    public static final ResourceLocation CAT = TabletopExample.id("unit/cat");
    public static final String STIR = "stir";

    /** The object under a worker's bones that shows what it carries, by the goods' name. */
    public static final String LOAD = "load_";

    private static final Map<UnitType, UnitLook> LOOKS = new EnumMap<>(UnitType.class);

    static {
        look(UnitType.ROBOT, 0.38f);
        look(UnitType.SOLDIER, 0.45f);
        look(UnitType.MUSKETEER, 0.43f);
        look(UnitType.CANNON, 0.42f);
        look(UnitType.NUTCRACKER, 0.64f);
        look(UnitType.GATHERER, 0.29f);
        look(UnitType.SWORDMOUSE, 0.37f);
        look(UnitType.SLINGER, 0.34f);
        look(UnitType.RAM, 0.42f);
        look(UnitType.MOUSE_KING, 0.58f);
    }

    private static void look(UnitType type, float height) {
        LOOKS.put(type, new UnitLook(type, height, type.speed));
    }

    public static UnitLook of(UnitType type) {
        return LOOKS.get(type);
    }

    public String name() {
        return type.name().toLowerCase(Locale.ROOT);
    }

    public ResourceLocation prefab() {
        return TabletopExample.id("unit/" + name());
    }

    public boolean carries() {
        return type.role == Role.WORKER;
    }

    /** What it is made to do once, by the clip's name: a montage's reference. */
    public String montage(String clip) {
        return montage(name(), clip);
    }

    public static String montage(String name, String clip) {
        return "file(./ldlib2/assets/" + TabletopExample.NS + "/anim/" + name + "_" + clip + ".es_montage.nbt)";
    }
}
