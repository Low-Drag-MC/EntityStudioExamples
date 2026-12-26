package com.lowdragmc.esexamples.ai_playground.gravity.dev;

import com.lowdragmc.entitystudio.client.input.ClientKeys;
import com.lowdragmc.entitystudio.core.movement.MovementUtils;
import com.lowdragmc.entitystudio.runtime.input.KeySpec;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Harm;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/**
 * Plays the game as a person does, by the keys and the mouse's angles alone: for a scenario to see a whole game through,
 * and for the video. It turns its look no faster than a hand does, and knows no more than what is in view.
 */
final class GravityBot {

    /** The fastest it turns its look, degrees a second, and how near the middle of a mark it shoots. */
    private static final float FASTEST = 420f;
    private static final float NEAR_ENOUGH = 2.5f;
    /** How often it thinks of turning the room at the earliest, seconds. */
    private static final float BETWEEN_TURNS = 5f;

    private static final KeySpec FIRE = KeySpec.vanilla("key.attack");
    private static final KeySpec FORWARD = KeySpec.vanilla("key.forward");
    private static final KeySpec BACK = KeySpec.vanilla("key.back");
    private static final KeySpec LEFT = KeySpec.vanilla("key.left");
    private static final KeySpec RIGHT = KeySpec.vanilla("key.right");
    private static final KeySpec JUMP = KeySpec.vanilla("key.jump");

    private long before;
    private float sinceTurn;
    private float strafes = 1f;
    private float strafeFor;
    private float fired;
    /** The side it is about to shoot a panel of. */
    @Nullable
    private Side wants;
    private float wanting;

    /** What the General does, and for how long. */
    @Nullable
    private FoeComponent.Act does;
    private float doing;

    /** The least health it had, for the record. */
    float least = KitComponent.HEALTH;
    int turns;

    /** One frame of playing. */
    void play(TestContext ctx) {
        long now = Util.getNanos();
        float seconds = before == 0 ? 0f : Math.min(0.1f, (now - before) / 1e9f);
        before = now;
        ArenaComponent arena = GravityStagehand.clientArena(ctx);
        KitComponent kit = GravityStagehand.kit(ctx);
        ClientKeys.clearOverrides();
        if (arena == null || kit == null || seconds == 0f) {
            return;
        }
        least = Math.min(least, kit.health());
        sinceTurn += seconds;
        fired = Math.max(0f, fired - seconds);
        if (!kit.isUp()) {
            return;
        }
        Player player = ctx.requirePlayer();
        Vector3d eyes = Mark.over(player, KitComponent.EYES);
        List<FoeComponent> foes = new ArrayList<>();
        List<LooseComponent> loose = new ArrayList<>();
        for (Mark mark : Mark.in(arena)) {
            if (mark instanceof FoeComponent foe && foe.isThere()) {
                foes.add(foe);
            } else if (mark instanceof LooseComponent thing && thing.isThere()) {
                loose.add(thing);
            }
        }
        foes.sort(Comparator.comparingDouble(foe -> foe.middle().distance(eyes)));
        GeneralComponent general = foes.stream()
                .filter(GeneralComponent.class::isInstance).map(GeneralComponent.class::cast).findFirst().orElse(null);
        FoeComponent.Act act = general == null ? null : general.act();
        doing = act == does ? doing + seconds : 0f;
        does = act;
        walk(player, arena, eyes, foes, general, seconds);
        // no gun hurts them
        foes.remove(general);

        if (kit.holding() != null) {
            FoeComponent at = seen(arena, eyes, foes);
            Weapon in = Weapon.TETHER;
            take(player, in);
            if (at != null && aim(player, arena, eyes, ahead(at, eyes, Weapon.TETHER_THROW), seconds)) {
                fire(0.4f);
            }
            return;
        }
        if (general == null ? turnTheRoom(player, arena, eyes, foes, seconds) : bringDown(player, arena, eyes, general, seconds)) {
            return;
        }
        FoeComponent foe = seen(arena, eyes, foes);
        if (foe == null && general != null) {
            aim(player, arena, eyes, general.middle(), seconds);
            return;
        }
        if (foe == null) {
            LooseComponent thing = loose.stream()
                    .filter(each -> each.kind != LooseComponent.Kind.ORB && each.feet().distance(eyes) < Weapon.TETHER_RANGE - 2)
                    .min(Comparator.comparingDouble(each -> each.feet().distance(eyes)))
                    .orElse(null);
            if (!foes.isEmpty() && thing != null) {
                take(player, Weapon.TETHER);
                if (aim(player, arena, eyes, thing.feet(), seconds)) {
                    fire(0.4f);
                }
            } else {
                aim(player, arena, eyes, arena.toLevel(new Vector3d(Room.MIDDLE_AT)), seconds);
            }
            return;
        }
        double far = foe.middle().distance(eyes);
        long together = foes.stream().filter(each -> each.middle().distance(foe.middle()) < 3).count();
        // the launcher for a crowd, near enough to hit and far enough off
        Weapon with = foe.kind() == FoeKind.WALKER && far > 6 && far < 15 && together >= 2 ? Weapon.ORB : Weapon.PULSE;
        take(player, with);
        Vector3d at = with == Weapon.ORB ? lobbed(arena, foe, eyes) : foe.middle();
        if (aim(player, arena, eyes, at, seconds) && holds(player, with)) {
            fire(with.interval() / 20f);
        }
    }

