package com.lowdragmc.esexamples.ai_playground.tabletop.dev;

import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.between;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.box;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.burst;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.colors;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.constant;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.curve;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.picture;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.size;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.sizes;
import static com.lowdragmc.esexamples.ai_playground.tabletop.dev.FxKit.steady;

import com.lowdragmc.esexamples.ai_playground.tabletop.TabletopExample;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import net.minecraft.world.phys.AABB;

/** Makes the nursery's effects, each called after its {@code Cue}: toys lose screws, mice stuffing, and houses their bricks. */
final class TabletopFx {

    private static final String OWN = TabletopExample.NS + ":textures/fx/";
    private static final String GLOW = "photon:textures/kila/glow.png";
    private static final String RING = "photon:textures/kila/ring.png";

    /** Dust of the floor, and the smoke of toy powder: as the lamp shows them. */
    private static final int[] DUST = {0xB8B89C80, 0x90B09880, 0x00A89480};
    private static final int[] SMOKE = {0xD8E8E0D4, 0xA8B8B2B0, 0x0088848C};
    private static final int[] SOOT = {0xC8504A4C, 0xA0403C42, 0x00302E36};
    private static final int GOLD = 0xFFFFD070;
    private static final int FIRE = 0xFFFFA040;
    private static final int COLD = 0xFFE8F2FF;

    private static final AABB SMALL = box(1.2f, 1.6f);
    private static final AABB NEAR = box(3.5f, 4f);
    private static final AABB ROOM = new AABB(-13, -2, -9, 13, 9, 9);

    private TabletopFx() {}

    static void build() {
        blows();
        work();
        signs();
        room();
    }

    private static void blows() {
        FxKit.write("hit_toy", SMALL, sparks("Sparks", 7, 1.5f, 9, 0.015f, 0.035f, 0xFFFFFFFF, COLD, 0x00FFC070), bits("Tin", "tin.png", 1, 1.1f, 0.05f, 0.08f, 16, 60f, 0.03f),
                flash("Flash", COLD, 0.22f, 4, 0.9f));
        FxKit.write("hit_mouse", SMALL, fluff(3, 0.05f, 0.7f, 0.05f, 0.10f, 26), glints("Star", 1, 0.01f, 0f, 0.20f, 0.26f, 5, 0xFFFFF4D8));
        FxKit.write("hit_building", SMALL, bits("Chips", "chip.png", 3, 1.6f, 0.04f, 0.08f, 20, 60f, 0.12f), dust("Dust", 3, 0.12f, 0.26f, 0.10f, 0.6f, 18, DUST));
        FxKit.write("musket", SMALL, flash("Flash", FIRE, 0.40f, 3, 1.6f), dust("Smoke", 4, 0.10f, 0.24f, 0.03f, 0.6f, 26, SMOKE), sparks("Sparks", 4, 1.4f, 6, 0.012f, 0.028f, 0xFFFFFFFF, FIRE, 0x00FF6010));
        FxKit.write("sling", SMALL, dust("Dust", 1, 0.08f, 0.14f, 0.02f, 0.3f, 12, DUST));
        FxKit.write("tower", SMALL, dust("Dust", 2, 0.10f, 0.20f, 0.04f, 0.4f, 14, DUST));
        FxKit.write("cannon", NEAR, flash("Flash", FIRE, 1.1f, 4, 1.8f), dust("Smoke", 12, 0.20f, 0.46f, 0.06f, 1.3f, 40, SMOKE), sparks("Sparks", 16, 2.6f, 10, 0.02f, 0.05f, 0xFFFFFFFF, FIRE, 0x00FF5010),
                ring("Ring", 0xFFFFE8C8, 0.8f, 7, 0, 0.6f));
        FxKit.write("burst", NEAR, flash("Flash", FIRE, 1.7f, 5, 1.7f), ring("Ring", 0xFFFFC890, 1.7f, 8, 0, 1.0f), dust("Smoke", 12, 0.28f, 0.62f, 0.12f, 1.0f, 46, SOOT),
                dust("Low", 14, 0.18f, 0.38f, 0.18f, 2.6f, 26, DUST), sparks("Sparks", 34, 3.6f, 15, 0.02f, 0.055f, 0xFFFFFFFF, FIRE, 0x00E03808),
                bits("Chips", "chip.png", 9, 2.6f, 0.05f, 0.11f, 28, 55f, 0.10f), tongues(5, 0.16f, 0.30f, 12));
        FxKit.write("fall_toy", SMALL, bits("Tin", "tin.png", 9, 2.0f, 0.06f, 0.12f, 34, 50f, 0.06f), sparks("Sparks", 9, 1.8f, 10, 0.014f, 0.034f, 0xFFFFFFFF, GOLD, 0x00FF9030),
                dust("Dust", 5, 0.14f, 0.30f, 0.08f, 0.6f, 24, DUST), glints("Stars", 3, 0.10f, 0.5f, 0.10f, 0.18f, 16, GOLD));
        FxKit.write("fall_mouse", SMALL, fluff(9, 0.07f, 1.0f, 0.07f, 0.15f, 44), bits("Crumbs", "crumb.png", 5, 1.5f, 0.05f, 0.10f, 34, 50f, 0.05f), dust("Dust", 4, 0.14f, 0.28f, 0.08f, 0.6f, 22, DUST));
    }

