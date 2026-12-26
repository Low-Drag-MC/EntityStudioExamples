package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** The lights that come and go in a room. The materials know {@link RoomLook#LIGHTS} at once: the strongest near the eye are it. */
final class Lights {

    /** @param reach blocks to where nothing of it is left */
    private record Light(Vector3f at, float reach, Vector3f dye, float strength) {}

    private static final class Flash {
        final Vector3f at;
        final Vector3f dye;
        final float reach;
        final float strength;
        final float lasts;
        float age;

        Flash(Vector3f at, Vector3f dye, float reach, float strength, float lasts) {
            this.at = at;
            this.dye = dye;
            this.reach = reach;
            this.strength = strength;
            this.lasts = lasts;
        }
    }

    private final List<Flash> flashes = new ArrayList<>();
    private final List<Light> now = new ArrayList<>();

    /** One that is there in this frame. {@code at} is in the room. */
    void shine(Vector3d at, int rgb, float reach, float strength) {
        now.add(new Light(new Vector3f().set(at), reach, Colours.light(rgb), strength));
    }

    /** One that is there at once, and gone again in {@code lasts} seconds. */
    void flash(Vector3d at, int rgb, float reach, float strength, float lasts) {
        flashes.add(new Flash(new Vector3f().set(at), Colours.light(rgb), reach, strength, lasts));
    }

    void frame(float seconds, Vector3d eye, Board board) {
        flashes.removeIf(flash -> (flash.age += seconds) >= flash.lasts);
        for (Flash flash : flashes) {
            float left = 1f - flash.age / flash.lasts;
            now.add(new Light(flash.at, flash.reach, flash.dye, flash.strength * left * left));
        }
        now.sort(Comparator.comparingDouble(
                light -> -light.strength * light.reach / (4 + eye.distance(light.at.x, light.at.y, light.at.z))));
        int row = RoomLook.Board.LIGHT.row();
        for (int i = 0; i < RoomLook.LIGHTS; i++) {
            if (i < now.size()) {
                Light light = now.get(i);
                board.set(row + 2 * i, light.at.x, light.at.y, light.at.z, light.reach);
                board.set(row + 2 * i + 1, light.dye.x, light.dye.y, light.dye.z, light.strength);
            } else {
                board.set(row + 2 * i + 1, 0f, 0f, 0f, 0f);
            }
        }
        now.clear();
    }
}
