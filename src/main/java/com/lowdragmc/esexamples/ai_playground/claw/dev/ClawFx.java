package com.lowdragmc.esexamples.ai_playground.claw.dev;

import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.claw.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.claw.ClawExample;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import java.util.List;
import net.minecraft.world.phys.AABB;

/** Makes the arcade's effects, most of them called after a {@code Moment}: paper, felt hearts, coins, and what toys are stuffed with. */
final class ClawFx {

    private static final String OWN = ClawExample.NS + ":textures/fx/";
    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";

    private static final int WHITE = 0xFFFFFFFF;
    private static final int PINK = 0xFFFF569E;
    private static final int CYAN = 0xFF5CDEF6;
    private static final int GOLD = 0xFFFFC64A;
    private static final int MINT = 0xFF7AF0B2;
    private static final int RED = 0xFFFF4030;
    private static final int[] DUST = {0xA0E8DCE8, 0x70D8CCDC, 0x00C8BCD0};
    private static final int[] SULK = {0xC0D0C4D8, 0x90A898B8, 0x00806F94};

    private static final AABB SMALL = box(1f, 1.4f);
    private static final AABB NEAR = box(2.6f, 3.4f);
    private static final AABB WIDE = box(4.5f, 5f);
    private static final AABB ROOM = new AABB(-5, -1, -3, 5, 5, 4);

    private ClawFx() {}

    /** Their names, each with a file. */
    static final List<String> NAMES = List.of("coin", "gripped", "slipped", "empty", "refill", "slurp", "nudge", "tilt", "clap", "misclap", "won",
            "double", "pays", "sold", "surprise", "placed", "land", "full", "happening", "big", "broke", "anew", "loves", "sulks", "wet", "pulls", "golden", "air");

    static void build() {
        tries();
        prizes();
        moods();
        lasting();
    }

    /** What the claw does. */
    private static void tries() {
        FxKit.write("coin", SMALL, glints("Star", 3, 0.05f, 0.25f, 0.06f, 0.13f, 12, GOLD));
        FxKit.write("gripped", SMALL, hearts(5, 0.14f, 0.07f, 0.12f, 28), glints("Stars", 6, 0.20f, 0.2f, 0.10f, 0.20f, 16, WHITE));
        FxKit.write("slipped", SMALL, fluff(9, 0.12f, 0.7f, 0.06f, 0.11f, 38), dust(6, 0.16f, 0.32f, 0.10f, 0.6f, 22, DUST));
        FxKit.write("empty", SMALL, dust(8, 0.14f, 0.28f, 0.12f, 0.6f, 26, SULK));
        FxKit.write("refill", SMALL, fluff(9, 0.16f, 0.7f, 0.05f, 0.10f, 44), dust(6, 0.12f, 0.26f, 0.14f, 0.7f, 22, DUST));
        FxKit.write("slurp", SMALL, dust(12, 0.14f, 0.30f, 0.12f, 1.2f, 24, DUST), fluff(9, 0.12f, 1.1f, 0.05f, 0.10f, 38));
        FxKit.write("nudge", SMALL, fluff(6, 0.45f, 0.4f, 0.03f, 0.07f, 40));
        FxKit.write("tilt", NEAR, strokes(14, 0.36f, 0.20f, 0.42f, RED), sparks("Sparks", 34, 3.0f, 18, 0.022f, 0.05f, WHITE, RED, 0x00FF3010),
                flash("Flash", RED, 1.1f, 7, 0.9f), dust(8, 0.12f, 0.26f, 0.12f, 0.7f, 34, SULK));
        FxKit.write("clap", SMALL, notes(4, 0.18f, 0.13f, 0.20f, 26), hearts(3, 0.12f, 0.05f, 0.09f, 24), ring("Ring", PINK, 0.8f, 9, 0, 0.8f));
        FxKit.write("misclap", SMALL, dust(6, 0.12f, 0.24f, 0.12f, 0.5f, 20, SULK));
    }