    private static void work() {
        FxKit.write("gather", SMALL, bits("Chips", "chip.png", 2, 1.0f, 0.03f, 0.05f, 14, 50f, 0.04f), dust("Dust", 1, 0.10f, 0.18f, 0.03f, 0.3f, 14, DUST));
        FxKit.write("bring", SMALL, glints("Stars", 4, 0.10f, 0.5f, 0.08f, 0.15f, 14, GOLD));
        FxKit.write("hammer", SMALL, bits("Chips", "chip.png", 2, 1.2f, 0.03f, 0.06f, 14, 60f, 0.03f), glints("Stars", 1, 0.02f, 0f, 0.12f, 0.18f, 5, 0xFFFFF0D0), dust("Dust", 1, 0.10f, 0.18f, 0.04f, 0.3f, 14, DUST));
        FxKit.write("laid", NEAR, chalk(16, 0.42f, 0.7f, 26), dust("Dust", 8, 0.16f, 0.34f, 0.45f, 0.5f, 22, DUST));
        FxKit.write("built", NEAR, paper("Confetti", 46, 0.35f, 2.8f, 0.06f, 0.12f, 70), glints("Stars", 14, 0.6f, 0.8f, 0.12f, 0.26f, 30, GOLD), ring("Ring", GOLD, 2.4f, 13, 0, 0.9f),
                dust("Dust", 14, 0.2f, 0.4f, 0.5f, 1.3f, 26, DUST));
        FxKit.write("crumble", NEAR, dust("Dust", 34, 0.45f, 1.0f, 0.5f, 1.5f, 70, DUST), dust("Low", 26, 0.3f, 0.6f, 0.6f, 3.0f, 36, DUST),
                bits("Chips", "chip.png", 46, 3.4f, 0.07f, 0.17f, 50, 48f, 0.5f), sparks("Sparks", 30, 3.0f, 20, 0.02f, 0.05f, 0xFFFFFFFF, FIRE, 0x00E03808), flash("Flash", FIRE, 2.0f, 6, 0.9f));
        FxKit.write("burns", SMALL, tongues(2, 0.16f, 0.34f, 17), plume(3, 0.18f, 0.44f, 52), embers(3));
        FxKit.write("trained", SMALL, ring("Ring", GOLD, 0.7f, 9, 0, 0.8f), glints("Stars", 7, 0.16f, 0.7f, 0.08f, 0.17f, 18, GOLD), dust("Dust", 4, 0.12f, 0.24f, 0.12f, 0.6f, 18, DUST));
        FxKit.write("camp", NEAR, ring("Ring", GOLD, 2.9f, 16, 0, 0.8f), glints("Stars", 14, 0.5f, 0.9f, 0.10f, 0.22f, 28, GOLD), paper("Confetti", 22, 0.15f, 2.2f, 0.05f, 0.10f, 60));
    }

    private static void signs() {
        FxKit.write("won", box(6, 8), paper("Confetti", 150, 0.6f, 5.2f, 0.08f, 0.17f, 130), again(paper("More", 90, 0.9f, 4.4f, 0.08f, 0.16f, 130), 16, 34),
                glints("Stars", 40, 1.6f, 1.2f, 0.16f, 0.38f, 60, GOLD), ring("Ring", GOLD, 5f, 22, 0, 0.8f));
    }

    private static void room() {
        FxKit.write("air", ROOM, motes());
        FxKit.write("zed", SMALL, zed());
        FxKit.write("steam", SMALL, steam());
    }

    // ---- what flies