    /** Turns the room when the General cannot hold on, and shakes them off when they do. True while it is at it. */
    private boolean bringDown(Player player, ArenaComponent arena, Vector3d eyes, GeneralComponent general, float seconds) {
        if (does == FoeComponent.Act.HOLD) {
            take(player, Weapon.ORB);
            if (isInView(arena, eyes, general.middle())
                    && aim(player, arena, eyes, lobbed(arena, general, eyes), seconds) && holds(player, Weapon.ORB)) {
                fire(Weapon.ORB.interval() / 20f);
            }
            return true;
        }
        boolean busy = switch (does) {
            case SLAM -> doing < 1.6f;
            case SWEEP -> doing < 1.1f;
            case SPEW -> doing < 1.4f;
            default -> general.cracks() == 0 && does == FoeComponent.Act.HUNT;
        };
        if (!arena.isCharged() || !busy && wants == null) {
            wants = null;
            return false;
        }
        if (wants == null) {
            double best = 9;
            for (Side side : Side.values()) {
                double falls = Room.over(side, arena.toRoom(general.middle()));
                if (side != arena.down() && falls > best && panel(arena, eyes, side) != null) {
                    best = falls;
                    wants = side;
                }
            }
            wanting = 0f;
        }
        return shootPanel(player, arena, eyes, seconds);
    }

    /** Where to aim an orb for it to come down on {@code foe}. */
    private static Vector3d lobbed(ArenaComponent arena, FoeComponent foe, Vector3d eyes) {
        float flight = (float) foe.middle().distance(eyes) / Weapon.ORB_SPEED;
        Vector3d at = ahead(foe, eyes, Weapon.ORB_SPEED);
        return at.fma(0.5 * Weapon.ORB_WEIGHT * Harm.GRAVITY * flight * flight, new Vector3d(arena.down().up()));
    }

    /** Where {@code foe} will be when something as fast as that gets there. */
    private static Vector3d ahead(FoeComponent foe, Vector3d eyes, float speed) {
        var host = foe.hostEntity();
        double ticks = foe.middle().distance(eyes) / speed * 20;
        return foe.middle().add(
                (host.getX() - host.xOld) * ticks, (host.getY() - host.yOld) * ticks, (host.getZ() - host.zOld) * ticks);
    }

    @Nullable
    private static FoeComponent seen(ArenaComponent arena, Vector3d eyes, List<FoeComponent> foes) {
        for (FoeComponent foe : foes) {
            if (isInView(arena, eyes, foe.middle())) {
                return foe;
            }
        }
        return null;
    }

    private static boolean isInView(ArenaComponent arena, Vector3d eyes, Vector3d at) {
        Vector3f way = Reach.way(eyes, at);
        float far = way.length();
        return far < 0.1f || Room.trace(arena.toRoom(eyes), way.normalize(), far) > far - 0.2;
    }

    /** Shoots the panel that drops the most of them the farthest. True while it is at it. */
    private boolean turnTheRoom(
            Player player, ArenaComponent arena, Vector3d eyes, List<FoeComponent> foes, float seconds) {
        if (!arena.isCharged()) {
            wants = null;
            return false;
        }
        if (wants == null) {
            if (foes.size() < 2 || sinceTurn < BETWEEN_TURNS) {
                return false;
            }
            double best = 10;
            for (Side side : Side.values()) {
                double falls = foes.stream()
                        .mapToDouble(foe -> Room.over(side, arena.toRoom(foe.middle())))
                        .average()
                        .orElse(0);
                if (side != arena.down() && falls > best && panel(arena, eyes, side) != null) {
                    best = falls;
                    wants = side;
                }
            }
            wanting = 0f;
        }
        return shootPanel(player, arena, eyes, seconds);
    }

    /** The one it wants. False once it is of no use any more. */
    private boolean shootPanel(Player player, ArenaComponent arena, Vector3d eyes, float seconds) {
        Vector3d panel = wants == null ? null : panel(arena, eyes, wants);
        wanting += seconds;
        if (panel == null || wanting > 2.5f) {
            // something is always in front of it
            wants = null;
            sinceTurn = BETWEEN_TURNS / 2;
            return false;
        }
        take(player, Weapon.PULSE);
        if (aim(player, arena, eyes, panel, seconds) && holds(player, Weapon.PULSE) && fired <= 0f) {
            fire(0.4f);
            sinceTurn = 0f;
            turns++;
        }
        return true;
    }

