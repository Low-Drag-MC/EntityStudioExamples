package com.lowdragmc.esexamples.ai_playground.colossus.dev;

import com.lowdragmc.esexamples.ESExamples;
import com.lowdragmc.esexamples.ai_playground.colossus.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.KitComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb.Phase;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Tuning;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Want;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Act;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Blows;
import com.lowdragmc.esexamples.ai_playground.colossus.giant.Poser;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Seals;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Plays the whole game with this client's keys, as somebody who knows the ways up would. */
final class Autoplay {

    /** A place of the resting body on a way up. */
    private record Spot(String bone, float x, float y, float z) {}

    private static final List<Spot> CALF = List.of(new Spot("shin.L", -2.5f, 2.6f, 1.75f));
    private static final List<Spot> BACK = List.of(
            new Spot("shin.L", -2.5f, 3.4f, 1.8f),
            new Spot("thigh.L", -2.4f, 10.8f, 2f),
            new Spot("hips", -0.8f, 13.4f, 2.6f),
            new Spot("spine", -0.8f, 16f, 2.3f),
            new Spot("chest", -0.9f, 18f, 3f),
            new Spot("chest", 2.1f, 18.0f, 3f));
    private static final List<Spot> ARM = List.of(
            new Spot("hand.R", 5.6f, 6.5f, -1.8f),
            new Spot("forearm.R", 5.5f, 9.5f, -1.8f),
            new Spot("upper_arm.R", 5.4f, 16.5f, -1.8f),
            new Spot("shoulder.R", 5.2f, 21f, 0f),
            new Spot("chest", 3.4f, 19.2f, 2.7f),
            new Spot("chest", 2.1f, 18.0f, 3f));
    private static final List<Spot> HEAD = List.of(
            ARM.get(0),
            ARM.get(1),
            ARM.get(2),
            ARM.get(3),
            new Spot("chest", 2.1f, 20.3f, 1f),
            new Spot("chest", 0f, 20.3f, 1.4f),
            new Spot("neck", 0f, 21.5f, 1.3f),
            new Spot("head", 0f, 24.8f, -0.6f),
            new Spot("head", 0f, 24.9f, -1.1f));

    /** Whether it goes to the blade by the arm even while the giant kneels. */
    private final boolean byArm;

    private final Want want = new Want();
    private Bot bot;
    private ArenaComponent arena;
    private int last = -1;
    private List<Spot> way = List.of();
    private int next;
    private boolean dodging;
    private long drawn;

    /** What it is about, for the log. */
    String does = "";

    private String said = "";

    Autoplay(boolean byArm) {
        this.byArm = byArm;
    }

    /** Once a frame; it thinks once a tick. */
    void play() {
        ClimberMovement mover = ColossusStagehand.mover();
        if (mover == null || mover.arena() == null) {
            return;
        }
        if (arena != mover.arena()) {
            arena = mover.arena();
            bot = new Bot(arena);
        }
        int tick = arena.clock();
        if (tick != last) {
            last = tick;
            think(mover, tick);
            press();
            say(mover, tick);
        }
        long now = System.nanoTime();
        float gone = Math.min(0.1f, (now - drawn) / 1e9f);
        drawn = now;
        if (arena.isWon()) {
            return; // the view is taken round to the hill
        }
        LocalPlayer player = Minecraft.getInstance().player;
        player.setYRot(player.getYRot() + off(player) * (1f - (float) Math.exp(-14f * gone)));
        float pitch = mover.climb().on() ? -12f : -4f;
        player.setXRot(player.getXRot() + (pitch - player.getXRot()) * (1f - (float) Math.exp(-3f * gone)));
    }

    private void say(ClimberMovement mover, int tick) {
        if (does.equals(said)) {
            return;
        }
        said = does;
        Climb c = mover.climb();
        KitComponent kit = mover.owner().getComponent(KitComponent.class);
        Seals seals = arena.health();
        ESExamples.LOGGER.info(
                "colossus {}: {} | {}, {} on {} | grip {} health {} downs {} seals {} {} {}",
                tick, does, arena.timeline().at(tick).clip(), c.phase, c.on() ? arena.model().rig().name(c.bone) : "-",
                Math.round(c.grip), Math.round(kit.health()), kit.downs(),
                Math.round(seals.left(0)), Math.round(seals.left(1)), Math.round(seals.left(2)));
    }