    private static ParticleEmitter dust(String name, int count, float least, float most, float around, float speed, int life, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.55f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.disc(p, around, 1f);
        p.shape.setPosition(new NumberFunction3(0, 0.18 * most, 0));
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.05f, 0.05f), between(0.06f, 0.26f), between(-0.05f, 0.05f)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.25f, 0.34f, 1f, 0.07f));
        cloudy(p);
        colors(p, argb);
        return e;
    }

    private static void cloudy(ParticleConfig p) {
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(0, 360)));
        p.rotationOverLifetime.setEnable(true);
        p.rotationOverLifetime.setRoll(between(-30, 30));
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1.4f, 0f, 0.28f, 0.15f, 0.66f, 1f, 1f));
        FxKit.drawnWith(p.renderer, picture(OWN + "puff.png", false, 1f, 0.10f));
    }

    /** Small hard things that are thrown up, fall down and tumble. */
    private static ParticleEmitter bits(String name, String texture, int count, float speed, float least, float most, int life, float angle, float around) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.35f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, angle, around);
        FxKit.fall(p, 3.6f, 4.8f);
        FxKit.tumble(p, 620f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.85f, 1f, 1f, 0f));
        FxKit.drawnWith(p.renderer, picture(OWN + texture, false, 0.95f, 0f));
        return e;
    }

    /** What a mouse is stuffed with: it hangs in the air for a while. */
    private static ParticleEmitter fluff(int count, float around, float speed, float least, float most, int life) {
        ParticleEmitter e = burst("Fluff", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.ball(p, around);
        floats(p, 0.10f, 0.34f);
        colors(p, 0xFFFFFAF0, 0xFFFFFAF0, 0x00FFFAF0);
        FxKit.drawnWith(p.renderer, picture(OWN + "fluff.png", false, 0.92f, 0f));
        return e;
    }

    private static ParticleEmitter paper(String name, int count, float around, float speed, float least, float most, int life) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSpeed(between(0.3f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 34f, around);
        floats(p, 0.35f, 0.75f);
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.22f, 0.42f, 1f, 0.22f));
        FxKit.tumble(p, 420f);
        FxKit.drawnWith(p.renderer, picture(OWN + "confetti.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter again(ParticleEmitter e, int... ticks) {
        FxKit.again(e.config, ticks);
        e.config.emission.getBursts().forEach(burst -> burst.setCount(constant(50)));
        e.config.setMaxParticles(300);
        return e;
    }

    /** Down slowly, turning. */
    private static void floats(ParticleConfig p, float slow, float fast) {
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.12f, 0.12f), between(-fast, -slow), between(-0.12f, 0.12f)));
        p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 0.25f, 0.35f, 1f, 0.12f));
        FxKit.wander(p, 0.16f, 0.9f);
        FxKit.tumble(p, 130f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 0.5f, 0.08f, 1f, 0.85f, 1f, 1f, 0f));
    }

    private static ParticleEmitter chalk(int count, float around, float speed, int life) {
        ParticleEmitter e = burst("Chalk", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.5f * life, life));
        p.setStartSpeed(between(0.2f * speed, speed));
        p.setStartSize(size(0.14f, 0.30f));
        FxKit.disc(p, around, 0.1f);
        p.shape.setPosition(new NumberFunction3(0, 0.06, 0));
        FxKit.rise(p, 0.05f, 0.35f);
        FxKit.tumble(p, 60f);
        FxKit.tiles(p, 4);
        sizes(p, curve(0f, 1f, 0f, 0.6f, 0.3f, 1f, 1f, 1f));
        colors(p, 0xD0FFFFFF, 0x90FFFFFF, 0x00FFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "dust.png", false, 0.95f, 0f));
        return e;
    }

    // ---- fire

    private static ParticleEmitter tongues(int count, float least, float most, int life) {
        ParticleEmitter e = burst("Flames", count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSize(size(least, most));
        FxKit.disc(p, 0.08f, 1f);
        p.shape.setPosition(new NumberFunction3(0, 0.08, 0));
        FxKit.rise(p, 0.15f, 0.45f);
        FxKit.tiles(p, 4);
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(-14, 14)));
        sizes(p, curve(0f, 1f, 0f, 0.3f, 0.3f, 1f, 1f, 0.35f));
        colors(p, 0x00FFFFFF, 0xFFFFFFFF, 0xE0FFD0A0, 0x00FF7030);
        FxKit.drawnWith(p.renderer, picture(OWN + "flame.png", true, 1.3f, 0.06f));
        return e;
    }

    private static ParticleEmitter plume(int count, float least, float most, int life) {
        ParticleEmitter e = burst("Smoke", count, 2, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.6f * life, life));
        p.setStartSize(size(least, most));
        FxKit.disc(p, 0.08f, 1f);
        p.shape.setPosition(new NumberFunction3(0, 0.22, 0));
        FxKit.rise(p, 0.35f, 0.75f);
        FxKit.wander(p, 0.10f, 0.8f);
        cloudy(p);
        colors(p, 0x00504A4C, SOOT[0], SOOT[1], SOOT[2]);
        return e;
    }

    private static ParticleEmitter embers(int count) {
        ParticleEmitter e = burst("Embers", count, 0, 44);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(20, 44));
        p.setStartSize(size(0.015f, 0.035f));
        FxKit.ball(p, 0.12f);
        FxKit.rise(p, 0.4f, 1.0f);
        FxKit.wander(p, 0.35f, 0.9f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.7f, 0.8f, 1f, 0f));
        colors(p, 0xFFFFF0C0, FIRE, 0x00E03808);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.4f, 0f));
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

    private static ParticleEmitter ring(String name, int argb, float wide, int life, int after, float glow) {
        ParticleEmitter e = burst(name, 1, after, life);
        ParticleConfig p = e.config;
        p.setStartSize(size(wide, wide));
        p.shape.setShape(new Dot());
        p.shape.setPosition(new NumberFunction3(0, 0.04, 0));
        FxKit.flat(p);
        sizes(p, curve(0f, 1f, 0f, 0.15f, 0.35f, 0.72f, 1f, 1f));
        colors(p, argb, argb & 0xFFFFFF | 0xB0000000, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(RING, true, glow, 0f));
        return e;
    }

    private static ParticleEmitter sparks(String name, int count, float speed, int life, float least, float most, int... argb) {
        ParticleEmitter e = burst(name, count, 0, life);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(0.4f * life, life));
        p.setStartSpeed(between(0.25f * speed, speed));
        p.setStartSize(size(least, most));
        FxKit.cone(p, 74f, 0.04f);
        FxKit.slowDown(p);
        FxKit.fall(p, 1f, 2.4f);
        FxKit.streak(p, 0.05f);
        sizes(p, curve(0f, 1f, 0f, 1f, 0.6f, 0.7f, 1f, 0f));
        colors(p, argb);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 2.4f, 0f));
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
        if (up > 0f) {
            FxKit.rise(p, 0.2f * up, up);
            p.velocityOverLifetime.setSpeedModifier(curve(0f, 1f, 0f, 1f, 1f, 0.25f));
        }
        FxKit.tumble(p, 90f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.5f, 0.45f, 0.7f, 0.9f, 1f, 0f));
        colors(p, 0xFFFFFFFF, argb, argb & 0xFFFFFF);
        FxKit.drawnWith(p.renderer, picture(OWN + "star.png", true, 1.7f, 0f));
        return e;
    }

    // ---- what is always there

    /** Dust in the light of the lamp. */
    private static ParticleEmitter motes() {
        ParticleEmitter e = steady("Motes", 0.55f, 260);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(150, 260));
        p.setStartSize(size(0.012f, 0.032f));
        FxKit.room(p, 20f, 3.6f, 13f);
        p.shape.setPosition(new NumberFunction3(-1, 2.2, 0));
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(-0.03f, 0.05f), between(-0.03f, 0.03f), between(-0.03f, 0.03f)));
        FxKit.wander(p, 0.06f, 0.4f);
        sizes(p, curve(0f, 1f, 0f, 0f, 0.2f, 1f, 0.8f, 1f, 1f, 0f));
        colors(p, 0x00FFDCA8, 0x90FFDCA8, 0x00FFDCA8);
        FxKit.drawnWith(p.renderer, picture(GLOW, true, 1.2f, 0f));
        return e;
    }

    private static ParticleEmitter zed() {
        ParticleEmitter e = burst("Zed", 1, 0, 76);
        ParticleConfig p = e.config;
        p.setStartSize(size(0.24f, 0.30f));
        p.shape.setShape(new Dot());
        p.setStartRotation(new NumberFunction3(constant(0), constant(0), between(-16, 16)));
        p.velocityOverLifetime.setEnable(true);
        p.velocityOverLifetime.setLinear(new NumberFunction3(between(0.05f, 0.16f), between(0.22f, 0.28f), constant(0)));
        FxKit.wander(p, 0.10f, 0.35f);
        sizes(p, curve(0f, 1.3f, 0f, 0.25f, 0.4f, 0.7f, 1f, 1f));
        colors(p, 0x00FFF4E0, 0xC8FFF4E0, 0xA0FFF4E0, 0x00FFF4E0);
        FxKit.drawnWith(p.renderer, picture(OWN + "zed.png", false, 1f, 0f));
        return e;
    }

    private static ParticleEmitter steam() {
        ParticleEmitter e = burst("Steam", 3, 0, 36);
        ParticleConfig p = e.config;
        p.setStartLifetime(between(20, 36));
        p.setStartSpeed(between(0.02f, 0.10f));
        p.setStartSize(size(0.08f, 0.18f));
        FxKit.ball(p, 0.02f);
        FxKit.rise(p, 0.18f, 0.40f);
        cloudy(p);
        colors(p, 0xB0F4EEE4, 0x80E4E0DC, 0x00D8D8DC);
        return e;
    }
}
