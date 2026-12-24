package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.ValueSpace;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.RandomColor;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.AABB;

/**
 * What every fire here is made of, drawn as the dragon's breath is: {@link #tongues}, many over one another, each going
 * up and cooling by itself, and the {@link #fumes} they leave. And the arena's own flames made of them, as Photon
 * effects, whose origin is the middle of the flame's foot.
 */
public final class FlameFx {

    private static final String FOLDER = "flame/";

    /** @param across blocks across its foot, {@code tall} up to where its tallest tongues come apart */
    public record Kind(String name, float across, float tall) {

        public String id() {
            return NS + ":" + FOLDER + name;
        }

        /** The box all of it stays in, whichever way its quads are turned. */
        public AABB reach() {
            float around = 1.2f * Math.max(across, 0.5f * tall);
            return new AABB(-around, -0.3f * tall, -around, around, 1.8f * tall, around);
        }
    }

    /** The names of its emitters. */
    static final List<String> PARTS = List.of("Heart", "Tongues", "Sparks");
    /** Those of them that are fire. */
    static final List<String> BURNING = PARTS.subList(0, 2);

    public static final Kind SMALL = new Kind("small_flame", 2f, 3.2f);
    public static final Kind MIDDLE = new Kind("middle_flame", 2.6f, 4.3f);
    public static final Kind GREAT = new Kind("great_flame", 3.7f, 5.6f);
    static final List<Kind> KINDS = List.of(SMALL, MIDDLE, GREAT);

    private FlameFx() {}

    /** Writes the effects. On the client thread, with the shader where the running game reads it. */
    public static void build() {
        for (Kind kind : KINDS) {
            write(FOLDER + kind.name, standing(kind.across, kind.tall), kind.reach());
        }
    }

    /** A fire that stands where it is for good. */
    static List<ParticleEmitter> standing(float across, float tall) {
        // hardly goes up: with it the flame would come off what it burns on
        ParticleEmitter heart = emitter(PARTS.get(0), 1f, 13, 0f);
        heart.config.setStartLifetime(between(9, 13));
        tongues(heart.config, 0.95f * across, 0.62f * tall, 1.15f);
        stands(heart.config, 0.2f * across, 0.18f * tall);
        DragonFx.rises(heart.config, 0f, 0.2f * tall);

        ParticleEmitter tongues = emitter(PARTS.get(1), 0.6f, 18, 0f);
        tongues.config.setStartLifetime(between(12, 18));
        tongues(tongues.config, 0.72f * across, 0.7f * tall, 1f);
        stands(tongues.config, 0.26f * across, 0.3f * tall);
        DragonFx.rises(tongues.config, 0.5f * tall, 0.95f * tall);

        ParticleEmitter sparks = emitter(PARTS.get(2), 0.12f, 30, 0f);
        ParticleConfig config = sparks.config;
        config.setStartLifetime(between(14, 30));
        embers(config, 0.05f, 0.12f, 2.4f);
        stands(config, 0.3f * across, 0.4f * tall);
        DragonFx.rises(config, 0.4f * tall, 0.9f * tall);
        wander(config, 0.7f, 0.6f);
        return List.of(heart, tongues, sparks);
    }

    /** Has the particles be embers, cooling and going out. */
    static void embers(ParticleConfig config, float least, float most, float bright) {
        config.setStartSize(cube(size(least, most)));
        sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(config, 0xFFFFE8B0, 0xFFFFA040, 0xFFD84018);
        picture(config, "lava/glow", BlendMode.Preset.ADDITIVE, bright, 0f);
    }

    private static void stands(ParticleConfig config, float around, float high) {
        DragonFx.round(config, around, 1f);
        config.shape.setPosition(new NumberFunction3(0, high, 0));
    }

    /**
     * Has the particles be tongues of fire about {@code across} wide and {@code tall} high, facing the camera: whoever
     * makes them says how they go up, the world's way unless they say otherwise, and how long one burns: ten to twenty
     * ticks, or half that for one that is blown.
     */
    static void tongues(ParticleConfig config, float across, float tall, float bright) {
        faces(config, across, tall, 14f);
        float[] squares = {squares(across, 40), squares(tall, 80), 0.85f, bright};
        shader(config, "flame", BlendMode.Preset.ALPHA, Map.of("Flame", squares));
    }

    /** Has the particles be puffs of a fire's smoke about {@code across} wide once they have rolled out, each in 20 to 40 ticks. */
    static void fumes(ParticleConfig config, float across, float thick, float lit) {
        faces(config, across, across, 22f);
        config.rotationOverLifetime.setEnable(true);
        config.rotationOverLifetime.setRoll(between(-30f, 30f));
        float squares = squares(across, 32);
        shader(config, "fumes", BlendMode.Preset.ALPHA, Map.of("Flame", new float[] {squares, squares, thick, lit}));
    }

    /** As fine as the world's own pixels, but no finer than the breath's on what is large. */
    private static float squares(float blocks, int most) {
        return Math.clamp(Math.round(16 * blocks), 14, most);
    }

    private static void faces(ParticleConfig config, float across, float tall, float leans) {
        config.setStartSize(new NumberFunction3(between(0.4f * across, 0.58f * across), between(0.42f * tall, 0.56f * tall),
                NumberFunction.constant(1f)));
        config.setStartRotation(new NumberFunction3(NumberFunction.constant(0f), NumberFunction.constant(0f),
                between(-leans, leans)));
        // not colours: red is how much of its life has gone by, green what each is told apart by
        config.setStartColor(new RandomColor(0xFFFF0000, 0xFFFFFFFF));
        colors(config, 0xFF00FFFF, 0xFFFFFFFF);
        config.velocityOverLifetime.setSpace(ValueSpace.World);
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.Billboard);
        renderer.setSortByDistance(true);
        renderer.setVertexSortingMode(RendererSetting.SortMode.DISTANCE);
        // no share of the view it may not go over: it would shrink as one comes near
        renderer.setMaxParticleSize(0f);
    }
}
