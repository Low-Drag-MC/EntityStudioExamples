package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * Makes the effects of what the arena does in the dragon's fight ({@link CourtAssets}): the stones calling, coming up
 * and breaking, and the fire round the floor and in the air while the dragon is ablaze.
 */
final class CourtFx {

    private static final String FOLDER = "court/";

    static final String STONE_CALLS = "stone_calls";
    static final String STONE_RISES = "stone_rises";
    static final String STONE_BREAKS = "stone_breaks";
    static final String RIM = "rim_fire";
    static final String AIR = "burning_air";

    static final AABB STONE_REACH = new AABB(-9, -2, -9, 9, 13, 9);
    static final AABB RIM_REACH = new AABB(-29, -1, -29, 29, 9, 29);
    static final AABB AIR_REACH = new AABB(-64, -12, -64, 64, 46, 64);

    private static final String GLOW = "lava/glow";
    private static final String PUFFS = "lava/puffs";

    private CourtFx() {}

    static String id(String name) {
        return NS + ":" + FOLDER + name;
    }

    /** Writes them. On the client thread, after the lava's and the dragon's, whose pictures they use. */
    static void build() {
        texture(FOLDER + "chunk", 64, 32, CourtFx::chunk);
        lump();
        calls();
        rises();
        breaks();
        rim();
        air();
    }

    // ---- the stones

    /** The floor glowing where one is, and a light standing over it to be seen from across the arena, while it waits. */
    private static void calls() {
        ParticleEmitter mark = emitter("Mark", 1 / 14f, 28, 0f);
        ParticleConfig config = mark.config;
        config.setAutoPrewarm(false);
        config.setStartSize(cube(NumberFunction.constant(2.6f)));
        config.shape.setPosition(new NumberFunction3(0, 0.07f, 0));
        flat(config);
        sizes(config, curve(0f, 1f, 0f, 1f, 1f, 0.72f));
        colors(config, 0x00FF6A1C, 0xD0FF8A30, 0xFFFFB050, 0xB0FF7A20, 0x00FF5A10);
        picture(config, "dreadmaw/scorch", BlendMode.Preset.ALPHA, 2f, 0f);

        ParticleEmitter light = emitter("Light", 1 / 16f, 40, 0f);
        config = light.config;
        config.setAutoPrewarm(false);
        config.setStartSize(new NumberFunction3(NumberFunction.constant(1.6f), NumberFunction.constant(6.5f),
                NumberFunction.constant(1f)));
        config.shape.setPosition(new NumberFunction3(0, 4.2f, 0));
        config.renderer.setRenderMode(ParticleRendererSetting.Mode.VerticalBillboard);
        config.renderer.setMaxParticleSize(0f);
        colors(config, 0x00FF8A30, 0x70FF9A40, 0x70FF8A30, 0x00FF6A1C);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 1.6f, 0f);

