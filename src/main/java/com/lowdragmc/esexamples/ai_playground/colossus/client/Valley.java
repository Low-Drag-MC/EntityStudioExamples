package com.lowdragmc.esexamples.ai_playground.colossus.client;

import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook;
import com.lowdragmc.esexamples.ai_playground.colossus.ValleyLook.Board;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Body;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Field;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Frame;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Rig;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The light and the weather of one arena: every frame it tells the valley's materials where the sun is, where the giant's
 * limbs stand in it, how the wind blows, which carvings shine and how far everything has come into blossom.
 */
final class Valley {

    /** A part of the resting body as a thick line, for its shadow: how thick, and how much light it stops. */
    private record Limb(int bone, Vector3f a, Vector3f b, float thick, float dense) {}

    /** Something that hangs on the giant and comes after it. */
    private static final class Hanging {
        final int bone;
        final Vector3f place;
        final Vector3f at = new Vector3f(Float.NaN);
        final Vector3f speed = new Vector3f();
        final Vector3f behind = new Vector3f();

        Hanging(int bone, Vector3f place) {
            this.bone = bone;
            this.place = place;
        }

        void follow(Vector3f to, float seconds) {
            if (!at.isFinite() || at.distanceSquared(to) > 16f) {
                at.set(to);
                speed.zero();
            }
            // in small steps, or a slow frame would throw it
            for (float left = Math.min(seconds, 0.2f); left > 0f; left -= 0.01f) {
                float step = Math.min(left, 0.01f);
                speed.add(behind.set(to).sub(at).mul(STIFF * step));
                speed.mul(Math.max(0f, 1f - LOOSE * step));
                at.add(speed.x * step, speed.y * step, speed.z * step);
            }
            behind.set(at).sub(to);
            float far = behind.length();
            if (far > FARTHEST) {
                behind.mul(FARTHEST / far);
                at.set(to).add(behind);
            }
        }
    }

    /** A light that was there at once and goes out. */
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

    private static final Vector3fc COLD = new Vector3f(0.16f, 0.80f, 1.0f);
    private static final Vector3fc WARM = new Vector3f(1.0f, 0.72f, 0.30f);
    private static final float STIFF = 55f;
    private static final float LOOSE = 5.5f;
    private static final float FARTHEST = 0.75f;
    /** How fast the flowers spread at the end, blocks a second, and how far. */
    private static final float SPREADS = 9f;

    private static final float WHOLE_VALLEY = 90f;
    private static final int ARM_R = 0;
    private static final int ARM_L = 1;
    private static final int LEG_R = 2;
    private static final int LEG_L = 3;
    private static final int BREAST = 4;
    private static final int FACE = 5;
    private static final int CRACKS = 6;
    private static final int LANTERNS = 7;

    private final ArenaComponent arena;
    private final Slate board;
    private final List<Limb> limbs = new ArrayList<>();
    private final Hanging[] hanging;
    private final float[] glows = new float[8];
    private final List<Flash> flashes = new ArrayList<>();
    private float free = -1f;

    Valley(ArenaComponent arena) {
        this.arena = arena;
        Mips.readAll();
        board = new Slate(arena.hostEntity().getId());
        board.show(arena.owner());
        for (int side = 1; side >= -1; side -= 2) {
            String end = side > 0 ? ".R" : ".L";
            limb("foot" + end, side, 2.6f, 0.75f, 0.6f, 2.65f, 0.6f, -2.3f, 0.85f);
            limb("shin" + end, side, 2.5f, 1.8f, 0f, 2.5f, 6.2f, 0f, 1.35f);
            limb("thigh" + end, side, 2.45f, 7.4f, 0f, 2.45f, 11f, 0f, 1.65f);
            limb("shoulder" + end, side, 5f, 19.9f, 0.1f, 6.1f, 19.9f, 0.2f, 1.45f);
            limb("upper_arm" + end, side, 5.35f, 14.6f, 0f, 5.35f, 18.2f, 0f, 1.32f);
            limb("forearm" + end, side, 5.7f, 9.3f, 0.1f, 5.7f, 12.4f, 0.1f, 1.65f);
            limb("hand" + end, side, 5.7f, 6.2f, 0f, 5.7f, 7.4f, 0f, 1.5f);
        }
        limb("hips", 1, -1.7f, 11.9f, 0.1f, 1.7f, 11.9f, 0.1f, 1.85f);
        limb("spine", 1, -1.2f, 14.7f, -0.2f, 1.2f, 14.7f, -0.2f, 1.85f);
        limb("chest", 1, -2.3f, 18f, -0.3f, 2.3f, 18f, -0.3f, 2.25f);
        limb("head", 1, 0f, 22f, -1.4f, 0f, 23.4f, -1.3f, 1.7f);
        Limb tree = limb("shoulder.L", 1, -5.9f, 23.2f, 0.35f, -5.4f, 25f, 0.4f, 1.9f);
        limbs.set(limbs.size() - 1, new Limb(tree.bone, tree.a, tree.b, tree.thick, 0.6f));
        hanging = new Hanging[] {
            hanging("jaw", 0f, 19f, -3.2f), hanging("shoulder.L", -5.6f, 24.5f, 0.4f), hanging("hips", 0f, 11.5f, -2.8f)
        };
    }

