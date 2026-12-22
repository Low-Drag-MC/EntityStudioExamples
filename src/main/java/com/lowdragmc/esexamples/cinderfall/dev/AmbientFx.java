package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.List;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * Makes what floats in the arena's air, as Photon effects: {@link #AIR}, embers off the lava lake and ash coming down
 * over the whole of it, its origin the middle of the battle floor; and {@link #FIRE_SPARKS}, off one of the great fires.
 */
public final class AmbientFx {

    private static final String FOLDER = "ambient/";

    /** An effect: its name, its emitters, and the box all of it stays in. */
    public record Effect(String name, List<String> parts, AABB reach) {

        public String id() {
            return FxParts.NS + ":" + FOLDER + name;
        }
    }

    public static final Effect AIR = new Effect(
            "air", List.of("Lake embers", "Floor embers", "Ash"), new AABB(-68, -12, -68, 68, 42, 68));
    public static final Effect FIRE_SPARKS =
            new Effect("fire_sparks", List.of("Sparks"), new AABB(-10, -4, -10, 10, 18, 10));

    /** Blocks from the middle of the floor to where the lake can be seen, and to the cliffs. */
    private static final float SHORE = 25f;
    private static final float CLIFFS = 52f;

    private AmbientFx() {}

    /** Writes the textures and the effects. On the client thread. */
    public static void build() {
        texture(FOLDER + "ember", 32, 32, FxParts::glow);
        texture(FOLDER + "ash", 128, 32, FxParts::flakes);
        write(FOLDER + AIR.name, List.of(lakeEmbers(), floorEmbers(), ash()), AIR.reach);
        write(FOLDER + FIRE_SPARKS.name, List.of(sparks()), FIRE_SPARKS.reach);
    }

    /** Carried up off the lake, all round the floor. */
    private static ParticleEmitter lakeEmbers() {
        ParticleEmitter emitter = emitter("Lake embers", 1.5f, 260, 0f);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(110, 260));
        config.setStartSize(cube(size(0.3f, 0.75f)));
        Circle ring = new Circle();
        ring.setRadius(CLIFFS);
        ring.setRadiusThickness(1 - SHORE / CLIFFS);
        config.shape.setShape(ring);
        config.shape.setPosition(new NumberFunction3(0f, -8.6f, 0f));
        rise(config, 0.8f, 2.6f);
        wander(config, 1.1f, 0.12f);
        glowing(config);
        return emitter;
    }

    /** A few that have drifted in over the floor. */
    private static ParticleEmitter floorEmbers() {
        ParticleEmitter emitter = emitter("Floor embers", 1f, 200, 0f);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(90, 200));
        config.setStartSize(cube(size(0.18f, 0.45f)));
        box(config, new Vector3f(0, 5f, 0), new Vector3f(2 * SHORE, 9f, 2 * SHORE));
        rise(config, 0.1f, 0.7f);
        wander(config, 0.9f, 0.2f);
        glowing(config);
        return emitter;
    }

    /** Flakes of ash coming down, turning over. */
    private static ParticleEmitter ash() {
        ParticleEmitter emitter = emitter("Ash", 1.4f, 280, 0f);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(150, 280));
        config.setStartSize(cube(size(0.13f, 0.32f)));
        config.setStartRotation(new NumberFunction3(between(0f, 360f), between(0f, 360f), between(0f, 360f)));
        config.rotationOverLifetime.setEnable(true);
        config.rotationOverLifetime.setYaw(NumberFunction.constant(0f));
        config.rotationOverLifetime.setRoll(between(-60f, 60f));
        box(config, new Vector3f(0, 14f, 0), new Vector3f(84f, 20f, 84f));
        rise(config, -0.9f, -0.35f);
        wander(config, 0.8f, 0.15f);
        colors(config, 0x00605A58, 0xE0605A58, 0xE04C4644, 0x004C4644);
        FxParts.sheet(config, 4);
        picture(config, FOLDER + "ash", BlendMode.Preset.ALPHA, 1f, 0f);
        return emitter;
    }

    /** Thrown up out of a fire some six blocks across. */
    private static ParticleEmitter sparks() {
        ParticleEmitter emitter = emitter("Sparks", 0.75f, 60, 0f);
        ParticleConfig config = emitter.config;
        config.setStartSpeed(between(1.6f, 4.2f));
        config.setStartLifetime(between(22, 60));
        config.setStartSize(cube(size(0.2f, 0.5f)));
        box(config, new Vector3f(0, 0f, 0), new Vector3f(5f, 2.5f, 3f));
        wander(config, 1.6f, 0.45f);
        sizes(config, curve(0f, 1f, 0f, 0.4f, 0.1f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(config, 0xFFFFF0B0, 0xFFFFA840, 0xFFE84818);
        streak(config, 0.05f);
        picture(config, FOLDER + "ember", BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        return emitter;
    }

    /** Up at a speed of its own, blocks a second. */
    private static void rise(ParticleConfig config, float slowest, float fastest) {
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(
                NumberFunction.constant(0f), between(slowest, fastest), NumberFunction.constant(0f)));
    }

    /** An ember: comes up, flickers, dies down red. */
    private static void glowing(ParticleConfig config) {
        sizes(config, curve(0f, 1f,
                0f, 0f, 0.08f, 1f, 0.2f, 0.6f, 0.3f, 1f, 0.42f, 0.7f, 0.55f, 1f, 0.65f, 0.55f, 0.75f, 0.9f, 1f, 0f));
        colors(config, 0xFFFFA040, 0xFFFF7A1C, 0xFFFF5A10, 0xFFC02C08);
        // added to a noon sky they would be white, like snow
        picture(config, FOLDER + "ember", BlendMode.Preset.ALPHA, 1.9f, 0f);
    }
}
