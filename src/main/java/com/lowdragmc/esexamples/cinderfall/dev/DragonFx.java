package com.lowdragmc.esexamples.cinderfall.dev;

import static com.lowdragmc.esexamples.cinderfall.dev.FxParts.*;

import com.lowdragmc.entitystudio.runtime.asset.AssetFolders;
import com.lowdragmc.esexamples.cinderfall.DragonLeaps;
import com.lowdragmc.esexamples.cinderfall.DragonSignatures;
import com.lowdragmc.esexamples.cinderfall.RetinueComponent;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.gameobject.IFXObject;
import com.lowdragmc.photon.client.gameobject.emitter.data.ValueSpace;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.BlendMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.RandomConstant;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Hemisphere;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The effects of the dragon's its art has none for, as Photon effects: what its blows and its fire look like where they
 * land, where a blow is about to come down, its catching fire and its burning after, and the great head's fire over the
 * whole of its arena.
 *
 * <p>Its fire is {@link FlameFx}'s, and where the great head breathes the dragon's own breath, as much larger as the head
 * is. One made round the whole body has its front at +Z.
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
    static final String BURNING_AWAY = "burning_away";
    static final String PYRE = "pyre";
    private static final String LANE = "lane_mark";

    private static final String GLOW = "lava/glow";
    private static final String PUFFS = "lava/puffs";
    private static final String EMBER = "ambient/ember";
    private static final String ASH = "ambient/ash";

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
        burningAway();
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
        lane.config.renderer.setOrderInLayer(ON_THE_GROUND);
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

    /** Caught in fire: it breaks over one, tears off and goes up. */
    private static void hitFire() {
        ParticleEmitter gout = once("Gout", 2, 0, 18);
        gout.config.setStartLifetime(between(13, 18));
        FlameFx.bursts(gout.config, 1.5f, 1.1f);
        ball(gout.config, 0.2f);
        rises(gout.config, 0.6f, 1.8f);
        ParticleEmitter licks = flow("Licks", 1.2f, 1, 6, 15);
        licks.config.setStartLifetime(between(9, 15));
        FlameFx.licks(licks.config, 1.05f, 1.1f);
        round(licks.config, 0.45f, 1f);
        licks.config.shape.setPosition(new NumberFunction3(0, 0.2f, 0));
        rises(licks.config, 1.2f, 4.2f);
        write(FOLDER + HIT_FIRE, List.of(over(flash(0.8f, 4)), gout, licks, sparks(12, 6f, 0),
                embers(16, 2f, 0.6f, 0)), box(4, 6));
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
        FlameFx.embers(config, 0.07f, 0.18f, 2.6f);
        round(config, around, 1f);
        rises(config, 0.4f * speed, 1.6f * speed);
        wander(config, 0.8f, 0.5f);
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
        float speed = FALLS_FROM * 20f / FALLS_IN;
        ParticleEmitter glow = once("Glow", 1, lands - FALLS_IN, FALLS_IN);
        glow.config.setStartSize(cube(NumberFunction.constant(2.1f)));
        colors(glow.config, 0xFFFFA850, 0xFFFF9038);
        picture(glow.config, GLOW, BlendMode.Preset.ADDITIVE, 1.9f, 0f);
        glow.config.shape.setShape(new Dot());
        glow.config.shape.setPosition(new NumberFunction3(0, FALLS_FROM, 0));
        down(glow.config, speed);
        parts.add(glow);
        // what it is made of falls with it, and is left behind bit by bit
        ParticleEmitter trail = falling("Trail", 0.6f, 34, 0.12f * speed);
        FlameFx.fumes(trail.config, 2.6f, 0.45f, 0.9f);
        trail.config.renderer.setOrderInLayer(-1);
        parts.add(trail);
        ParticleEmitter tail = falling("Tail", 1.6f, 15, 0.5f * speed);
        FlameFx.licks(tail.config, 3.4f, 1f);
        parts.add(tail);
        ParticleEmitter ball = falling("Ball", 1.4f, 13, 0.88f * speed);
        FlameFx.bursts(ball.config, 2.7f, 1.15f);
        ball.config.renderer.setOrderInLayer(1);
        parts.add(ball);
        ParticleEmitter shed = falling("Shed", 2.5f, 18, 0.5f * speed);
        FlameFx.embers(shed.config, 0.08f, 0.2f, 2.4f);
        wander(shed.config, 3f, 0.5f);
        parts.add(shed);
        parts.addAll(blast(reach, lands));
        write(FOLDER + EMBER_FALL, parts, box(reach + 4, FALLS_FROM + 6));
    }

    /** What comes off a ball of fire all its way down, {@code perTick} of it, itself falling at {@code speed}. */
    private static ParticleEmitter falling(String name, float perTick, int lifetime, float speed) {
        ParticleEmitter emitter = flow(name, perTick, ticks(DragonSignatures.EMBER_FALLS_FOR) - FALLS_IN, FALLS_IN, lifetime);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(0.6f * lifetime, lifetime));
        ball(config, 0.3f);
        config.shape.setPosition(new NumberFunction3(NumberFunction.constant(0f),
                curve(0f, FALLS_FROM, 0f, 1f, 1f, 0f), NumberFunction.constant(0f)));
        down(config, speed);
        return emitter;
    }

    /**
     * A burst of fire {@code reach} wide, {@code after} ticks in: one ball of it over smaller ones thrown out, a ring,
     * smoke, sparks, and the ground left burning.
     */
    private static List<ParticleEmitter> blast(float reach, int after) {
        ParticleEmitter flash = once("Flash", 1, after, 5);
        flash.config.setStartSize(cube(NumberFunction.constant(reach * 1.5f)));
        sizes(flash.config, curve(0f, 1f, 0f, 1f, 1f, 0.4f));
        colors(flash.config, 0xFFFFF0D0, 0xFFFFA850, 0x00FF6018);
        picture(flash.config, GLOW, BlendMode.Preset.ADDITIVE, 3f, 0f);

        ParticleEmitter thrown = once("Thrown", 6, after, 24);
        thrown.config.setStartLifetime(between(15, 24));
        FlameFx.bursts(thrown.config, reach * 1.1f, 1.05f);
        round(thrown.config, reach * 0.45f, 0.3f);
        thrown.config.shape.setPosition(new NumberFunction3(0, reach * 0.4f, 0));
        thrown.config.setStartSpeed(between(1.2f * reach, 2.2f * reach));
        rises(thrown.config, 0.2f * reach, 0.9f * reach);
        thrown.config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.35f, 0.3f, 1f, 0.12f));
        ParticleEmitter burst = once("Burst", 2, after, 26);
        burst.config.setStartLifetime(between(20, 26));
        FlameFx.bursts(burst.config, reach * 2f, 1.15f);
        burst.config.shape.setShape(new Dot());
        burst.config.shape.setPosition(new NumberFunction3(0, reach * 0.75f, 0));
        rises(burst.config, 0.5f * reach, 0.8f * reach);
        burst.config.renderer.setOrderInLayer(1);
        ParticleEmitter burning = once("Burning", 5, after + 2, 40);
        burning.config.setStartLifetime(between(24, 40));
        round(burning.config, reach * 0.75f, 0.9f);
        FlameFx.stands(burning.config, reach * 0.7f, 1f);

        ParticleEmitter ring = shock("Ring", reach * 1.7f, after, 9);
        ParticleEmitter burnt = once("Burnt", 1, after, 50);
        burnt.config.setStartSize(cube(NumberFunction.constant(reach)));
        flat(burnt.config);
        burnt.config.setStartRotation(new NumberFunction3(
                NumberFunction.constant(0f), between(0f, 360f), NumberFunction.constant(0f)));
        colors(burnt.config, 0xD0381810, 0xC0281410, 0x00201010);
        picture(burnt.config, FOLDER + "halo", BlendMode.Preset.ALPHA, 1f, 0f);
        return List.of(burnt, ring, flash, burning, thrown, burst, smoke(4, reach, after + 6), sparks(18, 9f, after),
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
        ParticleEmitter emitter = once("Smoke", count, after + 3, 40);
        ParticleConfig config = emitter.config;
        config.setStartLifetime(between(24, 40));
        FlameFx.fumes(config, around * 1.9f, 0.5f, 1f);
        round(config, around * 0.5f, 1f);
        config.shape.setPosition(new NumberFunction3(0, around * 0.5f, 0));
        rises(config, 0.9f, 2.4f);
        config.renderer.setOrderInLayer(-1);
        return emitter;
    }

    /** One cough of fire out of its mouth, the mouth's own way (+y). */
    private static void cough() {
        ParticleEmitter gust = flow("Gust", 2.4f, 0, 5, 15);
        ParticleConfig config = gust.config;
        config.setStartLifetime(between(9, 15));
        config.setStartSpeed(between(8f, 21f));
        FlameFx.bursts(config, 2f, 1.1f);
        cone(config, 8f, 0.2f);
        sizes(config, curve(0f, 1.4f, 0f, 0.35f, 1f, 1f));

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
        ParticleEmitter pillar = once("Pillar", 3, 2, comes + 14);
        round(pillar.config, 0.4f, 1f);
        FlameFx.stands(pillar.config, 3f, 1.05f);
        ParticleEmitter licks = flow("Licks", 0.7f, 4, comes, 16);
        licks.config.setStartLifetime(between(10, 16));
        FlameFx.licks(licks.config, 1.7f, 1f);
        round(licks.config, 0.5f, 1f);
        licks.config.shape.setPosition(new NumberFunction3(0, 1.4f, 0));
        rises(licks.config, 1.5f, 4.5f);
        write(FOLDER + RISE, List.of(crack, pillar, licks, smoke(3, 1.1f, comes), sparks(10, 6f, 2),
                embers(14, 2.2f, 0.7f, 3)), box(5, 8));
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

        ParticleEmitter bloom = once("Bloom", 3, bursts, 26);
        bloom.config.setStartLifetime(between(18, 26));
        FlameFx.bursts(bloom.config, 6.5f, 1.15f);
        ball(bloom.config, 1.4f);
        bloom.config.shape.setPosition(new NumberFunction3(0, 2.6f, 0));
        rises(bloom.config, 1f, 3f);

        // the wave: fire all round, running out as far as it burns, and what it throws up before it
        hoop();
        float reach = DragonMoveAssets.KINDLE_REACH + 1f;
        List<ParticleEmitter> parts = new ArrayList<>(List.of(heat, drawn, shock("Wave", reach, bursts, 10), flash));
        for (int i = 0; i < 2; i++) {
            float tall = 3.6f - 1.2f * i;
            ParticleEmitter wave = once("Wave of fire " + (i + 1), 1, bursts + 1 + 3 * i, 17);
            lies(wave.config, FOLDER + "hoop");
            wave.config.setStartSize(new NumberFunction3(1f, FlameFx.page(tall), 1f));
            wave.config.sizeOverLifetime.setEnable(true);
            Curve out = curve(0f, reach, 0f, 0.2f, 0.45f, 0.76f, 1f, 1f);
            wave.config.sizeOverLifetime.setSize(new NumberFunction3(out, NumberFunction.constant(1f), out));
            // whole pages: it closes
            int pages = Math.round(2 * (float) Math.PI * 0.75f * reach / FlameFx.pageOf(tall));
            FlameFx.along(wave.config, pages, 0f, 1.1f, 0f, 0f);
            parts.add(wave);
        }
        for (int i = 0; i < 2; i++) {
            ParticleEmitter thrown = once("Thrown " + (i + 1), 9 + 5 * i, bursts + 1 + 3 * i, 24);
            thrown.config.setStartLifetime(between(14, 24));
            FlameFx.bursts(thrown.config, 3.4f - 0.6f * i, 1.05f);
            round(thrown.config, 2.5f + 2.5f * i, 0.2f);
            thrown.config.setStartSpeed(between(4f, 9f));
            thrown.config.shape.setPosition(new NumberFunction3(0, 1.2f, 0));
            rises(thrown.config, 0.6f, 2.4f);
            thrown.config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.4f, 0.4f, 1f, 0.1f));
            parts.add(thrown);
        }
        parts.add(bloom);
        parts.add(embers(50, 4.5f, 6f, bursts));
        parts.add(smoke(9, 5f, bursts + 6));
        write(FOLDER + KINDLE, parts, box(14, 14));
    }

    /** Round the origin a block away and a block high, its picture once along it. */
    private static void hoop() {
        int around = 48;
        List<Vector3f> points = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        for (int row = 0; row <= 1; row++) {
            for (int k = 0; k <= around; k++) {
                double angle = 2 * Math.PI * k / around;
                points.add(new Vector3f((float) Math.cos(angle), 1 - row, (float) Math.sin(angle)));
                uvs.add(new float[] {(float) k / around, row});
            }
        }
        mesh(FOLDER + "hoop", new Grid(around, points, uvs));
    }

    /** What it burns with all through its second phase, at each of the places it does. */
    private static void ablaze() {
        // left in the air behind it as it goes
        ParticleEmitter fire = emitter("Fire", 1.5f, 18, 0f);
        ParticleConfig config = fire.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(11, 18));
        FlameFx.licks(config, 2.1f, 1.25f);
        ball(config, 0.45f);
        rises(config, 0.8f, 2.8f);
        ParticleEmitter fumes = emitter("Smoke", 0.07f, 34, 0f);
        config = fumes.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(22, 34));
        FlameFx.fumes(config, 1.7f, 0.42f, 1f);
        ball(config, 0.4f);
        rises(config, 1.6f, 3f);
        config.renderer.setOrderInLayer(-1);
        ParticleEmitter embers = emitter("Embers", 0.22f, 26, 0f);
        config = embers.config;
        config.setAutoPrewarm(false);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.setStartLifetime(between(14, 26));
        FlameFx.embers(config, 0.07f, 0.17f, 2.6f);
        ball(config, 0.6f);
        config.velocityOverLifetime.setSpace(ValueSpace.World);
        rises(config, 1f, 3f);
        wander(config, 0.8f, 0.5f);
        write(FOLDER + ABLAZE, List.of(fumes, fire, embers), box(5, 6));
    }

    /** A piece of it as it lies dead, the middle of it and how far round that the hide is: ahead of it +Z, its left +X. */
    private record Lies(float x, float y, float z, float around) {}

    /** Measured on the last pose of its death. */
    private static final List<Lies> LYING = List.of(
            new Lies(-1.1f, 1.9f, 4.6f, 0.9f), new Lies(-1.9f, 1.2f, 6.8f, 0.9f), new Lies(-0.5f, 1.8f, 2.4f, 1.2f),
            new Lies(-0.4f, 1.6f, 0.4f, 1.6f), new Lies(4f, 1.8f, 1.8f, 1.6f), new Lies(-5f, 1f, 2f, 1.6f),
            new Lies(-0.4f, 1.4f, -2.2f, 1.7f), new Lies(7.4f, 1f, -0.2f, 1.6f), new Lies(-8.4f, 1f, -0.2f, 1.6f),
            new Lies(-0.6f, 1.2f, -4.6f, 1.1f), new Lies(-1.4f, 1f, -7f, 1f), new Lies(-3f, 0.9f, -9.2f, 0.9f),
            new Lies(-5.4f, 0.9f, -10.6f, 0.8f));

    /**
     * What goes up from the edge of the fire as it eats its way along the body ({@link DragonSkin}): embers, flakes of
     * its hide, and thin smoke. Laid out over the body as it lies.
     */
    private static void burningAway() {
        List<ParticleEmitter> parts = new ArrayList<>();
        for (int i = 0; i < LYING.size(); i++) {
            Lies piece = LYING.get(i);
            float around = piece.around();
            float away = new Vector3f(piece.x(), piece.y(), piece.z()).distance(DragonSkin.WOUND);
            int comes = Math.max(0, ticks(DragonSkin.reaches(away) * DragonAssets.BURNS_FOR) - 9);

            ParticleEmitter embers = flow("Embers " + (i + 1), 3.6f * around, comes, 20, 50);
            ParticleConfig config = embers.config;
            config.setStartLifetime(between(20, 50));
            config.setStartSize(cube(size(0.08f, 0.2f)));
            about(config, piece);
            rises(config, 0.8f, 3.6f);
            wander(config, 1.1f, 0.45f);
            sizes(config, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
            colors(config, 0xFFFFD890, 0xFFFF9030, 0xFFD03A14);
            picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.4f, 0f);

            ParticleEmitter flakes = flow("Ash " + (i + 1), 3.2f * around, comes, 22, 70);
            config = flakes.config;
            config.setStartLifetime(between(36, 70));
            config.setStartSize(cube(size(0.12f, 0.32f)));
            about(config, piece);
            tumbles(config, 160f);
            rises(config, 0.5f, 2.2f);
            wander(config, 1.3f, 0.3f);
            sheet(config, 4);
            colors(config, 0xFFFF8A38, 0xFF7A3420, 0xFF342A28, 0xFF2A2626, 0xD0282424, 0x00282424);
            picture(config, ASH, BlendMode.Preset.ALPHA, 1f, 0f);
            parts.add(flakes);
            parts.add(embers);
            if (i % 2 == 0) {
                ParticleEmitter fumes = once("Smoke " + (i + 1), 2, comes + 6, 40);
                config = fumes.config;
                config.setStartLifetime(between(26, 40));
                FlameFx.fumes(config, 2.4f, 0.32f, 0.6f);
                about(config, piece);
                rises(config, 0.8f, 1.8f);
                config.renderer.setOrderInLayer(-1);
                parts.add(fumes);
            }
        }
        write(FOLDER + BURNING_AWAY, parts, box(30, 16));
    }

    /** Has the particles start about {@code piece}. */
    private static void about(ParticleConfig config, Lies piece) {
        ball(config, piece.around());
        config.shape.setPosition(new NumberFunction3(piece.x(), piece.y(), piece.z()));
        // it lies on the ground: flatter than it is wide
        config.shape.setScale(new NumberFunction3(1f, 0.6f, 1f));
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

    /** The floor's rim. */
    private static final float FLOOR = 27.5f;

    private static final float COMES_DOWN = DragonSignatures.PYRE_COMES_DOWN;

    /** The great head's mouth: ahead of the middle, and up. */
    private static final Vector3f MOUTH = new Vector3f(0f, 7.1f, 23.4f);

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
        glows.config.renderer.setOrderInLayer(ON_THE_GROUND);
        colors(glows.config, 0x00FF0000, 0x60FF0000, 0xA0FF0000, 0xC0FF0000, 0xE0FF0000, 0xFFFF0000, 0x00FF0000);
        shader(glows.config, "pyre_floor", BlendMode.Preset.ALPHA,
                Map.of("Floor", new float[] {FLOOR, COMES_DOWN, 1, 0}, "Clear", clear));
        parts.add(glows);

        int inhales = ticks(DragonMoveAssets.PYRE_BREATHES_IN);
        ParticleEmitter breath = flow("Breath", 7f, comes - inhales, inhales - 6, 16);
        ParticleConfig config = breath.config;
        config.setStartLifetime(between(11, 16));
        config.setStartSpeed(between(-14f, -9f));
        config.setStartSize(cube(size(0.18f, 0.42f)));
        config.shape.setPosition(new NumberFunction3(MOUTH.x, MOUTH.y, MOUTH.z));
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
        config.shape.setPosition(new NumberFunction3(MOUTH.x, MOUTH.y, MOUTH.z - 1f));
        config.renderer.setMaxParticleSize(0f);
        sizes(config, curve(0f, 1f, 0f, 0.1f, 0.42f, 0.75f, 0.5f, 1f, 0.9f, 0.9f, 1f, 0.2f));
        colors(config, 0x60FF6A20, 0xFFFFA040, 0xFFFFC880, 0xFFFFB060, 0x00FF7020);
        picture(config, GLOW, BlendMode.Preset.ADDITIVE, 2.4f, 0f);
        parts.add(glow);

        parts.addAll(greatBreath(comes, burns));
        // it strikes the floor and breaks, over and over
        int lands = comes + reaches(0);
        ParticleEmitter breaks = flow("Breaks", 1.5f, lands, burns, 26);
        config = breaks.config;
        config.setStartLifetime(between(17, 26));
        FlameFx.bursts(config, 6.4f, 1.1f);
        FlameFx.smokeless(config);
        round(config, 3.4f, 1f);
        config.shape.setPosition(new NumberFunction3(0, 1.8f, COMES_DOWN));
        config.setStartSpeed(between(3f, 11f));
        rises(config, 0.6f, 3.4f);
        config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.5f, 0.4f, 1f, 0.15f));
        parts.add(breaks);

        ParticleEmitter rolls = flow("Rolls", 0.9f, comes + 10, burns, 40);
        config = rolls.config;
        config.setStartLifetime(between(26, 40));
        FlameFx.fumes(config, 6.5f, 0.42f, 1.1f);
        round(config, 18f, 1f);
        config.shape.setPosition(new NumberFunction3(0, 4.5f, 6f));
        rises(config, 3f, 6.5f);
        config.renderer.setOrderInLayer(-1);
        parts.add(rolls);

        int cools = burns + 30;
        ParticleEmitter floor = once("Floor", 1, lands, cools);
        lies(floor.config, FOLDER + "pyre_floor");
        floor.config.renderer.setOrderInLayer(ON_THE_GROUND);
        // the fire runs out over it, goes out first, and it cools
        int[] burnt = new int[11];
        for (int i = 0; i < burnt.length; i++) {
            float share = i / (burnt.length - 1f);
            float over = DragonSignatures.pyreReaches((lands - comes + share * cools) / 20f) / (FLOOR + COMES_DOWN);
            burnt[i] = (int) (255 * Math.min(1f, 2f * (1f - share))) << 24 | (int) (255 * Math.min(1f, over)) << 16;
        }
        colors(floor.config, burnt);
        shader(floor.config, "pyre_floor", BlendMode.Preset.ALPHA,
                Map.of("Floor", new float[] {FLOOR, COMES_DOWN, 0, 0}, "Clear", clear));
        parts.add(floor);

        // the floor on fire but where it is clear: before the wings, on either side of them and behind
        float wide = DragonSignatures.SHELTER_WIDE + 3.5f;
        float far = DragonSignatures.SHELTER_FAR + 2f;
        parts.addAll(sea("before", 32, 15, comes, burns, new Vector3f(0, 0, 12f), new Vector3f(38f, 0, 14f)));
        for (int side : new int[] {-1, 1}) {
            float middle = (wide + 23.5f) / 2;
            for (int i = 0; i < 2; i++) {
                parts.addAll(sea("beside " + (side < 0 ? "right " : "left ") + (i + 1), 12, 7, comes, burns,
                        new Vector3f(side * middle, 0, -1f - 10f * i), new Vector3f(23.5f - wide, 0, 10f)));
            }
        }
        parts.addAll(sea("behind", 18, 9, comes, burns, new Vector3f(0, 0, -(far + 24f) / 2),
                new Vector3f(32f, 0, 24f - far)));
        // the front of it, rolling out over the floor
        parts.add(front("Front", 7, comes, 8f, 0f, 360f));
        for (int i = 0; i < 4; i++) {
            float away = 14f + 6f * i;
            // on either side: from where a circle so wide comes onto the floor, to before the wings or past them
            float onto = 10f + degrees(Math.acos(Math.min(1f, FLOOR / away)));
            float past = degrees(Math.max(Math.asin(Math.min(1f, (COMES_DOWN - 1f) / away)),
                    Math.acos(Math.min(1f, wide / away))));
            for (boolean left : new boolean[] {true, false}) {
                parts.add(front("Front " + (left ? "left " : "right ") + (i + 1), 5 + i, comes, away,
                        left ? onto : 180f - past, past - onto));
            }
        }

        ParticleEmitter embers = flow("Embers", 9f, comes, burns, 44);
        config = embers.config;
        config.setStartLifetime(between(20, 44));
        FlameFx.embers(config, 0.1f, 0.26f, 2.6f);
        round(config, 22f, 1f);
        rises(config, 2f, 7f);
        wander(config, 1.2f, 0.4f);
        parts.add(embers);
        write(FOLDER + PYRE, parts, box(34, 22));
    }

    private static float degrees(double radians) {
        return (float) Math.toDegrees(radians);
    }

    /**
     * Fire rolling over the floor as the front of it gets {@code away}, round {@code arc} degrees of the circle so
     * wide about where it comes down: from {@code from}, 0 being left of there, towards the dragon.
     */
    private static ParticleEmitter front(String name, int count, int comes, float away, float from, float arc) {
        ParticleEmitter front = once(name, count, comes + reaches(away), 26);
        ParticleConfig config = front.config;
        config.setStartLifetime(between(16, 26));
        FlameFx.bursts(config, 5f, 1.05f);
        FlameFx.smokeless(config);
        Circle round = new Circle();
        round.setRadius(away);
        round.setRadiusThickness(0.15f);
        round.setArc(arc);
        config.shape.setShape(round);
        // a circle's own arc goes from +x to +z: away from the dragon
        config.shape.setRotation(new NumberFunction3(0f, from + arc, 0f));
        config.shape.setPosition(new NumberFunction3(0, 1.6f, COMES_DOWN));
        config.setStartSpeed(between(5f, 12f));
        rises(config, 0.4f, 2f);
        config.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.5f, 0.45f, 1f, 0.1f));
        return front;
    }

    /** The tick after it leaves the mouth that the fire is {@code away} from where it comes down. */
    private static int reaches(float away) {
        int after = 0;
        while (DragonSignatures.pyreReaches(after / 20f) < away) {
            after++;
        }
        return after;
    }

    /**
     * A stretch of the floor on fire from when the fire is over it until there is no more of that, {@code comes} and
     * {@code burns} ticks on: {@code low} long low fires at a time, and {@code tall} that stand up from between them.
     */
    private static List<ParticleEmitter> sea(
            String name, int low, int tall, int comes, int burns, Vector3f at, Vector3f size) {
        int lasts = 24;
        float nearest = (float) Math.hypot(Math.max(0f, Math.abs(at.x) - size.x / 2),
                Math.max(0f, Math.abs(at.z - COMES_DOWN) - size.z / 2));
        int after = reaches(nearest);
        List<ParticleEmitter> parts = new ArrayList<>();
        for (boolean stands : new boolean[] {false, true}) {
            int count = stands ? tall : low;
            // more of them than burn at a time at first: those go out one by one
            ParticleEmitter fires = flow("Sea " + name + (stands ? ", tall" : ""), 1.5f * count / lasts, comes + after,
                    burns - lasts / 3 - after, lasts);
            FxParts.burst(fires.config, count);
            fires.config.setStartLifetime(between(0.7f * lasts, 1.3f * lasts));
            FxParts.box(fires.config, at, size);
            if (stands) {
                FlameFx.stands(fires.config, 4.8f, 1f);
            } else {
                FlameFx.row(fires.config, 9f, 3.4f, 1f);
            }
            parts.add(fires);
        }
        return parts;
    }

    /** What of the dragon's breath the great head's is made of too: not what plays about the dragon's own jaws. */
    private static final List<String> BREATHED = List.of("06 /", "Advection", "Smoke", "Shards", "Motes", "Drifting coals");
    /** The tick the dragon's breath comes at in its effect, after it has drawn it in. */
    private static final int DRAWN_IN = 16;

    private static final float GREATER = 3f;

    /** The dragon's own breath, {@link #GREATER} times as large, out of the great head's mouth and down to the floor. */
    private static List<ParticleEmitter> greatBreath(int comes, int burns) {
        FX breath = new FX();
        try {
            CompoundTag tag = NbtIo.readCompressed(
                    AssetFolders.fileAt(NS + "/fx/" + FOLDER + "sweep" + FX.SUFFIX).toPath(), NbtAccounter.unlimitedHeap());
            breath.deserializeNBT(Minecraft.getInstance().level.registryAccess(), tag);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Vector3f way = new Vector3f(0, -MOUTH.y, COMES_DOWN - MOUTH.z).normalize();
        Quaternionf turned = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way);
        List<ParticleEmitter> parts = new ArrayList<>();
        Set<String> without = new HashSet<>(BREATHED);
        for (IFXObject part : breath.getFxData().objects()) {
            if (!(part instanceof ParticleEmitter emitter)
                    || BREATHED.stream().noneMatch(name -> part.getName().startsWith(name))) {
                continue;
            }
            without.removeIf(name -> part.getName().startsWith(name));
            ParticleConfig config = emitter.config;
            emitter.setName("Breath, " + emitter.getName());
            float after = config.getStartDelay().getFloat(0f, () -> 0f) - DRAWN_IN;
            config.setStartDelay(NumberFunction.constant(comes + after));
            if (config.getDuration() > 1) {
                config.setDuration(burns);
                config.setMaxParticles(400);
                // as much air goes by a mouth that wide
                config.setStartSpeed(times(config.getStartSpeed(), 1.35f));
                config.setStartLifetime(times(config.getStartLifetime(), 1.5f));
                config.emission.setEmissionRate(times(config.emission.getEmissionRate(), 1.6f));
            } else {
                config.setStartLifetime(NumberFunction.constant(burns + 4));
            }
            config.renderer.setMaxParticleSize(0f);
            // over the fire on the floor before it, which it is brighter than
            config.renderer.setOrderInLayer(config.renderer.getOrderInLayer() + 2);
            Vector3f at = emitter.transform().localPosition().mul(GREATER, new Vector3f()).rotate(turned).add(MOUTH);
            emitter.transform().localPosition(at);
            emitter.transform().localRotation(turned);
            emitter.transform().localScale(new Vector3f(GREATER));
            parts.add(emitter);
        }
        if (!without.isEmpty()) {
            throw new IllegalStateException("the dragon's breath has no " + without + " any more");
        }
        return parts;
    }

    private static NumberFunction times(NumberFunction each, float by) {
        return each instanceof RandomConstant random
                ? between(random.getA().floatValue() * by, random.getB().floatValue() * by)
                : NumberFunction.constant(each.getFloat(0f, () -> 0f) * by);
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