    /** What is won, put up and changed. */
    private static void prizes() {
        FxKit.write("won", NEAR, paper("Paper", 54, 0.16f, 3.2f, 0.045f, 0.09f, 72), glints("Stars", 14, 0.30f, 0.7f, 0.08f, 0.18f, 30, GOLD),
                flash("Flash", GOLD, 0.9f, 7, 0.8f), ring("Ring", GOLD, 1.5f, 11, 0, 0.9f));
        FxKit.write("double", WIDE, paper("Paper", 120, 0.20f, 4.2f, 0.05f, 0.10f, 92), glints("Stars", 28, 0.5f, 0.9f, 0.09f, 0.22f, 40, GOLD), hearts(12, 0.4f, 0.08f, 0.15f, 46),
                flash("Flash", PINK, 1.4f, 8, 0.9f), ring("Ring", PINK, 2.2f, 13, 0, 1f), ring("Second", CYAN, 2.2f, 13, 5, 1f));
        FxKit.write("pays", SMALL, coins(8, 2.0f, 0.10f, 0.13f, 34), glints("Stars", 5, 0.12f, 0.5f, 0.05f, 0.11f, 18, GOLD));
        FxKit.write("sold", SMALL, coins(14, 2.2f, 0.11f, 0.15f, 36), glints("Stars", 7, 0.18f, 0.6f, 0.06f, 0.13f, 22, GOLD), dust(4, 0.10f, 0.2f, 0.08f, 0.5f, 20, DUST));
        FxKit.write("surprise", NEAR, coins(26, 2.9f, 0.09f, 0.12f, 46), glints("Stars", 26, 0.4f, 0.9f, 0.10f, 0.24f, 40, GOLD), flash("Flash", GOLD, 1.6f, 9, 1.1f),
                paper("Paper", 40, 0.16f, 3.4f, 0.045f, 0.09f, 76), ring("Ring", GOLD, 2.2f, 13, 0, 1f));
        FxKit.write("placed", SMALL, glints("Stars", 14, 0.30f, 0.35f, 0.10f, 0.24f, 30, GOLD), hearts(6, 0.22f, 0.07f, 0.12f, 38));
        FxKit.write("land", SMALL, dust(4, 0.10f, 0.20f, 0.12f, 0.6f, 18, DUST), fluff(3, 0.10f, 0.5f, 0.03f, 0.06f, 30));
        FxKit.write("full", WIDE, again(paper("Paper", 130, 0.5f, 4.4f, 0.06f, 0.12f, 120), 22, 48, 80), glints("Stars", 44, 1.1f, 0.8f, 0.10f, 0.28f, 70, GOLD),
                again(hearts(26, 0.9f, 0.09f, 0.17f, 60), 26, 56), ring("Ring", GOLD, 3.2f, 16, 0, 1f), ring("Second", PINK, 3.2f, 16, 7, 1f), ring("Third", CYAN, 3.2f, 16, 14, 1f));
    }

    /** What the sign says, and how Clutch takes it. */
    private static void moods() {
        FxKit.write("happening", NEAR, sparks("Sparks", 60, 4.4f, 26, 0.03f, 0.075f, WHITE, CYAN, 0x00409CFF), glints("Stars", 22, 0.95f, 0.3f, 0.22f, 0.50f, 30, CYAN), flash("Flash", CYAN, 3.2f, 11, 0.6f));
        FxKit.write("big", NEAR, sparks("Sparks", 80, 5.0f, 30, 0.03f, 0.085f, WHITE, PINK, 0x00FF3090), glints("Stars", 40, 1.2f, 0.4f, 0.22f, 0.60f, 50, PINK),
                flash("Flash", PINK, 3.8f, 13, 0.7f), paper("Paper", 90, 0.8f, 3.0f, 0.07f, 0.13f, 120));
        FxKit.write("broke", NEAR, sparks("Sparks", 40, 2.6f, 30, 0.025f, 0.06f, WHITE, GOLD, 0x00FF5010), dust(16, 0.3f, 0.6f, 0.6f, 0.6f, 60, SULK));
        FxKit.write("anew", NEAR, glints("Stars", 40, 1.2f, 0.3f, 0.20f, 0.50f, 44, MINT), sparks("Sparks", 50, 4.0f, 26, 0.03f, 0.07f, WHITE, MINT, 0x0030D080));
        FxKit.write("loves", SMALL, hearts(9, 0.18f, 0.08f, 0.14f, 46), glints("Stars", 5, 0.2f, 0.4f, 0.05f, 0.12f, 26, GOLD));
        FxKit.write("sulks", SMALL, dust(6, 0.12f, 0.24f, 0.08f, 0.4f, 38, SULK));
    }

