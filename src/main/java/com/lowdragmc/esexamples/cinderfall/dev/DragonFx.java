package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.esexamples.cinderfall.DragonLeaps;
import com.lowdragmc.esexamples.cinderfall.DragonSignatures;
import com.lowdragmc.esexamples.cinderfall.RetinueComponent;
import com.lowdragmc.photon.client.gameobject.emitter.data.RendererSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.ValueSpace;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.color.RandomColor;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Hemisphere;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleRendererSetting;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

/**
 * The effects of the dragon's its art has none for, as Photon effects: what its blows and its fire look like where they
 * land, where a blow is about to come down, its catching fire and its burning after, and the great head's fire over the
 * whole of its arena.
 *
 * <p>Fire is drawn by shaders on meshes and on upright quads; particles are the sparks, the dust and the smoke about it.
 * One made round the whole body has its front at +Z.
 */
final class DragonFx {

    private static final String FOLDER = "dreadmaw/";

    static final String DIVE_MARK = "dive_mark";
    static final String HIT_REND = "hit_rend";
    static final String HIT_CRUSH = "hit_crush";
    static final String HIT_FIRE = "hit_fire";
    static final String EMBER_FALL = "ember_fall";
    static final String COUGH = "cough";
    static final String RISE = "rise";
    static final String WAKE = "wake";
    static final String KINDLE = "kindle";
    static final String ABLAZE = "ablaze";
    static final String PYRE = "pyre";
    private static final String LANE = "lane_mark";

    private static final String GLOW = "lava/glow";
    private static final String PUFFS = "lava/puffs";
    private static final String EMBER = "ambient/ember";

    /** How far out in its picture the rim of the burnt ring is, of the way from the middle to the edge. */
    private static final float RIM = 0.9f;

    private DragonFx() {}

    /** Writes them, and their pictures and meshes. On the client thread, the shaders where the running game reads them. */
    static void build() {
        texture(FOLDER + "scorch", 256, 256, DragonFx::scorch);
        texture(FOLDER + "ring", 256, 256, DragonFx::ring);
        texture(FOLDER + "rend", 256, 256, DragonFx::rend);
        int dives = ticks(DragonLeaps.DIVE_LANDS - DragonLeaps.DIVE_COMMITS);
        float around = DragonLeaps.DIVE_REACH + 1f;
        write(FOLDER + DIVE_MARK, warning(DragonLeaps.DIVE_REACH, dives), box(around, 4));
        hitRend();
        hitCrush();
        hitFire();
        emberFall();
        cough();
        rise();
        wake();
        lane();
        kindle();
        ablaze();
        pyre();
    }

    static int ticks(float seconds) {
        return Math.round(seconds * 20);
    }

    /** So far round its origin and so high. */
    static AABB box(float around, float tall) {
        return new AABB(-around, -1, -around, around, tall, around);
    }

    // ---- where a blow is about to come down

    /** The ground glowing {@code reach} wide until {@code lands}: a burnt rim, and heat that fills it as the time runs out. */
    private static List<ParticleEmitter> warning(float reach, int lands) {
        ParticleEmitter rim = once("Rim", 1, 0, lands);
        rim.config.setStartSize(cube(NumberFunction.constant(reach / RIM)));
        flat(rim.config);
        sizes(rim.config, curve(0f, 1f, 0f, 0.9f, 0.15f, 1f, 1f, 1f));
        colors(rim.config, 0x00FF5A14, 0xFFFF6A1C, 0xFFFF8A30, 0xFFFFC070, 0x00FFC070);
        picture(rim.config, FOLDER + "scorch", BlendMode.Preset.ALPHA, 2f, 0f);

        ParticleEmitter heat = once("Heat", 1, 0, lands);
        heat.config.setStartSize(cube(NumberFunction.constant(reach / RIM)));
        flat(heat.config);
        sizes(heat.config, curve(0f, 1f, 0f, 0.15f, 1f, 1f));
        colors(heat.config, 0x00FF4A10, 0x70FF5A18, 0xA0FF7A28, 0xC0FFA050, 0x00FFA050);
        picture(heat.config, FOLDER + "halo", BlendMode.Preset.ALPHA, 1.6f, 0f);

        // sucked up off the rim
        ParticleEmitter embers = flow("Embers", 0.8f * reach, 0, lands - 5, 14);
        ParticleConfig config = embers.config;
        config.setStartLifetime(between(7, 14));
        config.setStartSize(cube(size(0.12f, 0.34f)));
        round(config, reach, 0.12f);
        rises(config, 1.5f, 5f);
        sizes(config, curve(0f, 1f, 0f, 0.3f, 0.2f, 1f, 1f, 0f));
        colors(config, 0xFFFFD890, 0xFFFF9030, 0xFFE84818);
        streak(config, 0.06f);
        picture(config, EMBER, BlendMode.Preset.ALPHA, 2f, 0f);
        return List.of(rim, heat, embers);
    }

