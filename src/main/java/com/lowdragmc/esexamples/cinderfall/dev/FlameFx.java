package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.RandomColor;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * Makes the arena's flames, as Photon effects: a few quads that stay, upright and turned to the camera, on which the
 * shader {@code flame} draws the fire. An effect's origin is the middle of the flame's foot.
 */
public final class FlameFx {

    private static final String FOLDER = "flame/";

    /** Quads to a flame, one behind the other. */
    static final int TONGUES = 3;
    /** How much wider than the flame a quad is, for the tongues that leave its sides. */
    private static final float MARGIN = 1.5f;

    /** @param across blocks across its foot, {@code tall} up to the tip of its tallest tongue */
    public record Kind(String name, float across, float tall) {

        public String id() {
            return NS + ":" + FOLDER + name;
        }

        /** The box all of it stays in, whichever way its quads are turned. */
        public AABB reach() {
            float around = across * (MARGIN / 2 + SPREAD);
            return new AABB(-around, -0.1, -around, around, tall + 0.1, around);
        }
    }

    /** How far off the middle a quad stands, of the flame's width. */
    private static final float SPREAD = 0.17f;

    /** The name of its emitter. */
    static final String PART = "Flame";

    public static final Kind SMALL = new Kind("small_flame", 2f, 3.2f);
    public static final Kind MIDDLE = new Kind("middle_flame", 2.6f, 4.3f);
    public static final Kind GREAT = new Kind("great_flame", 3.7f, 5.6f);
    static final List<Kind> KINDS = List.of(SMALL, MIDDLE, GREAT);

    private FlameFx() {}

    /** Writes the effects. On the client thread, with the shader where the running game reads it. */
    public static void build() {
        for (Kind kind : KINDS) {
            write(FOLDER + kind.name, List.of(flame(kind)), kind.reach());
        }
    }

    private static ParticleEmitter flame(Kind kind) {
        ParticleEmitter emitter = lasting(PART, TONGUES);
        ParticleConfig config = emitter.config;
        // not a colour: where in the noise each starts
        config.setStartColor(new RandomColor(0xFF000000, 0xFFFFFFFF));
        float halfWidth = kind.across * MARGIN / 2;
        float halfHeight = kind.tall / 2;
        config.setStartSize(new NumberFunction3(
                between(0.7f * halfWidth, halfWidth), between(0.7f * halfHeight, halfHeight),
                NumberFunction.constant(1f)));
        Circle foot = new Circle();
        foot.setRadius(kind.across * SPREAD);
        foot.setRadiusThickness(1f);
        config.shape.setShape(foot);
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.VerticalBillboard);
        renderer.setPivot(new Vector3f(0f, 0.5f, 0f));
        // no share of the view it may not go over: it would shrink as one comes near
        renderer.setMaxParticleSize(0f);
        renderer.setSortByDistance(true);
        renderer.setVertexSortingMode(RendererSetting.SortMode.DISTANCE);
        shader(config, "flame", BlendMode.Preset.ALPHA,
                Map.of("Flame", new float[] {kind.across, kind.tall, MARGIN, 0}));
        return emitter;
    }
}