    /** How far the view still has to turn. */
    private float off(LocalPlayer player) {
        return Mth.wrapDegrees(want.yaw - player.getYRot());
    }

    private void think(ClimberMovement mover, int tick) {
        Climb c = mover.climb();
        LocalPlayer player = Minecraft.getInstance().player;
        Vector3f feet = player.position().subtract(arena.origin()).toVector3f();
        Seals seals = arena.health();
        int seal = !seals.isBroken(0) ? 0 : !seals.isBroken(1) ? 1 : 2;
        String clip = arena.timeline().at(tick).clip();
        if (arena.isWon()) {
            does = "won";
            still();
            return;
        }
        if (!c.on() && dodges(c, feet, tick)) {
            does = "dodges";
            return;
        }
        if (mayStrike(c, feet, seal, tick)) {
            does = "strikes " + seal;
            still();
            var mark = arena.seals().get(seal);
            Vector3f at = arena.frame(tick).toArena(mark.bone(), mark.at(), new Vector3f()).sub(feet);
            if (at.x * at.x + at.z * at.z > 0.1f) {
                want.yaw = (float) Math.toDegrees(Math.atan2(-at.x, at.z));
            }
            want.strike = c.charge < Tuning.CHARGE_TICKS && c.recover == 0;
            return;
        }
        boolean down = clip.equals("kneel") || clip.equals("kneeling");
        boolean stuck = clip.equals("slam_stuck") || clip.equals("slam") && arena.timeline().at(tick).start() + 44 < tick;
        if (seal == 1 && (!down || byArm) && c.on() && onLeg(c.bone)) {
            does = "drops";
            still();
            want.drop = !c.dropHeld;
            return;
        }
        List<Spot> goes = seal == 0 ? CALF : c.on() && way != CALF ? seal == 2 ? HEAD : way : down && !byArm ? BACK : stuck ? seal == 2 ? HEAD : ARM : null;
        if (goes == null || goes.isEmpty()) {
            does = "waits";
            waits(feet, tick, clip);
            return;
        }
        if (goes != way) {
            way = goes;
            next = c.on() ? nearest(feet, tick) : 0;
        }
        Vector3f to = spot(next, tick);
        Vector3f chest = new Vector3f(feet).add(0f, 1f, 0f);
        if (next < way.size() - 1 && c.on() && Math.min(to.distance(chest), to.distance(feet)) < 0.9f) {
            to = spot(++next, tick);
        } else if (!c.on() && c.cooldown == 0 && feet.y < 0.1f) {
            next = 0;
            to = round(feet, tick);
        }
        does = "to " + way.get(next).bone + " " + next;
        boolean quiet = arena.shaking(tick, c.bone) == 0f && arena.shaking(tick + 10, c.bone) == 0f;
        if (c.on() && c.phase == Phase.STAND && c.grip < 45f && quiet) {
            does = "rests";
            still();
            return;
        }
        bot.go(c, feet, to, tick, want);
        if (Math.abs(off(player)) > 50f) {
            want.jump = false; // it is not looked that way yet
            want.ahead = 0f;
        }
    }

    private boolean onLeg(int bone) {
        String name = arena.model().rig().name(bone);
        return name.startsWith("shin") || name.startsWith("thigh") || name.startsWith("foot");
    }

    private int nearest(Vector3f feet, int tick) {
        int best = 0;
        for (int i = 1; i < way.size(); i++) {
            best = spot(i, tick).distance(feet) < spot(best, tick).distance(feet) + 0.8f ? i : best;
        }
        return best;
    }

    private Vector3f spot(int i, int tick) {
        Spot spot = way.get(i);
        return bot.place(spot.bone, spot.x, spot.y, spot.z, tick);
    }

    /** Where to walk to get at the first place from the side its moss is on, round what is in the way. */
    private Vector3f round(Vector3f feet, int tick) {
        Spot first = way.get(0);
        Vector3f to = spot(0, tick);
        Vector3f out = bot.place(first.bone, first.x, first.y, first.z + Math.signum(first.z), tick).sub(to);
        Vector3f from = new Vector3f(feet).sub(to).fma(1.6f, out);
        float is = (float) Math.atan2(from.x, from.z);
        float off = Poser.wrap((float) Math.atan2(out.x, out.z) - is);
        if (Math.hypot(out.x, out.z) < 0.4 || Math.hypot(from.x, from.z) > 9 || Math.abs(off) < 0.8f) {
            return to;
        }
        return new Vector3f(0f, 0f, 4.4f).rotateY(is + Math.signum(off) * 0.7f).add(to.x, 0f, to.z).fma(-1.6f, out).setComponent(1, 0f);
    }