    private Limb limb(String bone, int side, float ax, float ay, float az, float bx, float by, float bz, float thick) {
        Rig rig = arena.model().rig();
        int index = rig.indexOf(bone);
        Limb limb = new Limb(
                index, rig.into(index, new Vector3f(side * ax, ay, az)), rig.into(index, new Vector3f(side * bx, by, bz)), thick, 1f);
        limbs.add(limb);
        return limb;
    }

    private Hanging hanging(String bone, float x, float y, float z) {
        int index = arena.model().rig().indexOf(bone);
        return new Hanging(index, arena.model().rig().into(index, new Vector3f(x, y, z)));
    }

    /** What is drawn by {@code tree} stands in this valley's light from now on. */
    void show(ESObject tree) {
        board.show(tree);
    }

    /** @param boulder where a boulder is in this frame, null while there is none */
    void frame(float seconds, float partial, List<ClimberMovement> people, @Nullable Vector3fc boulder) {
        ClientLevel level = (ClientLevel) arena.hostEntity().level();
        Vec3 origin = arena.origin();
        int now = arena.clock();
        board.set(Board.WHERE, (float) origin.x, (float) origin.y, (float) origin.z, 1f);
        sky(level, partial);
        float blown = (level.getGameTime() % 72000 + partial) / 20f;
        board.set(Board.WIND, 0.50f, 0f, 0.34f, blown);
        wave(now, partial);
        carvings(now, seconds);
        blossom(now, partial);

        Frame before = arena.frame(now - 1);
        Frame after = arena.frame(now);
        for (int i = 0; i < hanging.length; i++) {
            Hanging each = hanging[i];
            each.follow(between(before, after, each.bone, each.place, partial), seconds);
            board.set(Board.SWAY.row() + 1 + i, each.behind.x, each.behind.y, each.behind.z, 0f);
        }
        int row = Board.LIMB.row();
        for (Limb limb : limbs) {
            Vector3f a = between(before, after, limb.bone, limb.a, partial);
            Vector3f b = between(before, after, limb.bone, limb.b, partial);
            board.set(row++, a.x, a.y, a.z, limb.thick);
            board.set(row++, b.x, b.y, b.z, limb.dense);
        }
        if (boulder == null) {
            board.set(row, 0f, 0f, 0f, 0f);
        } else {
            board.set(row, boulder.x(), boulder.y(), boulder.z(), Blows.BOULDER_SIZE * 0.92f);
            board.set(row + 1, boulder.x(), boulder.y() + 0.01f, boulder.z(), 1f);
        }
        row = Board.BODY.row();
        for (int i = 0; i < ValleyLook.BODIES; i++) {
            Player player = i < people.size() ? (Player) people.get(i).hostEntity() : null;
            if (player == null) {
                board.set(row + i, 0f, -99f, 0f, 0f);
                continue;
            }
            Vec3 at = player.getPosition(partial).subtract(origin);
            board.set(row + i, (float) at.x, (float) at.y, (float) at.z, 0.42f);
        }
        watched(people, partial);
        lights(before, after, partial, seconds, blown);
        board.write();
    }

    private void watched(List<ClimberMovement> people, float partial) {
        Minecraft game = Minecraft.getInstance();
        boolean from = game.gameRenderer.getMainCamera().isDetached()
                && people.stream().anyMatch(mover -> mover.hostEntity() == game.player);
        Vec3 at = from ? game.player.getPosition(partial).subtract(arena.origin()) : Vec3.ZERO;
        board.set(Board.WATCHED, (float) at.x, (float) at.y + 1.1f, (float) at.z, from ? 1f : 0f);
    }

    /** One that lights up what is round {@code at} and is gone after {@code lasts} seconds. */
    void flash(Vector3fc at, boolean warm, float reach, float strength, float lasts) {
        flashes.add(new Flash(new Vector3f(at), new Vector3f(warm ? WARM : COLD), reach, strength, lasts));
    }