    /** What goes on for as long as something is different, played again and again, and the air. */
    private static void lasting() {
        FxKit.write("wet", box(1.4f, 2f), bubbles());
        FxKit.write("pulls", SMALL, inwards(CYAN), strokes(2, 0.20f, 0.08f, 0.16f, CYAN));
        FxKit.write("golden", SMALL, glints("Stars", 3, 0.16f, 0.12f, 0.05f, 0.13f, 26, GOLD));
        FxKit.write("air", ROOM, motes("Pink", 0.16f, 0x90FFA0CC), motes("Cyan", 0.14f, 0x80A0E8FF));
    }

    // ---- what flies

    private static ParticleEmitter dust(int count, float least, float most, float around, float speed, int life, int... argb) {
        ParticleEmitter e = burst("Dust", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.55f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.05f, 0.05f), between(0.04f, 0.18f), between(-0.05f, 0.05f)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.25f, 0.34f, 1f, 0.07f));
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(between(-30, 30));
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1.4f, 0f, 0.28f, 0.15f, 0.66f, 1f, 1f));
        FxKit.drawnWith(p.renderer, picture(OWN + "puff.png", false, 0.85f, 0.08f));
        colors(p, argb);
        return e;
    }

    /** It hangs in the air for a while. */
    private static ParticleEmitter fluff(int count, float around, float speed, float least, float most, int life) {
        ParticleEmitter e = burst("Fluff", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        floats(p, 0.08f, 0.26f);
        FxKit.tiles(p, 4);
        colors(p, WHITE, WHITE, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "fluff.png", false, 0.85f, 0f));
        return e;
    }

    private static ParticleEmitter paper(String name, int count, float around, float speed, float least, float most, int life) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 38f, around);
        floats(p, 0.35f, 0.75f);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.22f, 0.42f, 1f, 0.22f));
        FxKit.tiles(p, 4);
        FxKit.tumble(p, 420f);
        FxKit.drawnWith(p.renderer, picture(OWN + "confetti.png", false, 1f, 0f));
        return e;
    }

    /** A third as many again at each of {@code ticks}. */
    private static ParticleEmitter again(ParticleEmitter e, int... ticks) {
        int count = e.config.getMaxParticles();
        FxKit.again(e.config, ticks);
        for (int i = 1; i <= ticks.length; i++) {
            e.config.emission.getBursts().get(i).setCount(constant(count / 3f));
        }
        e.config.setDuration(e.config.getDuration() + ticks[ticks.length - 1]);
        e.config.setMaxParticles(count * (3 + ticks.length) / 3 + 1);
        return e;
    }

    /** Down slowly, turning. */
    private static void floats(ParticleConfig p, float slow, float fast) {
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.12f, 0.12f), between(-fast, -slow), between(-0.12f, 0.12f)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.25f, 0.35f, 1f, 0.12f));
        FxKit.wander(p, 0.14f, 0.9f);
        FxKit.tumble(p, 130f);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.08f, 1f, 0.85f, 1f, 1f, 0f));
    }

    /** Up, swaying, and gone with a little jump. */
    private static ParticleEmitter hearts(int count, float around, float least, float most, int life) {
        ParticleEmitter e = burst("Hearts", count, 0, life);
        rises(e.config, around, least, most, life, 0.25f, 0.65f);
        FxKit.tiles(e.config, 2);
        FxKit.drawnWith(e.config.renderer, picture(OWN + "heart.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter notes(int count, float around, float least, float most, int life) {
        ParticleEmitter e = burst("Notes", count, 0, life);
        rises(e.config, around, least, most, life, 0.45f, 0.9f);
        FxKit.tiles(e.config, 2);
        FxKit.drawnWith(e.config.renderer, picture(OWN + "note.png", false, 1f, 0f));
        return e;
    }

    private static void rises(ParticleConfig p, float around, float least, float most, int life, float slow, float fast) {
        p.setStartLifetime(between(0.55f * life, life));
        p.setStartSpeed(between(0.05f, 0.5f));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        FxKit.rise(p, slow, fast);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.4f, 0.7f, 1f, 0.35f));
        FxKit.wander(p, 0.12f, 0.8f);
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(-22, 22)));
        sizes(p, curve(0f, 1.3f, 0f, 0f, 0.14f, 0.95f, 0.24f, 0.75f, 0.82f, 0.78f, 0.9f, 0.95f, 1f, 0f));
    }

    /** Coins that fly up, turn as they do and fall. */
    private static ParticleEmitter coins(int count, float speed, float least, float most, int life) {
        ParticleEmitter e = burst("Coins", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 5));
        p.setStartLifetime(between(0.7f * life, life));
        p.setStartSpeed(between(0.55f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 24f, 0.05f);
        FxKit.fall(p, 4.2f, 4.8f);
        FxKit.tiles(p, 4);
        p.uvAnimation.setCycle(5f);
        FxKit.tumble(p, 90f);
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.1f, 1f, 0.88f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "coin.png", false, 1.05f, 0f));
        return e;
    }

    // ---- light

    private static ParticleEmitter flash(String name, int argb, float wide, int life, float glow) {
        ParticleEmitter e = burst(name, 1, 0, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.2f, 1f, 1f, 0.3f));
        colors(p, argb, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, glow, 0.12f));
        return e;
    }

    /** Runs outwards, towards whoever looks. */
    private static ParticleEmitter ring(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.renderer.setMaxParticleSize(0f);
        sizes(p, curve(0f, 1f, 0f, 0.15f, 0.35f, 0.72f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xA0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    /** One ring after the other that closes about the claw. */
    private static ParticleEmitter inwards(int argb) {
        ParticleEmitter e = burst("Pull", 1, 0, 16);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.75f, 0.75f));
        p.shape.setShape(new Dot());
        sizes(p, curve(0f, 1f, 0f, 1f, 1f, 0.12f));
        colors(p, argb & 0xFFFFFF, argb & 0xFFFFFF | 0xB0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, 1.2f, 0f));
        return e;
    }

    private static ParticleEmitter strokes(int count, float around, float least, float most, int argb) {
        ParticleEmitter e = burst("Strokes", count, 0, 12);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 7));
        p.setStartLifetime(between(3, 6));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        FxKit.tiles(p, 4);
        colors(p, WHITE, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "bolt.png", true, 1.9f, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int life, float least, float most, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.4f * life, life));
        p.setStartSpeed(between(0.25f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, 0.10f);
        FxKit.slowDown(p);
        FxKit.fall(p, 1f, 2.4f);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.7f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.2f, 0f));
        return e;
    }

    /** Stars that twinkle, one after the other. */
    private static ParticleEmitter glints(String name, int count, float around, float up, float least, float most, int life, int argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 0.3f * life));
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        FxKit.rise(p, 0.2f * up, up);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 1f, 0.25f));
        FxKit.tumble(p, 90f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.5f, 0.45f, 0.7f, 0.9f, 1f, 0f));
        colors(p, WHITE, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "star.png", true, 1.6f, 0f));
        return e;
    }

    // ---- what is always there

    private static ParticleEmitter bubbles() {
        ParticleEmitter e = burst("Bubbles", 5, 0, 70);
        ParticleConfig p = e.config;
        p.setStartDelay(between(0, 16));
        p.setStartLifetime(between(36, 70));
        p.setStartSize(size(0.04f, 0.12f));
        FxKit.room(p, 1.1f, 0.2f, 1.1f);
        FxKit.rise(p, 0.10f, 0.32f);
        FxKit.wander(p, 0.10f, 0.7f);
        sizes(p, curve(0f, 1.15f, 0f, 0f, 0.12f, 0.87f, 0.94f, 0.87f, 0.98f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + "bubble.png", false, 1f, 0f));
        return e;
    }

    /** Dust in the light of the tubes. */
    private static ParticleEmitter motes(String name, float perTick, int argb) {
        ParticleEmitter e = steady(name, perTick, 260);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(150, 260));
        p.setStartSize(size(0.008f, 0.022f));
        FxKit.room(p, 7.4f, 3.4f, 4.6f);
        p.shape.setPosition(new NumberFunction3(0, 1.9, 0.7));
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.03f, 0.04f), between(-0.02f, 0.03f), between(-0.03f, 0.03f)));
        FxKit.wander(p, 0.05f, 0.4f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, argb & 0xFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.1f, 0f));
        return e;
    }
}