    private void still() {
        want.ahead = 0f;
        want.right = 0f;
        want.jump = false;
        want.drop = false;
        want.hold = false;
        want.strike = false;
    }

    /** Near an open seal, with the giant quiet for as long as it takes to raise the sword. */
    private boolean mayStrike(Climb c, Vector3f feet, int seal, int tick) {
        if (c.on() && (arena.shaking(tick, c.bone) > 0f || arena.shaking(tick + 6, c.bone) > 0f)
                || c.phase == Phase.HOP || c.phase == Phase.SLIDE) {
            return false;
        }
        var mark = arena.seals().get(seal);
        Vector3f at = arena.frame(tick).toArena(mark.bone(), mark.at(), new Vector3f());
        float reach = c.charge > 0 ? Tuning.STRIKE_REACH : Tuning.STRIKE_REACH - 0.4f;
        return (c.on() || seal > 0) && at.distance(new Vector3f(feet).add(0f, Tuning.CHEST, 0f)) < reach && (c.grip > 20f || c.charge > 0);
    }

    /** Out from under what comes down, and over the wave. */
    private boolean dodges(Climb c, Vector3fc feet, int tick) {
        for (int i = 0; i < arena.timeline().acts().size(); i++) {
            Act act = arena.timeline().acts().get(i);
            if (!act.clip().equals("slam") && !act.clip().equals("stomp")) {
                continue;
            }
            int hit = act.start() - act.from() + arena.model().body().clip(act.clip()).tick("hit");
            Vector3f at = arena.blows().striker(act.clip(), hit);
            Vector3f away = new Vector3f(feet).sub(at.x, feet.y(), at.z);
            float far = away.length();
            if (act.clip().equals("stomp") && tick >= hit && tick < hit + 26) {
                float reaches = (far - Blows.ring(hit, tick)) / Blows.RING_SPEED;
                if (reaches > -0.05f && reaches < 0.22f) {
                    still();
                    want.jump = true;
                    return true;
                }
            }
            float room = act.clip().equals("slam") ? Blows.SLAM + 0.7f : Blows.CRUSH + 0.4f;
            if (tick < hit && hit - tick < 26 && far < room) {
                still();
                // rather back than under it: there the moss of its fist is
                Poser.Place giant = arena.poser().place(tick);
                away.add(new Vector3f(at.x - giant.x(), 0f, at.z - giant.z()).normalize(2f));
                want.yaw = (float) Math.toDegrees(Math.atan2(-away.x, away.z));
                want.ahead = 1f;
                want.drop = hit - tick < 10 && !dodging;
                dodging = want.drop || dodging;
                return true;
            }
        }
        dodging = false;
        return false;
    }

    /** Before the giant, where its fist reaches. */
    private void waits(Vector3f feet, int tick, String clip) {
        Poser.Place giant = arena.poser().place(tick);
        float far = clip.equals("sleep") ? 0f : 13.5f;
        Vector3f to = new Vector3f(feet.x - giant.x(), 0f, feet.z - giant.z());
        float is = to.length();
        to.normalize(far).add(giant.x(), 0f, giant.z());
        still();
        want.yaw = Poser.wrap(0f) + (float) Math.toDegrees(Math.atan2(feet.x - giant.x(), giant.z() - feet.z));
        want.ahead = is > far + 1f ? 1f : is < far - 1.5f ? -1f : 0f;
    }

    private void press() {
        ColossusStagehand.hold("key.forward", want.ahead > 0f);
        ColossusStagehand.hold("key.back", want.ahead < 0f);
        ColossusStagehand.hold("key.left", want.right < 0f);
        ColossusStagehand.hold("key.right", want.right > 0f);
        ColossusStagehand.hold("key.jump", want.jump);
        ColossusStagehand.hold("key.use", want.hold);
        ColossusStagehand.hold("key.sneak", want.drop);
        ColossusStagehand.hold("key.attack", want.strike);
    }

    void letGo() {
        still();
        press();
    }
}
