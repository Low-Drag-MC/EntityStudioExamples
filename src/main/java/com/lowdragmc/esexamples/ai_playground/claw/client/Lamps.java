package com.lowdragmc.esexamples.ai_playground.claw.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook;
import com.lowdragmc.esexamples.ai_playground.claw.ClawLook.Row;
import com.lowdragmc.esexamples.ai_playground.claw.Place;
import com.lowdragmc.esexamples.ai_playground.claw.rules.Happening;
import com.lowdragmc.esexamples.ai_playground.claw.sim.Machine;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * How an arcade's lamps burn, for all its materials to read ({@link ClawLook.Row}). None of them flashes more than twice a
 * second, however wild it gets: more often than three times could harm who is sensitive to it.
 */
final class Lamps {

    /** What is going on, as far as the lamps show it. */
    enum Scene { IDLE, PLAYS, CHEERS, TILTED, WON, BROKE }

    /** From a small lamp's one turn to the next in a second. */
    private static final float SLOW = 0.7f;
    private static final float FAST = 5f;
    private static final float FLASHES = 1.6f;
    /** A picture of a cabinet's screen is on for so long. */
    private static final float PICTURE = 0.22f;

    private static int made;

    private final Place place;
    private final Slate.Numbers board;
    private final Slate.Heights heap;

    private float time;
    private float run;
    private float chase;
    private float flash;
    private float inside = 1f;
    private float room = 1f;
    private float shelf = 0.6f;
    private float wild;
    private final Vector3f word = new Vector3f(colour(Happening.NONE));
    private float knock;
    private float worded = 1f;

    Lamps(Place place) {
        this.place = place;
        int number = made++;
        board = new Slate.Numbers("lamps", number, Row.COUNT);
        heap = new Slate.Heights("heap", number, ClawLook.HEAP_PLACES);
        Heap.clear(heap.heights);
        heap.write();
        Mips.readAll();
    }

    /** What is drawn by {@code tree} is lit by these from now on. */
    void show(ESObject tree) {
        List<MeshRendererBase> meshes = new ArrayList<>();
        tree.getComponentsInChildren(MeshRendererBase.class, meshes);
        for (MeshRendererBase mesh : meshes) {
            mesh.setTextureParameterValueOnMaterials(ClawLook.BOARD, board.binding);
            mesh.setTextureParameterValueOnMaterials(ClawLook.HEAP, heap.binding);
        }
    }

    /** The heap as it lies now. */
    void heaped(Iterable<Playback.Toy> toys) {
        Heap.clear(heap.heights);
        toys.forEach(toy -> Heap.add(heap.heights, toy.pose));
        heap.write();
    }

    /** How high what a claw at this place would come down on is, from the machine's floor. */
    float highest(float x, float z) {
        return Heap.at(heap.heights, x, z, 0.05f);
    }

    /** A blow: the tubes in the machine lose hold for a moment. */
    void knocked(float strength) {
        knock = Math.max(knock, strength);
    }

    /** The colour of the name as others take it, and how bright it is. */
    int word() {
        return 0xFF000000 | part(word.x) << 16 | part(word.y) << 8 | part(word.z);
    }

    float wordBright() {
        return worded;
    }

    private static int part(float x) {
        return (int) (255 * Math.pow(Math.clamp(x, 0f, 1f), 1 / 2.2));
    }

    /** What the light of the arcade's name is dyed. */
    static Vector3f colour(Happening happening) {
        return switch (happening) {
            case NONE -> new Vector3f(1f, 0.10f, 0.36f);
            case SLIPPERY -> new Vector3f(0.06f, 0.42f, 1f);
            case MAGNET -> new Vector3f(0.52f, 0.14f, 1f);
            case TURNTABLE -> new Vector3f(0.10f, 1f, 0.34f);
            case CAPSULE -> new Vector3f(1f, 0.58f, 0.06f);
        };
    }