    /** The mirrors that can be struck, and the newest flashes. */
    private void lights(Frame before, Frame after, float partial, float seconds, float blown) {
        int row = Board.LIGHT.row();
        int ends = row + 2 * ValleyLook.LIGHTS;
        flashes.removeIf(flash -> (flash.age += seconds) >= flash.lasts);
        for (int i = flashes.size() - 1; i >= 0 && row < ends; i--) {
            Flash flash = flashes.get(i);
            float left = 1f - flash.age / flash.lasts;
            board.set(row++, flash.at.x, flash.at.y, flash.at.z, flash.reach);
            board.set(row++, flash.dye.x, flash.dye.y, flash.dye.z, flash.strength * left * left);
        }
        for (int i = 0; i < arena.seals().size() && row < ends; i++) {
            if (arena.health().isOpen(i)) {
                Field.Mark mark = arena.seals().get(i);
                Vector3f at = between(before, after, mark.bone(), new Vector3f(mark.out()).mul(0.8f).add(mark.at()), partial);
                board.set(row++, at.x, at.y, at.z, 5.5f);
                board.set(row++, COLD.x(), COLD.y(), COLD.z(), 2.6f + 0.7f * Mth.sin(blown * 4.2f));
            }
        }
        while (row < ends) {
            board.set(row++, 0f, 0f, 0f, 0f);
        }
    }

    private Vector3f between(Frame before, Frame after, int bone, Vector3fc place, float partial) {
        Vector3f a = before.toArena(bone, place, new Vector3f());
        return a.lerp(after.toArena(bone, place, new Vector3f()), partial);
    }

    // ---- the sky ----

    private void sky(ClientLevel level, float partial) {
        float round = level.getTimeOfDay(partial) * Mth.TWO_PI;
        float high = Mth.cos(round);
        // it goes over a little to the north, so that nothing ever stands without a shadow
        Vector3f way = new Vector3f(-Mth.sin(round), high, -0.42f).normalize();
        float day = smooth(-0.10f, 0.24f, high);
        float rain = level.getRainLevel(partial);
        boolean sun = high > -0.06f;
        if (!sun) {
            way.set(Mth.sin(round), -high, -0.42f).normalize();
        }
        float strong = (sun ? smooth(-0.05f, 0.12f, high) : smooth(0.06f, 0.25f, -high)) * (1f - 0.75f * rain);
        float up = smooth(0.02f, 0.62f, high);
        board.set(Board.SUN, way, strong);
        if (sun) {
            board.set(Board.SUN_DYE, 2.75f - 0.35f * up, 1.45f + 0.72f * up, 0.62f + 1.20f * up, day);
        } else {
            board.set(Board.SUN_DYE, 0.34f, 0.47f, 0.82f, day);
        }
        // at the two ends of the day the sky is warmer than at noon
        float dusk = day * (1f - smooth(0.05f, 0.50f, high));
        float grey = 1f - 0.35f * rain;
        board.set(
                Board.SKY,
                grey * mix(0.050f, 0.40f, day) + 0.10f * dusk,
                grey * mix(0.072f, 0.54f, day) - 0.05f * dusk,
                grey * mix(0.150f, 0.78f, day) - 0.16f * dusk,
                0f);
        float glow = smooth(-0.16f, 0.04f, high) * (1f - smooth(0.06f, 0.42f, high)) * (1f - 0.7f * rain);
        float bright = smooth(-0.14f, 0.22f, high);
        board.set(
                Board.HORIZON,
                mix(mix(0.020f, 0.56f, bright), 0.40f, 0.8f * rain * bright) + 0.30f * glow * (1f - 0.6f * bright),
                mix(mix(0.032f, 0.71f, bright), 0.44f, 0.8f * rain * bright) + 0.05f * glow * (1f - bright),
                mix(mix(0.070f, 0.86f, bright), 0.50f, 0.8f * rain * bright),
                glow);
        board.set(
                Board.ZENITH,
                mix(mix(0.004f, 0.095f, bright), 0.24f, 0.8f * rain * bright),
                mix(mix(0.007f, 0.250f, bright), 0.27f, 0.8f * rain * bright),
                mix(mix(0.022f, 0.600f, bright), 0.32f, 0.8f * rain * bright),
                rain);
        board.set(Board.GROUND, mix(0.022f, 0.16f, day), mix(0.027f, 0.165f, day), mix(0.040f, 0.095f, day), 0f);
        glows[LANTERNS] = mix(1.7f, 0.12f, day);
    }

    // ---- the giant ----