    /**
     * The lance's way along the ground: {@link DragonSignatures#LANE_FX_LENGTH} ahead (+z) from where it is, stretched by
     * whoever plays it.
     */
    private static void lane() {
        float width = 2 * DragonSignatures.LANE_HALF_WIDTH;
        float length = DragonSignatures.LANE_FX_LENGTH;
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int row = 0; row <= 1; row++) {
            for (int k = 0; k <= 1; k++) {
                points.add(new Vector3f((k - 0.5f) * width, 0f, row * length));
                uvs.add(new float[] {k, row});
            }
        }
        mesh(FOLDER + "lane", new Grid(1, points, uvs));
        ParticleEmitter lane = once("Lane", 1, 0,
                ticks(DragonSignatures.LANCE_LANDS - DragonSignatures.LANCE_LOCKS));
        lies(lane.config, FOLDER + "lane");
        colors(lane.config, 0x00000000, 0xFF330000, 0xFF660000, 0xFF990000, 0xFFCC0000, 0xFFFF0000);
        shader(lane.config, "lane", BlendMode.Preset.ALPHA, Map.of("Lane", new float[] {length, width, 0, 0}));
        write(FOLDER + LANE, List.of(lane), box(DragonSignatures.LANE_FX_LENGTH * 1.7f, 2));
    }

    // ---- what a blow looks like where it lands

    /** Three gashes across, and sparks. */
    private static void hitRend() {
        ParticleEmitter gashes = once("Gashes", 1, 0, 9);
        ParticleConfig config = gashes.config;
        config.setStartSize(cube(NumberFunction.constant(1.15f)));
        config.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), NumberFunction.constant(0f), between(-35f, 35f)));
        sizes(config, curve(0f, 1f, 0f, 0.7f, 0.25f, 1f, 1f, 1.08f));
        colors(config, 0xFFFFD080, 0xFFFF9038, 0xFFF04A14, 0x00B02008);
        picture(config, FOLDER + "rend", BlendMode.Preset.ALPHA, 1.7f, 0f);
        write(FOLDER + HIT_REND, List.of(over(flash(0.8f, 4)), over(gashes), sparks(26, 8f, 0)), box(4, 4));
    }

    /** The air knocked out from under it: a ring, dust and grit. */
    private static void hitCrush() {
        ParticleEmitter ring = once("Ring", 1, 0, 10);
        ParticleConfig config = ring.config;
        config.setStartSize(cube(NumberFunction.constant(2.1f)));
        sizes(config, curve(0f, 1f, 0f, 0.2f, 0.4f, 0.8f, 1f, 1f));
        colors(config, 0xFFFFF0D0, 0xC0FFC890, 0x00B07850);
        picture(config, FOLDER + "ring", BlendMode.Preset.ALPHA, 1.6f, 0f);
        write(FOLDER + HIT_CRUSH,
                List.of(over(flash(1.1f, 5)), over(ring), dust(12, 1.2f, 3.4f, 0), sparks(18, 7f, 0)), box(6, 6));
    }

    /** Caught in fire: a gout of it, and sparks going up. */
    private static void hitFire() {
        ParticleEmitter gout = once("Gout", 4, 0, 15);
        flame(gout.config, 1.4f, 2.3f);
        round(gout.config, 0.45f, 1f);
        gout.config.shape.setPosition(new NumberFunction3(0, -0.9f, 0));
        write(FOLDER + HIT_FIRE, List.of(over(flash(0.8f, 4)), gout, embers(14, 1.8f, 0.5f, 0)), box(4, 5));
    }

    static ParticleEmitter flash(float size, int lifetime) {
        ParticleEmitter emitter = once("Flash", 1, 0, lifetime);
        ParticleConfig config = emitter.config;
        config.setStartSize(cube(NumberFunction.constant(size)));
        sizes(config, curve(0f, 1f, 0f, 1f, 1f, 0.35f));
        colors(config, 0xFFFFD890, 0xFFFFA850, 0x00FF7020);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.2f, 0f);
        return emitter;
    }

    static ParticleEmitter sparks(int count, float speed, int after) {
        ParticleEmitter emitter = once("Sparks", count, after, 13);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(6, 13));
        config.setStartSpeed(between(0.35f * speed, speed));
        config.setStartSize(cube(size(0.07f, 0.17f)));
        config.setGravityModifier(NumberFunction.constant(0.9f));
        ball(config, 0.25f);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.6f, 0.8f, 1f, 0f));
        colors(config, 0xFFFFF0C8, 0xFFFFA840, 0xFFE05018);
        streak(config, 0.07f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        return emitter;
    }

    /** Pushed out along the ground, thinning as it goes. */
    static ParticleEmitter dust(int count, float size, float speed, int after) {
        ParticleEmitter emitter = once("Dust", count, after, 26);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(14, 26));
        config.setStartSpeed(between(0.4f * speed, speed));
        config.setStartSize(cube(size(size, 1.8f * size)));
        tumbles(config, 40f);
        round(config, 0.4f, 1f);
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(
                NumberFunction.constant(0f), between(0.2f, 0.9f), NumberFunction.constant(0f)));
        config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.4f, 0.35f, 1f, 0.1f));
        sizes(config, curve(0f, 1.6f, 0f, 0.4f, 1f, 1f));
        colors(config, 0x00786458, 0xB0786458, 0x70685850, 0x00584C48);
        sheet(config, 4);
        picture(config, PUFFS, BlendMode.Preset.ALPHA, 1f, 0.6f);
        return emitter;
    }

    /** Carried up by the heat, over {@code around} from the middle. */
    static ParticleEmitter embers(int count, float speed, float around, int after) {
        ParticleEmitter emitter = once("Embers", count, after, 34);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(14, 34));
        config.setStartSize(cube(size(0.07f, 0.18f)));
        round(config, around, 1f);
        rises(config, 0.4f * speed, 1.6f * speed);
        wander(config, 0.8f, 0.5f);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(config, 0xFFFFE8B0, 0xFFFFA040, 0xFFD84018);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        return emitter;
    }

    // ---- fire out of the sky

    /** How high a ball of fire is seen first, and for how long it falls, ticks. */
    private static final float FALLS_FROM = 20f;

    private static final int FALLS_IN = 16;

    /** Where a ball of fire comes down: the ground glowing until it does, the ball itself, and its bursting. */
    private static void emberFall() {
        int lands = ticks(DragonSignatures.EMBER_FALLS_FOR);
        float reach = DragonSignatures.EMBER_REACH;
        List<ParticleEmitter> parts = new ArrayList<>(warning(reach, lands));
        // the ball, and the fire it falls out of, as one
        ParticleEmitter ball = once("Ball", 1, lands - FALLS_IN, FALLS_IN);
        ball.config.setStartSize(cube(NumberFunction.constant(1.5f)));
        colors(ball.config, 0xFFFFA850, 0xFFFF9038);
        picture(ball.config, GLOW, BlendMode.Preset.ADDITIVE, 2.2f, 0f);
        ParticleEmitter tail = once("Tail", 3, lands - FALLS_IN, FALLS_IN);
        flame(tail.config, 2.2f, 6f);
        sizes(tail.config, curve(0f, 1f, 0f, 0.8f, 1f, 1f));
        for (ParticleEmitter part : List.of(ball, tail)) {
            part.config.shape.setShape(new Dot());
            part.config.shape.setPosition(new NumberFunction3(0, FALLS_FROM - (part == tail ? 0.8f : 0f), 0));
            down(part.config, FALLS_FROM * 20f / FALLS_IN);
            parts.add(part);
        }
        parts.addAll(blast(reach, lands));
        write(FOLDER + EMBER_FALL, parts, box(reach + 4, FALLS_FROM + 6));
    }


    /** A burst of fire {@code reach} wide, {@code after} ticks in: tongues of it, a ring, smoke, sparks, burnt ground. */
    private static List<ParticleEmitter> blast(float reach, int after) {
        ParticleEmitter flash = once("Flash", 1, after, 5);
        flash.config.setStartSize(cube(NumberFunction.constant(reach * 1.5f)));
        sizes(flash.config, curve(0f, 1f, 0f, 1f, 1f, 0.4f));
        colors(flash.config, 0xFFFFF0D0, 0xFFFFA850, 0x00FF6018);
        picture(flash.config, GLOW, BlendMode.Preset.ADDITIVE, 3f, 0f);

        ParticleEmitter tongues = once("Tongues", 7, after, 15);
        flame(tongues.config, reach * 0.95f, reach * 1.5f);
        round(tongues.config, reach * 0.6f, 1f);

        ParticleEmitter ring = shock("Ring", reach * 1.7f, after, 9);
        ParticleEmitter burnt = once("Burnt", 1, after, 50);
        burnt.config.setStartSize(cube(NumberFunction.constant(reach)));
        flat(burnt.config);
        burnt.config.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), between(0f, 360f), NumberFunction.constant(0f)));
        colors(burnt.config, 0xD0381810, 0xC0281410, 0x00201010);
        picture(burnt.config, FOLDER + "halo", BlendMode.Preset.ALPHA, 1f, 0f);
        return List.of(burnt, ring, flash, tongues, smoke(6, reach, after), sparks(18, 9f, after),
                embers(16, 2.4f, reach * 0.7f, after));
    }

    /** A ring that runs out along the ground to {@code reach}. */
    static ParticleEmitter shock(String name, float reach, int after, int lifetime) {
        ParticleEmitter ring = once(name, 1, after, lifetime);
        ring.config.setStartSize(cube(NumberFunction.constant(reach)));
        ring.config.shape.setPosition(new NumberFunction3(0, 0.15f, 0));
        flat(ring.config);
        sizes(ring.config, curve(0f, 1f, 0f, 0.15f, 0.45f, 0.78f, 1f, 1f));
        colors(ring.config, 0xFFFFF0C0, 0xE0FFA048, 0x00E04010);
        picture(ring.config, FOLDER + "ring", BlendMode.Preset.ALPHA, 2.2f, 0f);
        return ring;
    }

    static ParticleEmitter smoke(int count, float around, int after) {
        ParticleEmitter emitter = once("Smoke", count, after + 3, 48);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(28, 48));
        config.setStartSize(cube(size(around * 0.8f, around * 1.3f)));
        tumbles(config, 25f);
        round(config, around * 0.5f, 1f);
        rises(config, 0.9f, 2.4f);
        sizes(config, curve(0f, 1.7f, 0f, 0.35f, 1f, 1f));
        colors(config, 0x00603020, 0x90482C22, 0x60302420, 0x00201C1A);
        sheet(config, 4);
        picture(config, PUFFS, BlendMode.Preset.ALPHA, 1f, 0.8f);
        return emitter;
    }

    /** One cough of fire out of its mouth, the mouth's own way (+y). */
    private static void cough() {
        ParticleEmitter gust = once("Gust", 9, 0, 9);
        ParticleConfig config = gust.config;
        config.setStartLifetime(between(5, 9));
        config.setStartSpeed(between(7f, 17f));
        config.setStartSize(cube(size(0.9f, 1.7f)));
        tumbles(config, 90f);
        cone(config, 9f, 0.25f);
        sizes(config, curve(0f, 1.5f, 0f, 0.35f, 1f, 1f));
        colors(config, 0xFFFFE8B0, 0xE0FF9A38, 0x70F05018, 0x00902008);
        sheet(config, 4);
        picture(config, PUFFS, BlendMode.Preset.ADDITIVE, 1.7f, 0f);

        ParticleEmitter ball = once("Ball", 2, 0, 16);
        config = ball.config;
        config.setStartSpeed(NumberFunction.constant(26f));
        config.setStartSize(cube(between(0.7f, 1.1f)));
        cone(config, 1f, 0.05f);
        colors(config, 0xFFFFA048, 0xFFFF7A28, 0x00F05818);
        streak(config, 0.05f);
        picture(config, GLOW, BlendMode.Preset.ALPHA, 2f, 0f);
        ParticleEmitter sparks = once("Sparks", 12, 0, 14);
        config = sparks.config;
        config.setStartLifetime(between(6, 14));
        config.setStartSpeed(between(8f, 20f));
        config.setStartSize(cube(size(0.07f, 0.16f)));
        config.setGravityModifier(NumberFunction.constant(0.8f));
        cone(config, 16f, 0.2f);
        colors(config, 0xFFFFF0C0, 0xFFFFA040, 0xFFD84018);
        streak(config, 0.05f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        write(FOLDER + COUGH, List.of(gust, ball, sparks), box(24, 24));
    }

    // ---- those it calls, and its catching fire

    /** The ground opening and fire standing out of it, for as long as somebody takes to come up through it. */
    private static void rise() {
        int comes = ticks(RetinueComponent.COMES_AFTER);
        ParticleEmitter crack = once("Crack", 1, 0, comes + 26);
        crack.config.setStartSize(cube(NumberFunction.constant(1.7f)));
        flat(crack.config);
        crack.config.shape.setPosition(new NumberFunction3(0, 0.06f, 0));
        sizes(crack.config, curve(0f, 1f, 0f, 0.2f, 0.2f, 1f, 1f, 1f));
        colors(crack.config, 0xFFFFD080, 0xFFFF8A30, 0xC0E04A14, 0x00601808);
        picture(crack.config, FOLDER + "scorch", BlendMode.Preset.ALPHA, 2f, 0f);
        ParticleEmitter pillar = once("Pillar", 3, 2, comes + 10);
        flame(pillar.config, 1.7f, 3.4f);
        write(FOLDER + RISE,
                List.of(crack, pillar, smoke(3, 1.1f, comes), sparks(10, 6f, 2), embers(14, 2.2f, 0.7f, 3)), box(5, 8));
    }

    /**
     * It catches fire: sparks and heat drawn in to it from all round until its wings are flung open, then a wave of fire
     * out along the ground.
     */
    private static void kindle() {
        int bursts = ticks(DragonSignatures.KINDLE_BURSTS - DragonMoveAssets.KINDLE_GATHERS);
        ParticleEmitter drawn = flow("Drawn", 7f, 0, bursts - 8, 12);
        ParticleConfig config = drawn.config;
        config.setStartLifetime(between(8, 12));
        config.setStartSpeed(between(-13f, -9f));
        config.setStartSize(cube(size(0.12f, 0.3f)));
        config.shape.setPosition(new NumberFunction3(0, 2f, 0));
        Sphere all = new Sphere();
        all.setRadius(8f);
        all.setRadiusThickness(0.2f);
        config.shape.setShape(all);
        sizes(config, curve(0f, 1f, 0f, 0.2f, 0.4f, 1f, 1f, 0.5f));
        colors(config, 0x00FF8030, 0xFFFFA848, 0xFFFFE8B0);
        streak(config, 0.07f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);

        ParticleEmitter heat = once("Heat", 1, 0, bursts + 4);
        heat.config.setStartSize(cube(NumberFunction.constant(7.5f)));
        heat.config.shape.setPosition(new NumberFunction3(0, 0.1f, 0));
        flat(heat.config);
        sizes(heat.config, curve(0f, 1f, 0f, 0.4f, 1f, 1f));
        colors(heat.config, 0x00FF4A10, 0x90FF5A18, 0xFFFF8A30, 0x00FFB060);
        picture(heat.config, FOLDER + "halo", BlendMode.Preset.ALPHA, 2f, 0f);

        ParticleEmitter flash = once("Flash", 1, bursts, 7);
        flash.config.setStartSize(cube(NumberFunction.constant(8f)));
        flash.config.shape.setPosition(new NumberFunction3(0, 2.5f, 0));
        flash.config.renderer.setMaxParticleSize(0f);
        sizes(flash.config, curve(0f, 1f, 0f, 1f, 1f, 0.5f));
        colors(flash.config, 0xFFFFF0D0, 0xC0FFA850, 0x00FF6018);
        picture(flash.config, GLOW, BlendMode.Preset.ADDITIVE, 2.2f, 0f);

        // the wave: rings of tongues, each further out and later
        List<ParticleEmitter> parts = new ArrayList<>(List.of(heat, drawn, shock("Wave", 13f, bursts, 12), flash));
        for (int i = 0; i < 3; i++) {
            ParticleEmitter wave = once("Tongues " + (i + 1), 10 + 6 * i, bursts + 2 * i, 13);
            flame(wave.config, 2.6f, 3.4f - 0.6f * i);
            round(wave.config, 3.5f + 2.6f * i, 0.1f);
            parts.add(wave);
        }
        parts.add(embers(50, 4.5f, 6f, bursts));
        parts.add(smoke(9, 5f, bursts));
        write(FOLDER + KINDLE, parts, box(16, 14));
    }

    /** What it burns with all through its second phase, at each of the places it does. */
    private static void ablaze() {
        // one tongue after another: what is burning when it is put out burns down
        ParticleEmitter fire = emitter("Fire", 0.26f, 20, 0f);
        fire.config.setAutoPrewarm(false);
        fire.config.setStartLifetime(between(14, 22));
        flame(fire.config, 1.05f, 1.7f);
        round(fire.config, 0.4f, 1f);
        ParticleEmitter embers = emitter("Embers", 0.22f, 26, 0f);
        ParticleConfig config = embers.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(14, 26));
        config.setStartSize(cube(size(0.07f, 0.17f)));
        ball(config, 0.6f);
        config.velocityOverLifetime.setSpace(ValueSpace.World);
        rises(config, 1f, 3f);
        wander(config, 0.8f, 0.5f);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(config, 0xFFFFE8B0, 0xFFFFA040, 0xFFD84018);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        write(FOLDER + ABLAZE, List.of(fire, embers), box(5, 6));
    }

    /** Under it and behind it as it goes along the ground: grit and sparks torn up. It is taken along with the body. */
    private static void wake() {
        ParticleEmitter grit = emitter("Grit", 5f, 24, 0f);
        ParticleConfig config = grit.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(12, 24));
        config.setStartSpeed(between(0.6f, 2.6f));
        config.setStartSize(cube(size(1.2f, 2.8f)));
        tumbles(config, 60f);
        FxParts.box(config, new Vector3f(0, 0.3f, 1f), new Vector3f(5f, 0.3f, 5f));
        sizes(config, curve(0f, 1.7f, 0f, 0.35f, 1f, 1f));
        colors(config, 0x00806A5C, 0xA0806A5C, 0x606A5A52, 0x00584C48);
        sheet(config, 4);
        picture(config, PUFFS, BlendMode.Preset.ALPHA, 1f, 0.6f);

        ParticleEmitter sparks = emitter("Sparks", 8f, 14, 0f);
        config = sparks.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(6, 14));
        config.setStartSpeed(between(2f, 7f));
        config.setStartSize(cube(size(0.08f, 0.2f)));
        config.setGravityModifier(NumberFunction.constant(1f));
        FxParts.box(config, new Vector3f(0, 0.2f, 3f), new Vector3f(4.6f, 0.1f, 5f));
        drift(config, 3.5f, 0f);
        colors(config, 0xFFFFF0C0, 0xFFFFA840, 0xFFE05018);
        streak(config, 0.06f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        write(FOLDER + WAKE, List.of(grit, sparks), box(12, 7));
    }

    // ---- the great head's fire

    /** The floor's rim, and where the fire comes down on it, ahead of its middle. */
    private static final float FLOOR = 27.5f;

    private static final float COMES_DOWN = 14.5f;

    /** Its way from the mouth: ahead and up, how wide and how high it is there, each half of it. */
    private static final float[][] STREAM = {
        {25.5f, 7.8f, 1.5f, 1.1f}, {23.4f, 7.1f, 2.1f, 1.5f}, {21f, 5.3f, 2.7f, 1.9f}, {18.4f, 3.2f, 3.5f, 2.1f},
        {15.6f, 1.6f, 4.8f, 2f}, {12.4f, 0.8f, 6.4f, 1.7f}, {9f, 0.4f, 8f, 1.4f}, {5.5f, 0.1f, 9.4f, 1.1f}
    };

    /**
     * The great head drawing breath, then its fire: down out of its mouth and over the whole floor, but not behind the
     * wings of who stands in the middle, facing it. Laid out from there, the great head ahead (+z).
     */
    private static void pyre() {
        int comes = ticks(DragonMoveAssets.PYRE_GATHERS);
        int burns = ticks(DragonSignatures.PYRE_TO - DragonSignatures.PYRE_FROM);
        List<ParticleEmitter> parts = new ArrayList<>();

        // where it will burn, and where it will not
        floor();
        float[] clear = {DragonSignatures.SHELTER_WIDE, 0.5f, DragonSignatures.SHELTER_FAR, 1.6f};
        ParticleEmitter glows = once("Glowing floor", 1, 0, comes + 10);
        lies(glows.config, FOLDER + "pyre_floor");
        colors(glows.config, 0x00FF0000, 0x60FF0000, 0xA0FF0000, 0xC0FF0000, 0xE0FF0000, 0xFFFF0000, 0x00FF0000);
        shader(glows.config, "pyre_floor", BlendMode.Preset.ALPHA,
                Map.of("Floor", new float[] {FLOOR, COMES_DOWN, 1, 0}, "Clear", clear));
        parts.add(glows);

        float[] mouth = STREAM[1];
        int inhales = ticks(DragonMoveAssets.PYRE_BREATHES_IN);
        ParticleEmitter breath = flow("Breath", 7f, comes - inhales, inhales - 6, 16);
        ParticleConfig config = breath.config;
        config.setStartLifetime(between(11, 16));
        config.setStartSpeed(between(-14f, -9f));
        config.setStartSize(cube(size(0.18f, 0.42f)));
        config.shape.setPosition(new NumberFunction3(0, mouth[1], mouth[0]));
        config.shape.setRotation(new NumberFunction3(-90f, 0f, 0f));
        Hemisphere before = new Hemisphere();
        before.setRadius(10f);
        before.setRadiusThickness(0.3f);
        config.shape.setShape(before);
        sizes(config, curve(0f, 1f, 0f, 0.2f, 0.4f, 1f, 1f, 0.4f));
        colors(config, 0x00FF8030, 0xFFFFA848, 0xFFFFE8B0);
        streak(config, 0.08f);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.8f, 0f);
        parts.add(breath);

        ParticleEmitter glow = once("Gathering", 1, comes - inhales, inhales + burns);
        config = glow.config;
        config.setStartSize(cube(NumberFunction.constant(6f)));
        config.shape.setPosition(new NumberFunction3(0, mouth[1], mouth[0] - 1f));
        config.renderer.setMaxParticleSize(0f);
        sizes(config, curve(0f, 1f, 0f, 0.1f, 0.42f, 0.75f, 0.5f, 1f, 0.9f, 0.9f, 1f, 0.2f));
        colors(config, 0x60FF6A20, 0xFFFFA040, 0xFFFFC880, 0xFFFFB060, 0x00FF7020);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.4f, 0f);
        parts.add(glow);

        stream();
        ParticleEmitter stream = once("Stream", 1, comes, burns + 8);
        lies(stream.config, FOLDER + "pyre_stream");
        // red: how far its front is; alpha: how much is left of it
        colors(stream.config, 0xFF100000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000,
                0xFFFF0000, 0xFFFF0000, 0x00FF0000);
        shader(stream.config, "fire_stream", BlendMode.Preset.ALPHA,
                Map.of("Stream", new float[] {24f, 26f, 5f, 0.35f}));
        stream.config.renderer.setOrderInLayer(1);
        parts.add(stream);

        ParticleEmitter floor = once("Floor", 1, comes + 3, burns + 14);
        lies(floor.config, FOLDER + "pyre_floor");
        colors(floor.config, 0xFF080000, 0xFF800000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000,
                0xFFFF0000, 0xFFFF0000, 0xC0FF0000, 0x00FF0000);
        shader(floor.config, "pyre_floor", BlendMode.Preset.ALPHA,
                Map.of("Floor", new float[] {FLOOR, COMES_DOWN, 0, 0}, "Clear", clear));
        parts.add(floor);

        // tongues all over it, but where it is clear: before the wings, on either side of them, and behind
        float wide = DragonSignatures.SHELTER_WIDE + 2f;
        float far = DragonSignatures.SHELTER_FAR + 2f;
        parts.add(sea("Sea before", 26, comes + 4, burns, new Vector3f(0, 0, 11f), new Vector3f(34f, 0, 15f)));
        for (int side : new int[] {-1, 1}) {
            float middle = (wide + 23f) / 2;
            parts.add(sea("Sea beside " + (side < 0 ? "right" : "left"), 13, comes + 9, burns,
                    new Vector3f(side * middle, 0, -5f), new Vector3f(23f - wide, 0, 22f)));
        }
        parts.add(sea("Sea behind", 8, comes + 14, burns, new Vector3f(0, 0, -(far + 24f) / 2),
                new Vector3f(20f, 0, 24f - far)));

        ParticleEmitter embers = flow("Embers", 9f, comes, burns, 44);
        config = embers.config;
        config.setStartLifetime(between(20, 44));
        config.setStartSize(cube(size(0.1f, 0.26f)));
        round(config, 22f, 1f);
        rises(config, 2f, 7f);
        wander(config, 1.2f, 0.4f);
        colors(config, 0xFFFFE8B0, 0xFFFFA040, 0xFFD84018);
        sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.6f, 0f);
        parts.add(embers);
        write(FOLDER + PYRE, parts, box(34, 22));
    }

    /** {@code count} tongues of fire on a stretch of the floor, for {@code burns} ticks. */
    private static ParticleEmitter sea(String name, int count, int after, int burns, Vector3f at, Vector3f size) {
        ParticleEmitter sea = once(name, count, after, burns);
        flame(sea.config, 5.4f, 4.6f);
        sizes(sea.config, curve(0f, 1f, 0f, 0.05f, 0.1f, 1f, 0.86f, 0.95f, 1f, 0f));
        FxParts.box(sea.config, at, size);
        return sea;
    }

    /** The fire's way as a hose along {@link #STREAM}, its corners rounded off. */
    private static void stream() {
        int around = 20;
        int rows = 36;
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int i = 0; i <= rows; i++) {
            float along = (float) i / rows;
            float[] here = on(along);
            float[] before = on(Math.max(0f, along - 0.02f));
            float[] after = on(Math.min(1f, along + 0.02f));
            Vector3f way = new Vector3f(0, after[1] - before[1], after[0] - before[0]).normalize();
            Vector3f up = new Vector3f(way).cross(1, 0, 0).normalize();
            if (up.y < 0) {
                up.negate();
            }
            for (int k = 0; k <= around; k++) {
                double angle = 2 * Math.PI * k / around;
                points.add(new Vector3f(0, here[1], here[0])
                        .add((float) Math.cos(angle) * here[2], 0, 0)
                        .add(new Vector3f(up).mul((float) Math.sin(angle) * here[3])));
                uvs.add(new float[] {(float) k / around, along});
            }
        }
        mesh(FOLDER + "pyre_stream", new Grid(around, points, uvs));
    }

    /** {@link #STREAM} at {@code along} of its length, smoothly from one step to the next. */
    private static float[] on(float along) {
        float at = along * (STREAM.length - 1);
        int i = Math.min((int) at, STREAM.length - 2);
        float t = at - i;
        float[] a = STREAM[Math.max(0, i - 1)];
        float[] b = STREAM[i];
        float[] c = STREAM[i + 1];
        float[] d = STREAM[Math.min(STREAM.length - 1, i + 2)];
        float[] out = new float[b.length];
        for (int k = 0; k < out.length; k++) {
            out[k] = 0.5f * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t
                    + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
        }
        return out;
    }

    private static void floor() {
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        int cells = 8;
        for (int i = 0; i <= cells; i++) {
            for (int k = 0; k <= cells; k++) {
                float u = (float) k / cells;
                float v = (float) i / cells;
                points.add(new Vector3f((u * 2 - 1) * FLOOR, 0.18f, (v * 2 - 1) * FLOOR));
                uvs.add(new float[] {u, v});
            }
        }
        mesh(FOLDER + "pyre_floor", new Grid(cells, points, uvs));
    }

    // ---- shared

    /** Upright tongues of fire as the arena's own are drawn, up and gone again within their lives. */
    static void flame(ParticleConfig config, float across, float tall) {
        sizes(config, curve(0f, 1f, 0f, 0.2f, 0.22f, 1f, 0.6f, 0.85f, 1f, 0f));
        // not a colour: where in the noise each starts
        config.setStartColor(new RandomColor(0xFF000000, 0xFFFFFFFF));
        float halfWidth = across * FLAME_MARGIN / 2;
        config.setStartSize(new NumberFunction3(between(0.7f * halfWidth, halfWidth), between(0.65f * tall / 2, tall / 2),
                NumberFunction.constant(1f)));
        round(config, across * 0.17f, 1f);
        ParticleRendererSetting renderer = config.renderer;
        renderer.setRenderMode(ParticleRendererSetting.Mode.VerticalBillboard);
        renderer.setPivot(new Vector3f(0f, 0.5f, 0f));
        renderer.setMaxParticleSize(0f);
        renderer.setSortByDistance(true);
        renderer.setVertexSortingMode(RendererSetting.SortMode.DISTANCE);
        shader(config, "flame", BlendMode.Preset.ALPHA,
                Map.of("Flame", new float[] {across, tall, FLAME_MARGIN, 0}));
    }

    private static final float FLAME_MARGIN = 1.5f;

    static void round(ParticleConfig config, float radius, float thickness) {
        Circle circle = new Circle();
        circle.setRadius(radius);
        circle.setRadiusThickness(thickness);
        config.shape.setShape(circle);
    }

    static void ball(ParticleConfig config, float radius) {
        Sphere sphere = new Sphere();
        sphere.setRadius(radius);
        config.shape.setShape(sphere);
    }

    private static void cone(ParticleConfig config, float angle, float radius) {
        Cone cone = new Cone();
        cone.setAngle(angle);
        cone.setRadius(radius);
        config.shape.setShape(cone);
    }

    static void rises(ParticleConfig config, float least, float most) {
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(
                NumberFunction.constant(0f), between(least, most), NumberFunction.constant(0f)));
    }

    private static void down(ParticleConfig config, float speed) {
        config.velocityOverLifetime.setEnable(true);
        config.velocityOverLifetime.setLinear(new NumberFunction3(0, -speed, 0));
    }

    // ---- pictures

    /** A burning rim, torn on its inside, white. */
    private static void scorch(NativeImage image, Random random) {
        int n = image.getWidth();
        float[] phases = phases(random);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f - n / 2f) / (n / 2f);
                float dy = (y + 0.5f - n / 2f) / (n / 2f);
                float r = (float) Math.hypot(dx, dy);
                float depth = 0.10f + 0.035f * torn((float) Math.atan2(dy, dx), phases);
                float inside = Math.clamp(1 - (RIM - r) / Math.max(0.03f, depth), 0f, 1f);
                float outside = Math.clamp(1 - (r - RIM) / 0.05f, 0f, 1f);
                white(image, x, y, r <= RIM ? inside * inside : outside * outside);
            }
        }
    }

    /** A wave running outwards: sharp at its front, thinning out behind it, white. */
    private static void ring(NativeImage image, Random random) {
        int n = image.getWidth();
        float[] phases = phases(random);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float dx = (x + 0.5f - n / 2f) / (n / 2f);
                float dy = (y + 0.5f - n / 2f) / (n / 2f);
                float torn = torn((float) Math.atan2(dy, dx), phases);
                float r = (float) Math.hypot(dx, dy) + 0.008f * torn;
                float behind = Math.clamp(1 - (0.94f - r) / (0.22f + 0.05f * torn), 0f, 1f);
                float front = Math.clamp((0.99f - r) / 0.05f, 0f, 1f);
                white(image, x, y, behind * behind * behind * front);
            }
        }
    }

    /** Three gashes side by side, each thick in its middle and drawn out to a point, white. */
    private static void rend(NativeImage image, Random random) {
        int n = image.getWidth();
        float[] bend = {0.10f, 0.13f, 0.09f};
        float[] at = {-0.42f, 0f, 0.4f};
        float[] tall = {0.72f, 0.93f, 0.66f};
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                float u = (x + 0.5f - n / 2f) / (n / 2f);
                float v = (y + 0.5f - n / 2f) / (n / 2f);
                float light = 0;
                for (int i = 0; i < at.length; i++) {
                    float down = (v - 0.06f * i) / tall[i];
                    if (Math.abs(down) >= 1) {
                        continue;
                    }
                    float aside = u - at[i] - v * 0.22f + bend[i] * (1 - down * down);
                    float half = 0.105f * (float) Math.pow(1 - down * down, 1.4);
                    float edge = Math.abs(aside) / Math.max(half, 1e-4f);
                    light = Math.max(light, Math.clamp((1 - edge) * 2.6f, 0f, 1f)
                            + 0.3f * (float) Math.exp(-edge * edge * 0.35f) * (1 - Math.abs(down)));
                }
                white(image, x, y, light);
            }
        }
    }

    private static float[] phases(Random random) {
        float[] phases = new float[7];
        for (int i = 0; i < phases.length; i++) {
            phases[i] = random.nextFloat() * 6.28f;
        }
        return phases;
    }

    /** Uneven round a circle, about −3 to 3: whole waves, so a picture of it has no seam. */
    private static float torn(float angle, float[] phases) {
        float torn = 0;
        for (int i = 0; i < phases.length; i++) {
            torn += (float) Math.sin(angle * (5 + 4 * i) + phases[i]) / (1 + i * 0.5f);
        }
        return torn;
    }
}