    @Nullable
    private static Vector3d panel(ArenaComponent arena, Vector3d eyes, Side side) {
        return Room.PANELS.stream()
                .filter(panel -> panel.side() == side)
                .map(panel -> arena.toLevel(new Vector3d(panel.middle())))
                .filter(at -> isInView(arena, eyes, at))
                .min(Comparator.comparingDouble(at -> at.distance(eyes)))
                .orElse(null);
    }

    /** Off from who comes near, to one side and the other, and out of the corners. */
    private void walk(
            Player player, ArenaComponent arena, Vector3d eyes, List<FoeComponent> foes, @Nullable GeneralComponent general,
            float seconds) {
        strafeFor -= seconds;
        if (strafeFor <= 0f) {
            strafes = -strafes;
            strafeFor = 0.8f + player.getRandom().nextFloat() * 1.4f;
        }
        Vector3f up = GravityStagehand.up(player);
        Vector3f way = new Vector3f();
        for (FoeComponent foe : foes) {
            Vector3f off = Reach.way(foe.middle(), eyes);
            float far = off.length();
            float keeps = foe.kind() == FoeKind.WALKER ? 7f : foe.kind() == FoeKind.GENERAL ? 9f : 0f;
            if (far < keeps && far > 0.01f) {
                way.fma((keeps - far) / far, off);
            }
        }
        Vector3f middle = Reach.way(eyes, arena.toLevel(new Vector3d(Room.MIDDLE_AT)));
        middle.fma(-middle.dot(up), up);
        if (middle.length() > 6f) {
            way.fma(0.5f * (middle.length() - 6f) / middle.length(), middle);
        }
        Vector3f local = MovementUtils.worldToGravity(up, new Quaternionf()).conjugate().transform(way);
        float yaw = (float) Math.toRadians(player.getYRot());
        float ahead = -local.x * Mth.sin(yaw) + local.z * Mth.cos(yaw);
        float left = local.x * Mth.cos(yaw) + local.z * Mth.sin(yaw) + strafes * (foes.isEmpty() ? 0f : 1f);
        hold(FORWARD, ahead > 0.5f);
        hold(BACK, ahead < -0.5f);
        hold(LEFT, left > 0.5f);
        hold(RIGHT, left < -0.5f);
        hold(JUMP, player.horizontalCollision || general != null && ringComes(general, eyes));
    }

    /** Whether the ring of the General's fists is about to be under its feet. */
    private boolean ringComes(GeneralComponent general, Vector3d eyes) {
        if (does != FoeComponent.Act.SLAM) {
            return false;
        }
        float far = (float) general.feet().distance(eyes) - 1.6f;
        float there = 1.1f + (far - 0.8f) / (GeneralComponent.RING_SPEED * 20f);
        return doing > there - 0.3f && doing < there + 0.05f;
    }

    private static void hold(KeySpec key, boolean down) {
        if (down) {
            ClientKeys.hold(key, 1f);
        }
    }

    /** Turns the look towards {@code at}; true when it is on it. */
    private boolean aim(Player player, ArenaComponent arena, Vector3d eyes, Vector3d at, float seconds) {
        Vector3f way = Reach.way(eyes, at).normalize();
        MovementUtils.worldToGravity(GravityStagehand.up(player), new Quaternionf()).conjugate().transform(way);
        float yaw = Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - player.getYRot());
        float pitch = (float) -Math.toDegrees(Math.asin(Math.clamp(way.y, -1f, 1f))) - player.getXRot();
        float off = (float) Math.hypot(yaw * Math.cos(Math.toRadians(player.getXRot())), pitch);
        // quickly there, slower as it comes near
        float step = Math.min(1f, seconds * Math.min(FASTEST / Math.max(off, 0.01f), 14f));
        player.setYRot(player.getYRot() + yaw * step);
        player.setXRot(Math.clamp(player.getXRot() + pitch * step, -90f, 90f));
        player.yRotO = player.getYRot();
        player.xRotO = player.getXRot();
        return off < NEAR_ENOUGH;
    }

    private static void take(Player player, Weapon weapon) {
        player.getInventory().selected = weapon.ordinal();
    }

    private boolean holds(Player player, Weapon weapon) {
        return player.getInventory().selected == weapon.ordinal();
    }

    private void fire(float again) {
        if (fired <= 0f) {
            ClientKeys.hold(FIRE, 1f);
            fired = again + 0.03f;
        }
    }
}
