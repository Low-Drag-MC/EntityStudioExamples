package com.lowdragmc.esexamples.shop;

import com.lowdragmc.esexamples.shop.rules.Good;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/**
 * Where everything is in the shop, in blocks: x to the right of who looks out of the door, y up from the ground, the door
 * towards +z. The model is made to the same numbers by {@code tools/shop/shop.py}.
 */
public final class ShopRoom {

    public static final ResourceLocation SHOP = ShopExample.id("shop");
    public static final ResourceLocation KEEPER = ShopExample.id("keeper");
    /** The keeper's words, over its head. */
    public static final String BUBBLE = ShopExample.NS + ":bubble";
    /** What {@link #CUSTOMER} shows. */
    public static final String LIST = ShopExample.NS + ":list";

    /** What a customer on an errand wears: their list on the screen. */
    public static final ResourceLocation CUSTOMER = ShopExample.id("customer");

    public static final float FLOOR = 0.15f;
    /** The room's radius, and the stump's. */
    public static final float INSIDE = 5.4f;
    public static final float OUTSIDE = 6.3f;
    public static final float WALL_HIGH = 5f;
    /** Half the door's width, and its height. */
    public static final float DOOR_HALF = 2.2f;
    public static final float DOOR_HIGH = 4.05f;

    /** The counter is an arc about this place, open at its left end. */
    public static final float COUNTER_Z = -5f;
    public static final float COUNTER_NEAR = 2.75f;
    public static final float COUNTER_FAR = 3.45f;
    public static final float COUNTER_TURN = (float) Math.toRadians(46);
    public static final float COUNTER_TOP = 1.10f;

    /** Where a good stands to be haggled over. */
    public static final Vector3f ON_COUNTER = new Vector3f(0.05f, COUNTER_TOP, -1.88f);
    public static final Vector3f BELL = new Vector3f(-0.78f, COUNTER_TOP, -1.78f);
    public static final Vector3f CANDLE = new Vector3f(0.92f, 1.155f, -1.86f);
    /** How tall the candle is when it is lit. */
    public static final float CANDLE_HIGH = 0.43f;
    /** Where the sign beside the door hangs: it turns there. */
    public static final Vector3f SIGN = new Vector3f(0f, 3.94f, 6.05f);
    public static final Vector3f COINS = new Vector3f(-0.431f, 1.116f, -1.728f);
    public static final Vector3f STOVE = new Vector3f(3.35f, FLOOR, -3.35f);
    public static final Vector3f CHIMNEY = new Vector3f(3.43f, 9.55f, -3.40f);

    /** The keeper's own place, facing the counter. */
    public static final Vector3f HOME = new Vector3f(0f, FLOOR, -2.95f);
    public static final Vector3f DOOR = new Vector3f(0f, FLOOR, 6.2f);
    public static final Vector3f BEFORE_DOOR = new Vector3f(0f, 0.1f, 8.4f);
    /** The water in the trough: its middle. */
    public static final Vector3f TROUGH = new Vector3f(4.6f, 0.80f, 7.4f);

    /** Beyond this from the middle one is out of the shop for good. */
    public static final float AWAY = 15f;

    /** A place on a shelf: where a good's foot is and which way it looks. */
    public record Spot(Vector3f at, float yaw) {

        /** Whether the keeper has to fly up to it. */
        public boolean isHigh() {
            return at.y > 1.5f;
        }

        /** Whether it is on the wall behind the counter. */
        public boolean isBehindCounter() {
            return at.z < -4f;
        }
    }

    private static final Map<Good, Spot> SHELVES = new EnumMap<>(Good.class);

    static {
        side(Good.BREAD, -1, 0, 1.05f);
        side(Good.JAM, -1, 1, 1.05f);
        side(Good.CHEESE, -1, 0, 1.95f);
        side(Good.TEAPOT, -1, 1, 1.95f);
        side(Good.BLANKET, 1, 0, 1.05f);
        side(Good.BOOTS, 1, 1, 1.05f);
        side(Good.DUCK, 1, 0, 1.95f);
        side(Good.FIREFLIES, 1, 1, 1.95f);
        back(Good.POTION, -1, 2.0f);
        back(Good.CLOCK, 1, 2.0f);
        back(Good.CRYSTAL, -1, 3.0f);
        back(Good.ASTROLABE, 1, 3.0f);
    }

    private ShopRoom() {}

    private static void side(Good good, int side, int nearDoor, float high) {
        SHELVES.put(good, new Spot(new Vector3f(side * 4.72f, high, nearDoor * 1.2f), side * (float) Math.PI / 2));
    }

    private static void back(Good good, int side, float high) {
        SHELVES.put(good, new Spot(new Vector3f(side * 0.70f, high, -4.85f), (float) Math.PI));
    }

    /** The prefab of {@code good}: it stands on its foot and looks along -z. */
    public static ResourceLocation good(Good good) {
        return ShopExample.id("good/" + good.id());
    }

    /** The object in it that shows its flaw at one of its places. */
    public static String flaw(int spot) {
        return "flaw" + spot;
    }

    /** The object in the middle of that place: the import leaves every part of a model at the model's own origin. */
    public static String flawMiddle(int spot) {
        return "flaw_middle" + spot;
    }

    public static Spot shelf(Good good) {
        return SHELVES.get(good);
    }

    /** Whether {@code at} is under the roof, not only before the door. */
    public static boolean isInside(Vector3f at) {
        return Math.hypot(at.x, at.z) < OUTSIDE && at.y < 9f && at.y > -1f;
    }

    /** Whether {@code at} is where the customers are: before the counter. */
    public static boolean isBeforeCounter(Vector3f at) {
        return isInside(at) && Math.hypot(at.x, at.z - COUNTER_Z) > COUNTER_FAR;
    }

    /** Whether the stump's wall is not between {@code from} and {@code to}: the only way through it is the door. */
    public static boolean isOpenBetween(Vector3f from, Vector3f to) {
        boolean in = Math.hypot(from.x, from.z) < INSIDE;
        if (in == Math.hypot(to.x, to.z) < INSIDE) {
            // both in the room, or both before it: round about a round house one does not see either
            return in || !passes(from, to, INSIDE);
        }
        Vector3f way = new Vector3f(to).sub(from);
        Vector3f inside = in ? from : to;
        Vector3f outwards = in ? way : new Vector3f(way).negate();
        // where the line leaves the room
        float a = outwards.x * outwards.x + outwards.z * outwards.z;
        float b = inside.x * outwards.x + inside.z * outwards.z;
        float c = inside.x * inside.x + inside.z * inside.z - INSIDE * INSIDE;
        float t = (float) ((-b + Math.sqrt(Math.max(0f, b * b - a * c))) / Math.max(1e-6f, a));
        float x = inside.x + outwards.x * t;
        float y = inside.y + outwards.y * t;
        float z = inside.z + outwards.z * t;
        return z > 0f && Math.abs(x) < DOOR_HALF && y < DOOR_HIGH;
    }

    private static boolean passes(Vector3f from, Vector3f to, float radius) {
        float x = to.x - from.x;
        float z = to.z - from.z;
        float t = Math.clamp(-(from.x * x + from.z * z) / Math.max(1e-6f, x * x + z * z), 0f, 1f);
        return Math.hypot(from.x + x * t, from.z + z * t) < radius;
    }

    /** The keeper's way on foot out from behind the counter, through its open end. */
    public static List<Vector3f> hatch() {
        return List.of(new Vector3f(-2.15f, FLOOR, -3.80f), new Vector3f(-3.50f, FLOOR, -2.40f));
    }
}