    /**
     * @param stands how many of the shelf's places are taken, 0 to 1
     * @param head where Clutch's head is, in the machine's space
     * @param marks how strong the ring is where it would come down
     */
    void frame(Scene scene, Happening happening, float stands, Vector3f head, float marks, float seconds) {
        time += seconds;
        float part = 1f - (float) Math.exp(-5f * seconds);
        boolean won = scene == Scene.WON;
        boolean plays = scene == Scene.PLAYS || scene == Scene.CHEERS || happening != Happening.NONE;
        run += seconds * (won || scene == Scene.CHEERS ? FLASHES : happening != Happening.NONE ? FAST : plays ? 2.4f : SLOW);
        chase += ((plays && !won ? 1f : 0f) - chase) * part;
        flash += ((won || scene == Scene.CHEERS ? 1f : 0f) - flash) * part;
        inside += (switch (scene) {
            case TILTED -> 0.30f;
            case BROKE -> 0.42f;
            case WON -> 1.12f;
            default -> 1f;
        } - inside) * part;
        room += ((scene == Scene.TILTED ? 0.75f : 1f) - room) * part;
        shelf += ((won ? 1.35f : 0.55f + 0.45f * stands) - shelf) * part;
        wild += ((won ? 1f : 0f) - wild) * part;
        knock = Math.max(0f, knock - 1.8f * seconds);
        Vector3f to = scene == Scene.TILTED ? new Vector3f(1f, 0.03f, 0.02f) : colour(happening);
        if (won) {
            // through all the colours, one after the other
            double turn = time * 1.1;
            to.set(wave(turn), wave(turn + 2.1), wave(turn + 4.2));
        }
        word.lerp(to, part);

        float blink = scene == Scene.TILTED ? 0.25f + 0.75f * smooth((float) Math.sin(time * Math.PI * 2 * 1.4)) : 1f;
        float loose = 1f - 0.45f * knock * (0.5f + 0.5f * (float) Math.sin(time * 31f));
        float breath = 0.94f + 0.06f * (float) Math.sin(time * 1.7f);
        float tired = scene == Scene.BROKE ? 0.35f + 0.25f * smooth((float) Math.sin(time * 2.3f) + (float) Math.sin(time * 5.1f)) : 1f;
        worded = blink * breath * tired;
        float in = inside * loose;

        board.set(Row.WHERE.ordinal(), (float) place.origin().x, (float) place.origin().y, (float) place.origin().z, 1f);
        Vector3f right = place.turned().transform(new Vector3f(1f, 0f, 0f));
        // a turn about up by w takes x to (cos w, 0, -sin w)
        board.set(Row.TURN.ordinal(), right.x, -right.z, time, 1f);
        set(Row.WARM, 2.23f, 1.38f, 0.67f, room);
        set(Row.INSIDE, 9.55f, 8.60f, 7.05f, in);
        float named = 2.86f * worded;
        board.set(Row.NAME.ordinal(), (word.x * 0.9f + 0.10f) * named, (word.y * 0.9f + 0.10f) * named, (word.z * 0.9f + 0.10f) * named, worded);
        set(Row.SHELF, 3.6f, 2.75f, 2.05f, shelf);
        set(Row.LEFT, 2.5f, 2.35f, 3.3f, 1f);
        float planet = 0.92f + 0.08f * (float) Math.sin(time * 0.9f);
        board.set(Row.TUBES.ordinal(), worded, (0.95f + 0.05f * (float) Math.sin(time * 2.3f)) * tired, tired * (scene == Scene.PLAYS ? 1.25f : 1f), planet);
        board.set(Row.TUBES_TOO.ordinal(), 0.95f, shelf, 1f, (float) Math.floor(time / PICTURE) % 8);
        board.set(Row.WORD.ordinal(), word.x, word.y, word.z, 1f);
        float small = scene == Scene.TILTED ? 0.12f : tired;
        set(Row.LAMPS, 5.2f, 3.5f, 1.7f, small);
        board.set(Row.RUN.ordinal(), run, chase, flash, wild);
        board.set(Row.HEAD.ordinal(), head.x, head.y + Machine.FLOOR, head.z, 0.10f);
        board.set(Row.RING.ordinal(), 1f, 0.72f, 0.22f, marks);
        board.write();
    }

    private static float smooth(float wave) {
        float x = Math.clamp(0.5f + 0.5f * wave, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    private static float wave(double turn) {
        float x = 0.5f + 0.5f * (float) Math.sin(turn);
        return 0.06f + 0.94f * x * x;
    }

    private void set(Row row, float r, float g, float b, float bright) {
        board.set(row.ordinal(), r * bright, g * bright, b * bright, bright);
    }

    void gone() {
        board.gone();
        heap.gone();
    }
}