        ParticleEmitter embers = emitter("Embers", 0.7f, 34, 0f);
        config = embers.config;
        config.setAutoPrewarm(false);
        config.setStartLifetime(between(18, 34));
        FlameFx.embers(config, 0.09f, 0.22f, 2.6f);
        DragonFx.round(config, 1.7f, 0.5f);
        DragonFx.rises(config, 1f, 3.6f);
        wander(config, 0.5f, 0.5f);
        write(FOLDER + STONE_CALLS, List.of(mark, light, embers), STONE_REACH);
    }

    /** The floor broken open by it. */
    private static void rises() {
        ParticleEmitter lumps = lumps(12, 5f, 0.5f);
        DragonFx.round(lumps.config, 1.5f, 0.3f);
        lumps.config.shape.setRotation(new NumberFunction3(0f, 0f, 0f));
        DragonFx.rises(lumps.config, 5f, 9f);
        write(FOLDER + STONE_RISES, List.of(DragonFx.shock("Ring", 5f, 0, 9), DragonFx.dust(14, 1.2f, 3.6f, 0), lumps,
                DragonFx.sparks(16, 7f, 0), DragonFx.embers(20, 2.6f, 1.6f, 0)), STONE_REACH);
    }

    /** Broken to pieces, all of it, by what flew into it. */
    private static void breaks() {
        List<ParticleEmitter> parts = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            // the foot of it in the largest pieces
            ParticleEmitter lumps = lumps(i == 0 ? 9 : 14, 9f + 2f * i, 1.15f - 0.3f * i);
            lumps.setName("Lumps " + (i + 1));
            Sphere all = new Sphere();
            all.setRadius(0.8f);
            lumps.config.shape.setShape(all);
            lumps.config.shape.setPosition(new NumberFunction3(0, 0.9f + 1.6f * i, 0));
            parts.add(lumps);
        }
        ParticleEmitter flash = DragonFx.flash(5f, 6);
        flash.config.shape.setPosition(new NumberFunction3(0, 2.4f, 0));
        ParticleEmitter gout = once("Gout", 6, 0, 24);
        gout.config.setStartLifetime(between(14, 24));
        FlameFx.bursts(gout.config, 3.6f, 1.1f);
        DragonFx.ball(gout.config, 1.3f);
        gout.config.shape.setPosition(new NumberFunction3(0, 2f, 0));
        gout.config.setStartSpeed(between(1f, 4f));
        DragonFx.rises(gout.config, 0.6f, 3f);
        ParticleEmitter sparks = DragonFx.sparks(34, 13f, 0);
        sparks.config.shape.setPosition(new NumberFunction3(0, 2.4f, 0));
        parts.addAll(List.of(flash, gout, sparks, DragonFx.shock("Ring", 7f, 0, 10), DragonFx.dust(20, 1.9f, 6.5f, 0),
                DragonFx.smoke(7, 2.6f, 0), DragonFx.embers(30, 3.4f, 2.4f, 0)));
        write(FOLDER + STONE_BREAKS, parts, STONE_REACH);
    }

    /** Pieces of a stone up to {@code large} across, thrown, turning over, and gone through the floor. */
    private static ParticleEmitter lumps(int count, float speed, float large) {
        ParticleEmitter emitter = once("Lumps", count, 0, 36);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(24, 36));
        config.setStartSpeed(between(0.35f * speed, speed));
        config.setStartSize(cube(between(0.4f * large, large)));
        config.setGravityModifier(NumberFunction.constant(1.2f));
        config.setStartRotation(new NumberFunction3(between(0f, 360f), between(0f, 360f), between(0f, 360f)));
        config.rotationOverLifetime.setEnable(true);
        config.rotationOverLifetime.setPitch(between(-260f, 260f));
        config.rotationOverLifetime.setYaw(between(-260f, 260f));
        config.rotationOverLifetime.setRoll(between(-260f, 260f));
        sizes(config, curve(0f, 1f, 0f, 1f, 0.85f, 1f, 1f, 0f));
        model(config, FOLDER + "lump");
        picture(config, FOLDER + "chunk", BlendMode.Preset.ALPHA, 1f, 0f);
        // its far side is not to be drawn over its near one
        MaterialSetting slot = config.renderer.getMaterials().getFirst();
        slot.setCull(true);
        return emitter;
    }

    /** A lump a block across: five uneven sides, broken off above and below. */
    private static void lump() {
        Random random = new Random(11);
        float[][] rows = {{0.02f, 0.46f}, {0.34f, 0.3f}, {0.5f, -0.06f}, {0.3f, -0.36f}, {0.02f, -0.44f}};
        int around = 5;
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int row = 0; row < rows.length; row++) {
            float first = 0;
            for (int k = 0; k <= around; k++) {
                float out = rows[row][0] * (0.78f + 0.4f * random.nextFloat());
                first = k == 0 ? out : first;
                out = k == around ? first : out;
                double angle = -2 * Math.PI * k / around + 0.5 * row;
                points.add(new Vector3f((float) Math.cos(angle) * out, rows[row][1], (float) Math.sin(angle) * out));
                uvs.add(new float[] {(float) k / around, (float) row / (rows.length - 1)});
            }
        }
        mesh(FOLDER + "lump", new Grid(around, points, uvs));
    }

    // ---- round the floor and over it, the dragon ablaze

    /** How far round the floor the fire goes on either side, degrees. */
    private static final float ARC = 114f;

    /** The names of its emitters. */
    static final List<String> RIM_PARTS = List.of("Tall east", "Low east", "Tall west", "Low west");

    /** Walls of fire all round the floor, but before the head's mouth and at the way in, both of which stay open. */
    private static void rim() {
        List<ParticleEmitter> parts = new ArrayList<>();
        for (int side = 0; side < 2; side++) {
            for (int size = 0; size < 2; size++) {
                float tall = size == 0 ? 3.9f : 2.4f;
                float out = size == 0 ? 26f : 24.9f;
                String mesh = FOLDER + "rim_" + (size == 0 ? "tall" : "low") + (side == 0 ? "_east" : "_west");
                wall(mesh, out, side == 0 ? 0f : 180f, FlameFx.page(tall));
                // one there from the first, and the next at its full height before that one burns down
                ParticleEmitter fire = emitter(RIM_PARTS.get(parts.size()), 0f, 64, 0f);
                ParticleConfig config = fire.config;
                config.setAutoPrewarm(false);
                config.setDuration(32);
                FxParts.burst(config, 1);
                FxParts.lies(config, mesh);
                float pages = (float) Math.toRadians(ARC) * out / FlameFx.pageOf(tall);
                // the camera behind a fighter at the rim is outside of it, and has to see them through it
                FlameFx.along(config, pages, 0.45f, 1f, 5f, 10f);
                parts.add(fire);
            }
        }
        write(FOLDER + RIM, parts, RIM_REACH);
    }

    /** A wall {@code out} from the middle and {@code high}, {@link #ARC} long about the way {@code middle}, degrees from +x to +z. */
    private static void wall(String name, float out, float middle, float high) {
        int pieces = 48;
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int row = 0; row <= 1; row++) {
            for (int k = 0; k <= pieces; k++) {
                double angle = Math.toRadians(middle + ARC * ((float) k / pieces - 0.5f));
                points.add(new Vector3f((float) Math.cos(angle) * out, (1 - row) * high - 0.1f, (float) Math.sin(angle) * out));
                uvs.add(new float[] {(float) k / pieces, row});
            }
        }
        mesh(name, new Grid(pieces, points, uvs));
    }

    private static void air() {
        // off the lake, fast
        ParticleEmitter cinders = emitter("Cinders", 5f, 150, 0f);
        ParticleConfig config = cinders.config;
        config.setAutoPrewarm(false);
        config.setStartLifetime(between(70, 150));
        config.setStartSize(cube(size(0.3f, 0.95f)));
        DragonFx.round(config, 50f, 0.52f);
        config.shape.setPosition(new NumberFunction3(0, -8.6f, 0));
        DragonFx.rises(config, 3f, 8f);
        wander(config, 2.4f, 0.12f);
        burns(config);

        // across the floor, about one's own head
        ParticleEmitter blown = emitter("Blown", 4f, 90, 0f);
        config = blown.config;
        config.setAutoPrewarm(false);
        config.setStartLifetime(between(40, 90));
        config.setStartSize(cube(size(0.12f, 0.34f)));
        box(config, new Vector3f(0, 5f, 0), new Vector3f(50f, 10f, 50f));
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(
                between(1.5f, 5f), NumberFunction.constant(0.9f), NumberFunction.constant(0.8f)));
        wander(config, 1.6f, 0.25f);
        burns(config);

        // lit red from under
        ParticleEmitter smoke = emitter("Smoke", 0.2f, 190, 0f);
        config = smoke.config;
        config.setAutoPrewarm(false);
        config.setStartLifetime(between(120, 190));
        config.setStartSize(cube(size(10f, 18f)));
        tumbles(config, 6f);
        DragonFx.round(config, 46f, 0.4f);
        config.shape.setPosition(new NumberFunction3(0, -6f, 0));
        DragonFx.rises(config, 0.9f, 2.2f);
        config.renderer.setMaxParticleSize(0f);
        sizes(config, curve(0f, 1.5f, 0f, 0.5f, 1f, 1f));
        colors(config, 0x00903018, 0x70702818, 0x50402020, 0x00201818);
        sheet(config, 4);
        picture(config, PUFFS, BlendMode.Preset.ALPHA, 1.2f, 2f);
        write(FOLDER + AIR, List.of(smoke, cinders, blown), AIR_REACH);
    }

    private static void burns(ParticleConfig config) {
        sizes(config, curve(0f, 1f, 0f, 0f, 0.08f, 1f, 0.3f, 0.65f, 0.5f, 1f, 0.7f, 0.6f, 1f, 0f));
        colors(config, 0xFFFFC060, 0xFFFF8A28, 0xFFFF5A10, 0xFFC02C08);
        picture(config, "ambient/ember", BlendMode.Preset.ALPHA, 2.2f, 0f);
    }

    // ---- pictures

    /** The stones' dark brick, broken: rough greys, and embers in its cracks. */
    private static void chunk(NativeImage image, Random random) {
        int wide = image.getWidth();
        int tall = image.getHeight();
        for (int y = 0; y < tall; y++) {
            for (int x = 0; x < wide; x++) {
                float grey = 0.72f + 0.4f * random.nextFloat();
                set(image, x, y, 66 * grey, 62 * grey, 84 * grey);
            }
        }
        for (int i = 0; i < 9; i++) {
            int x = random.nextInt(wide);
            int y = random.nextInt(tall);
            for (int step = 0; step < 14; step++) {
                float heat = 1 - step / 16f;
                set(image, Math.floorMod(x, wide), Math.clamp(y, 0, tall - 1), 255 * heat, 120 * heat * heat, 30 * heat);
                x += random.nextInt(3) - 1;
                y += random.nextInt(2);
            }
        }
    }

    private static void set(NativeImage image, int x, int y, float r, float g, float b) {
        image.setPixelRGBA(x, y, 0xFF000000 | Math.min(255, (int) b) << 16 | Math.min(255, (int) g) << 8
                | Math.min(255, (int) r));
    }
}
