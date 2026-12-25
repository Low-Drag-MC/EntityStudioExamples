package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.between;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.box;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.colors;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.cube;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.curve;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.emitter;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.flow;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.lying;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.mesh;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.once;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.picture;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.shader;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.size;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.sizes;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.streak;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.tumbles;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.wander;
import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.write;

import com.lowdragmc.esexamples.cinderfall.EclipseComponent;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * The effects of the blade's skill ({@code BladeEclipse}), in the ink and crimson of the art's slash: the crescent that
 * flies, what it sheds, what it does to what it stays in, and the light going out where the two meet.
 *
 * <p>The crescent and its wake are meshes, their insides drawn by shaders of their own: ahead is +z, tip to tip is x. It
 * leans back out of the way it goes by {@link #LEAN}, so that who sent it sees its face and not its edge.
 */
final class EclipseFx {

    private static final String FOLDER = "zuijin/";
    static final String GATHER = "crescent_gather";
    static final String CRESCENT = "crescent";
    static final String EMBERS = "crescent_embers";
    static final String BITES = "crescent_bites";
    static final String ECLIPSE = "eclipse";

    private static final String GLOW = "lava/glow";
    private static final String ASH = "ambient/ash";

    // ---- the crescent, blocks and degrees

    private static final float RADIUS = 2.35f;
    private static final float HALF_ARC = 104f;
    private static final float LEAN = 50f;
    private static final float WIDTH = 1.25f;
    /** Its torn side is so far behind the side that cuts. */
    private static final float SWEPT = 0.9f;

    private static final float DROPPED = 0.35f;
    private static final float WAKE = 4.2f;

    private static final int ACROSS = 40;
    private static final int[] SPARKS = {0xFFFFE6DC, 0xFFFF3A50, 0xFFB40A1E};

    private EclipseFx() {}

    /** Writes them and their meshes. On the client thread, the shaders where the running game reads them. */
    static void build() {
        mesh(FOLDER + CRESCENT, sheet(8, 0f, 1f, 0f));
        mesh(FOLDER + "crescent_wake", sheet(14, 0.45f, 0.45f, WAKE));
        ParticleEmitter wake = lying(EclipseComponent.DRAWN[1], FOLDER + "crescent_wake");
        colors(wake.config, 0xFF000000, 0xFF000000);
        shader(wake.config, "crescent_wake", BlendMode.Preset.ALPHA, Map.of());
        ParticleEmitter blade = lying(EclipseComponent.DRAWN[0], FOLDER + CRESCENT);
        colors(blade.config, 0xFF000000, 0xFF000000);
        shader(blade.config, "crescent", BlendMode.Preset.ALPHA, Map.of());
        blade.config.renderer.setOrderInLayer(1);
        write(FOLDER + CRESCENT, List.of(wake, blade), reach(8f));
        gather();
        embers();
        bites();
        eclipse();
    }

    /** The middle of the blade, in the space of the blade's effects ({@code BLADE_FX_ORIGIN}). */
    private static final Vector3f MIDDLE = new Vector3f(1.15f, 0.33f, 0f);

    /** Ink and light drawn in to the blade from all round it, before it is swung. */
    private static void gather() {
        ParticleEmitter light = drawnIn("Light", 14f);
        ParticleConfig config = light.config;
        config.setStartSize(cube(size(0.08f, 0.2f)));
        colors(config, 0x00FF2A40, 0xFFFF3A50, 0xFFFFD8CC);
        streak(config, 0.10f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.8f, 0f);

        ParticleEmitter ink = drawnIn("Ink", 10f);
        config = ink.config;
        config.setStartSize(cube(size(0.16f, 0.4f)));
        colors(config, 0x00120810, 0xF0120810, 0xFF3A0610);
        streak(config, 0.12f);
        picture(config, GLOW, BlendMode.Preset.ALPHA, 1f, 0f);
        write(FOLDER + GATHER, List.of(ink, light), reach(4f));
    }

    private static ParticleEmitter drawnIn(String name, float perTick) {
        ParticleEmitter emitter = flow(name, perTick, 0, 3, 4);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(3, 4));
        config.setStartSpeed(between(-10f, -7f));
        Sphere round = new Sphere();
        round.setRadius(1.9f);
        round.setRadiusThickness(0.4f);
        config.shape.setShape(round);
        config.shape.setPosition(new NumberFunction3(MIDDLE.x, MIDDLE.y, MIDDLE.z));
        sizes(config, curve(0f, 1f, 0f, 0.3f, 0.4f, 1f, 1f, 0.4f));
        return emitter;
    }

    private static AABB reach(float far) {
        return new AABB(-far, -far, -far, far, far, far);
    }

    /**
     * Rows of the crescent from tip to tip, {@code first} of the way in from the side that cuts to {@code last}, and
     * drawn out {@code behind} blocks along the way it came.
     */
    private static FxParts.Grid sheet(int rows, float first, float last, float behind) {
        float sin = (float) Math.sin(Math.toRadians(LEAN));
        float cos = (float) Math.cos(Math.toRadians(LEAN));
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int row = 0; row <= rows; row++) {
            float v = (float) row / rows;
            float in = first + (last - first) * v;
            for (int i = 0; i <= ACROSS; i++) {
                float u = (float) i / ACROSS;
                double angle = Math.toRadians((u - 0.5f) * 2 * HALF_ARC);
                float middle = (float) Math.max(0, Math.cos(angle * 90 / HALF_ARC));
                float radius = RADIUS - WIDTH * (float) Math.pow(middle, 0.7) * in;
                float aside = radius * (float) Math.sin(angle);
                float ahead = radius * (float) Math.cos(angle);
                float narrower = behind > 0 ? 1 - 0.45f * v : 1f;
                float waves = behind > 0 ? 0.10f * v * (float) Math.sin(v * 5 + u * 6) : 0f;
                points.add(new Vector3f(
                        aside * narrower,
                        (ahead * sin - DROPPED) * narrower + waves,
                        (ahead - 0.6f * RADIUS) * cos
                                - SWEPT * middle * in * in
                                - behind * v * (0.35f + 0.65f * middle)));
                uvs.add(new float[] {u, v});
            }
        }
        return new FxParts.Grid(ACROSS, points, uvs);
    }

    /** Left in the air behind it as it goes. */
    private static void embers() {
        ParticleEmitter embers = shed("Embers", 5f, 14);
        ParticleConfig config = embers.config;
        config.setStartLifetime(between(6, 14));
        config.setStartSpeed(between(0f, 1.4f));
        config.setStartSize(cube(size(0.05f, 0.15f)));
        wander(config, 0.8f, 0.6f);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.5f, 0.7f, 1f, 0f));
        colors(config, SPARKS);
        streak(config, 0.10f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.4f, 0f);

        ParticleEmitter ash = shed("Ash", 2f, 18);
        flakes(ash.config, 0.10f, 0.26f);
        ash.config.setStartLifetime(between(9, 18));
        ash.config.setStartSpeed(between(0f, 0.9f));
        write(FOLDER + EMBERS, List.of(ash, embers), reach(10f));
    }

    private static ParticleEmitter shed(String name, float perTick, int lifetime) {
        ParticleEmitter emitter = emitter(name, perTick, lifetime, 0f);
        ParticleConfig config = emitter.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        box(config, new Vector3f(0f, 0.5f, -0.4f), new Vector3f(3.4f, 1.2f, 0.3f));
        return emitter;
    }

    /** Torn off what it goes round in: thrown out on all sides, for as long as it does. */
    private static void bites() {
        ParticleEmitter sparks = emitter("Sparks", 9f, 9, 0f);
        ParticleConfig config = sparks.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(4, 9));
        config.setStartSpeed(between(5f, 13f));
        config.setStartSize(cube(size(0.06f, 0.16f)));
        config.setGravityModifier(NumberFunction.constant(0.6f));
        DragonFx.ball(config, 0.3f);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(config, SPARKS);
        streak(config, 0.09f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.8f, 0f);

        ParticleEmitter ash = emitter("Ash", 2f, 14, 0f);
        ash.config.setAutoPrewarm(false);
        ash.config.setSimulationSpace(ParticleConfig.Space.World);
        flakes(ash.config, 0.10f, 0.28f);
        ash.config.setStartSpeed(between(2f, 5f));
        DragonFx.ball(ash.config, 0.4f);
        write(FOLDER + BITES, List.of(ash, sparks), reach(8f));
    }

    /** Ticks the light is gone for. */
    private static final int LASTS = 17;
    /** From its middle to the edge of its picture, blocks. */
    private static final float HALF = 4.6f;
    /** So far towards the view it stands, blocks: in front of who it is on, and behind who is in front of them. */
    private static final float NEARER = 1.5f;

    /** What the light comes from is gone, and nothing of who it is on is seen through it. */
    private static void eclipse() {
        ParticleEmitter disc = once("Eclipse", 1, 0, LASTS);
        disc.config.setStartSize(cube(NumberFunction.constant(HALF)));
        // red: how far along it is
        colors(disc.config, 0xFF000000, 0xFFFF0000);
        shader(disc.config, "eclipse", BlendMode.Preset.ALPHA, Map.of());
        disc.config.renderer.setMaxParticleSize(0f);
        disc.config.renderer.setPivot(new Vector3f(0f, 0f, -NEARER / (2 * HALF)));
        disc.config.renderer.setOrderInLayer(2);

        ParticleEmitter sparks = once("Sparks", 46, 0, 16);
        ParticleConfig config = sparks.config;
        config.setStartLifetime(between(7, 16));
        config.setStartSpeed(between(4f, 15f));
        config.setStartSize(cube(size(0.07f, 0.2f)));
        config.setGravityModifier(NumberFunction.constant(0.7f));
        DragonFx.ball(config, 0.5f);
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.4f, 0.4f, 1f, 0.15f));
        sizes(config, curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(config, SPARKS);
        streak(config, 0.09f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.8f, 0f);

        ParticleEmitter ash = once("Ash", 26, 3, 34);
        flakes(ash.config, 0.12f, 0.36f);
        ash.config.setStartLifetime(between(16, 34));
        ash.config.setStartSpeed(between(1.2f, 5f));
        ash.config.setGravityModifier(NumberFunction.constant(0.12f));
        ash.config.velocityOverLifetime.setEnable(true);
        ash.config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.3f, 0.3f, 1f, 0.1f));
        DragonFx.ball(ash.config, 0.9f);
        write(FOLDER + ECLIPSE, List.of(ash, disc, sparks), reach(9f));
    }

    /** Torn bits of the ink, a few still red. */
    private static void flakes(ParticleConfig config, float least, float most) {
        config.setStartSize(cube(size(least, most)));
        tumbles(config, 300f);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(config, 0xFF5A0A18, 0xFF1C0A14, 0xFF0C060C, 0x000C060C);
        FxParts.sheet(config, 4);
        picture(config, ASH, BlendMode.Preset.ALPHA, 1f, 0f);
    }
}