    private void wave(int now, float partial) {
        List<Act> acts = arena.timeline().acts();
        for (int i = acts.size() - 1; i >= 0; i--) {
            Act act = acts.get(i);
            if (!act.clip().equals("stomp") || act.start() > now) {
                continue;
            }
            Body.Clip clip = arena.model().body().clip("stomp");
            int lands = act.start() - act.from() + clip.tick("hit");
            if (now <= lands || arena.blows().tickOf(i, clip.moment("hit")) != lands) {
                continue;
            }
            float ran = mix(Blows.ring(lands, now - 1), Blows.ring(lands, now), partial);
            float high = 1f - smooth(Blows.RING_TO - 2f, Blows.RING_TO + 9f, ran);
            if (high > 0f) {
                Vector3f at = arena.blows().striker("stomp", lands);
                board.set(Board.WAVE, at.x, high, at.z, ran);
                return;
            }
        }
        board.set(Board.WAVE, 0f, 0f, 0f, 0f);
    }

    /** Which of the carvings shine: a limb that is about to strike says so. */
    private void carvings(int now, float seconds) {
        Act act = arena.timeline().at(now);
        Body.Clip clip = arena.model().body().clip(act.clip());
        float into = (now - act.start() + act.from()) / 20f;
        float rests = 0.55f;
        float[] wants = {rests, rests, rests, rests, rests, rests, 1.5f};
        switch (act.clip()) {
            case "sleep" -> java.util.Arrays.fill(wants, 0, 6, 0.10f);
            case "wake" -> {
                for (int i = 0; i < 6; i++) {
                    wants[i] = 0.10f + 0.75f * smooth(0.4f + 0.45f * i, 1.4f + 0.45f * i, into);
                }
            }
            case "slam", "sweep", "throw" -> wants[ARM_R] = into < strikes(clip) ? 1.7f : 0.25f;
            case "swat" -> wants[ARM_L] = into < strikes(clip) ? 1.7f : 0.25f;
            case "stomp" -> wants[LEG_R] = into < strikes(clip) ? 1.7f : 0.25f;
            case "shake", "shake_head" -> {
                wants[BREAST] = into < clip.moment("to") ? 1.6f : rests;
                wants[FACE] = wants[BREAST];
            }
            case "kneel", "kneeling", "hurt" -> {
                // it beats weakly
                float beat = 0.16f + 0.22f * Mth.square(Mth.sin(now * 0.22f));
                java.util.Arrays.fill(wants, 0, 6, beat);
            }
            case "fall" -> {
                java.util.Arrays.fill(wants, 0, 6, into < clip.moment("hit") ? 1.0f : 0.7f);
                // its eyes close
                wants[FACE] = into < clip.moment("knees") ? 0.7f : 0.05f;
            }
            case "dead" -> {
                java.util.Arrays.fill(wants, 0, 6, rests);
                wants[FACE] = 0.05f;
            }
            default -> {}
        }
        for (int i = 0; i < wants.length; i++) {
            float fast = wants[i] > glows[i] ? 5f : 2.2f;
            glows[i] += (wants[i] - glows[i]) * Math.min(1f, fast * seconds);
        }
        board.set(Board.GLOWS, glows[ARM_R], glows[ARM_L], glows[LEG_R], glows[LEG_L]);
        board.set(Board.GLOWS_TOO, glows[BREAST], glows[FACE], glows[CRACKS], glows[LANTERNS]);
        float is = arena.health().broken() / (float) arena.health().count();
        free = free < 0f ? is : free + Math.clamp(is - free, -seconds, 0.22f * seconds);
        // from the cold light of the mirrors to its own
        float warm = smooth(0.66f, 1f, free);
        board.set(Board.GLOW_DYE, mix(0.20f, 1.00f, warm), mix(0.84f, 0.72f, warm), mix(1.00f, 0.26f, warm), free);
    }

    /** When a limb that shines comes down. */
    private static float strikes(Body.Clip clip) {
        return switch (clip.name()) {
            case "sweep" -> clip.moment("to");
            case "throw" -> clip.moment("release");
            default -> clip.moment("hit");
        };
    }

    /** Once it lies down, everything round it comes into flower. */
    private void blossom(int now, float partial) {
        Act act = arena.timeline().at(now);
        Body.Clip fall = arena.model().body().clip("fall");
        float gone = now + partial - act.start() + act.from();
        float since = switch (act.clip()) {
            case "fall" -> gone - fall.tick("hit");
            case "dead" -> arena.isWon() ? gone + fall.ticks() - fall.tick("hit") : 0f;
            default -> 0f;
        };
        Vector3f from = arena.frame(now).at[arena.model().rig().indexOf("chest")];
        board.set(
                Board.BLOOM, from.x, from.z, 0.05f + 0.22f * Math.max(free, 0f),
                Math.min(WHOLE_VALLEY, Math.max(0f, since) * SPREADS / 20f));
    }

    void gone() {
        board.gone();
    }

    private static float mix(float a, float b, float part) {
        return a + (b - a) * part;
    }

    private static float smooth(float from, float to, float x) {
        float t = Math.clamp((x - from) / (to - from), 0f, 1f);
        return t * t * (3f - 2f * t);
    }
}
