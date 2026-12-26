package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.LocalPrefabs;
import com.lowdragmc.entitystudio.runtime.prefab.MeshRendererBase;
import com.lowdragmc.entitystudio.runtime.prefab.PrefabInstance;
import com.lowdragmc.esexamples.ai_playground.gravity.ArenaComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Cue;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.KitComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.LooseComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Parts;
import com.lowdragmc.esexamples.ai_playground.gravity.RoomLook;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Weapon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** What is seen and heard of what happens in the room, one {@link Cue} at a time. */
final class Show {

    /** A straight line of light that is there for a moment. */
    private static final class Streak {
        final PrefabInstance line;
        final List<MeshRendererBase> glows;
        final Vector3d from;
        final Quaternionf turned;
        final float length;
        final int colour;
        float age;

        Streak(PrefabInstance line, Vector3d from, Quaternionf turned, float length, int colour) {
            this.line = line;
            this.glows = Colours.glows(line.root());
            this.from = from;
            this.turned = turned;
            this.length = length;
            this.colour = colour;
        }
    }

    /** The ring that runs out from the General's fists: the tiles show it, and dust goes with it. */
    private static final class Ring {
        final Vector3d middle;
        final Side side;
        float reach = 1.4f;
        float drawn;

        Ring(Vector3d middle, Side side) {
            this.middle = middle;
            this.side = side;
        }
    }

    private static final float STREAK = 0.11f;
    /** Harm from which on a foe is heard to crack. */
    private static final float CRACKS = 16f;

    private final ArenaLook look;
    private final ArenaComponent arena;
    private final Effects effects;
    private final List<Streak> streaks = new ArrayList<>();
    private final List<Ring> rings = new ArrayList<>();
    private float hush;

    Show(ArenaLook look) {
        this.look = look;
        arena = look.arena;
        effects = look.effects;
    }

    private Vector3f up() {
        return new Vector3f(arena.down().up());
    }

    private void light(Vector3d at, int rgb, float reach, float strength, float lasts) {
        look.lights.flash(arena.toRoom(at), rgb, reach, strength, lasts);
    }

    private static boolean isMine(int who) {
        return Minecraft.getInstance().player != null && Minecraft.getInstance().player.getId() == who;
    }

    @Nullable
    private FoeLook foe(int who) {
        Entity entity = arena.level().getEntity(who);
        FoeComponent foe = entity == null ? null : ESEntityRuntime.find(entity, FoeComponent.class);
        return foe != null && foe.shown() instanceof FoeLook shown ? shown : null;
    }

    @Nullable
    private KitLook kit(int who) {
        Entity entity = arena.level().getEntity(who);
        KitComponent kit = entity == null ? null : ESEntityRuntime.find(entity, KitComponent.class);
        return kit != null && kit.shown() instanceof KitLook shown ? shown : null;
    }

    void play(Cue cue, Vector3d from, Vector3d to, int who, float amount) {
        switch (cue) {
            case PULSE -> {
                // one's own was seen as it was shot
                if (!isMine(who)) {
                    KitLook kit = kit(who);
                    if (kit != null) {
                        kit.shot(Weapon.PULSE);
                    }
                    pulse(kit == null ? from : kit.muzzle(), to, false);
                }
            }
            case ORB_THROWN -> {
                if (kit(who) != null) {
                    kit(who).shot(Weapon.ORB);
                }
                effects.sound("orb", from, 0.9f);
                light(from, Colours.ORB, 6f, 3f, 0.16f);
                effects.play("glue_muzzle", from);
            }
            case BURST -> {
                effects.play("glue_burst", from, 1f, up());
                effects.sound("orb_burst", from, 1f);
                light(from, Colours.ORB, 13f, 9f, 0.5f);
                look.shards.blow(new Vector3f().set(arena.toRoom(from)), 5f, 11f);
                Effects.shake(from, 0.7f);
            }
            case FIREWORK -> {
                effects.play("firework", from, 1f, up());
                effects.sound("firework", from, 1f);
                light(from, Colours.HARM, 16f, 12f, 0.35f);
                light(from, Colours.GOLD, 18f, 8f, 0.9f);
                look.shards.blow(new Vector3f().set(arena.toRoom(from)), 6f, 14f);
                Effects.shake(from, 1f);
            }
            case KNOCK -> knock(from, who, amount);
            case TETHER_TOOK -> {
                effects.sound("tether_take", to, 0.9f);
                effects.play("gold", to);
                light(to, Colours.TETHER, 5f, 3f, 0.25f);
            }
            case TETHER_THREW -> {
                effects.sound("tether_throw", from, 1f);
                effects.play("gold", from);
                light(from, Colours.TETHER, 6f, 4f, 0.25f);
            }
            case PANEL -> {
                Side side = Side.at((int) amount);
                look.wave(from, side);
                effects.play("panel_" + side.name().toLowerCase(), from, 1f, new Vector3f(side.up()));
                effects.sound("panel", from, 1f);
                effects.sound("turn", arena.toLevel(Room.MIDDLE_AT), 1f, 1f);
                light(arena.toLevel(arena.toRoom(from).add(new Vector3d(side.up()))), Parts.colour(side), 18f, 12f, 1.1f);
            }
            case TURNED -> {
                Side down = Side.at((int) amount);
                look.turned();
                effects.play("fall", arena.toLevel(Room.MIDDLE_AT), 1f, new Vector3f(down.up()));
                hush = 0.75f;
                Turn.begins();
            }
            case FOE_HURT -> {
                if (amount >= CRACKS) {
                    effects.sound("crack", from, Math.clamp(amount / 60f, 0.3f, 0.9f));
                }
            }
            case FUSE -> {
                Entity barrel = arena.level().getEntity(who);
                LooseComponent loose = barrel == null ? null : ESEntityRuntime.find(barrel, LooseComponent.class);
                if (loose != null) {
                    Effects.on(loose.owner().root(), "fuse", 1f);
                    Minecraft.getInstance().getSoundManager().play(new Loop("fuse_loop", barrel, 0.9f));
                }
            }
            case FOE_DIED -> {
                if (amount < 0f) {
                    effects.play("gold", from, 1.6f, null);
                }
            }
            case BROKEN -> broken(from, new Vector3f().set(to), who, amount);
            case WINDUP -> {
                if (foe(who) instanceof GeneralLook) {
                    effects.sound("windup", from, 1f, 0.55f);
                }
            }
            case GLANCED -> {
                effects.sound("pulse_hit", from, 0.7f, 0.6f);
                FoeLook shown = foe(who);
                if (shown != null) {
                    shown.figure.flash(Colours.HIT, 0.25f);
                }
            }
            case SLAM -> slam(from, amount);
            case SWEEP -> {
                effects.sound("strike", from, 1f, 0.5f);
                effects.play("dust", to, 2f, up());
                Effects.shake(from, 0.5f);
            }
            case SPEW -> {
                effects.play("straw", from, 1.6f, up());
                effects.sound("spit", from, 1f, 0.5f);
            }
            case ROAR -> {
                effects.play("roar", from, 1f, up());
                effects.sound("urn_roar", from, 1f, 1f);
                light(from, Colours.FOE, 14f, 5f, 1.4f);
                Effects.shake(from, 0.8f);
            }
            case HELD_ON -> effects.sound("urn_step", from, 1f, 0.7f);
            case CRACKED -> {
                effects.sound("urn_crack", from, 1f, 1f);
                effects.sound("smash", from, 0.7f, 0.6f);
                effects.play("chips", from, 1.5f, up());
                effects.play("leaf", from, 1.2f, up());
                light(from, Colours.GOLD, 16f, 8f, 0.8f);
                Effects.shake(from, 1.6f);
            }
            case BOLT_SHOT -> {
                effects.play("spit", from, 1f, Reach.way(from, to).normalize());
                effects.sound("spit", from, 0.8f);
                light(from, Colours.TEA, 5f, 2.5f, 0.15f);
            }
            case BOLT_HIT -> {
                effects.play("scald", from, 1f, up());
                effects.sound("scald", from, 0.7f);
                light(from, Colours.TEA, 5f, 2.5f, 0.2f);
            }
            case PLAYER_HURT -> {
                if (!isMine(who)) {
                    effects.sound("hurt", from, 0.5f);
                }
            }
            case PLAYER_DOWN -> {
                if (!isMine(who)) {
                    effects.sound("down", from, 0.7f, 1f);
                }
                effects.play("dust", from, 1.4f, up());
            }
            case WON -> effects.play("confetti", arena.toLevel(Room.MIDDLE_AT), 1f, up());
            default -> {}
        }
    }

    private void knock(Vector3d at, int who, float speed) {
        Entity entity = arena.level().getEntity(who);
        LooseComponent loose = entity == null ? null : ESEntityRuntime.find(entity, LooseComponent.class);
        boolean barrel = loose != null && loose.kind == LooseComponent.Kind.BARREL;
        float loud = Math.clamp(speed / 26f, 0.15f, 0.9f);
        effects.sound(barrel ? "barrel" : "crate", at, loud);
        if (speed > 9f) {
            effects.play("dust", at, 0.8f, up());
        }
        if (speed > 16f) {
            Effects.shake(at, 0.12f);
        }
    }

    private void broken(Vector3d at, Vector3f speed, int who, float force) {
        FoeLook shown = foe(who);
        if (shown == null) {
            return;
        }
        shown.breaks(speed, force);
        switch (shown.figure.who) {
            case VASE -> {
                effects.play("smash", at, 1f, up());
                effects.sound("smash", at, 1f);
            }
            case TEAPOT -> {
                effects.play("smash", at, 0.7f, up());
                effects.play("scald", at, 1.8f, up());
                effects.sound("teapot_smash", at, 1f);
                light(at, Colours.TEA, 7f, 4f, 0.3f);
            }
            case URN -> {
                effects.play("smash", at, 1.8f, up());
                effects.play("leaf", at, 2f, up());
                effects.play("firework", at, 1.6f, up());
                effects.sound("urn_smash", at, 1f, 1f);
                light(at, Colours.GOLD, 26f, 18f, 1.6f);
                Effects.shake(at, 2.6f);
            }
        }
        light(at, Colours.HIT, 5f, 2f, 0.12f);
        if (force > 4f) {
            Effects.shake(at, 0.35f);
        }
    }

    private void slam(Vector3d at, float side) {
        effects.play("dust", at, 3f, up());
        effects.sound("urn_slam", at, 1f);
        Effects.shake(at, side < 0f ? 1.1f : 1.5f);
        if (side >= 0f) {
            effects.play("chips", at, 1.4f, up());
            light(at, Colours.FOE, 12f, 7f, 0.5f);
            rings.add(new Ring(new Vector3d(at), Side.at((int) side)));
        }
    }

    /** A pulse's streak, and the spark where it ends. */
    void pulse(Vector3d from, Vector3d to, boolean mine) {
        Vector3f way = Reach.way(from, to);
        float length = way.length();
        if (length < 0.05f) {
            return;
        }
        Quaternionf turned = facing(way);
        PrefabInstance line = LocalPrefabs.spawn(arena.level(), Parts.THREAD, new Vec3(from.x, from.y, from.z), turned, null);
        if (line != null) {
            look.board.show(line.root());
            streaks.add(new Streak(line, new Vector3d(from), turned, length, Colours.PULSE));
        }
        Vector3f back = new Vector3f(way).normalize(-1f);
        effects.play("pulse_hit", to, 1f, back);
        if (mine) {
            Effects.tell("pulse", 0.75f, 0.96f + 0.08f * effects.random().nextFloat());
        } else {
            effects.sound("pulse", from, 0.8f);
        }
        effects.sound("pulse_hit", to, 0.7f);
        light(from, Colours.PULSE, 5f, 1.6f, 0.09f);
        light(new Vector3d(back).mul(0.3).add(to), Colours.PULSE, 4f, 2.4f, 0.14f);
    }

    /** −Z along {@code way}. */
    static Quaternionf facing(Vector3f way) {
        Vector3f to = new Vector3f(way).normalize();
        return to.z > 0.9999f ? new Quaternionf().rotationY((float) Math.PI) : new Quaternionf().rotationTo(new Vector3f(0f, 0f, -1f), to);
    }

    void frame(float seconds) {
        streaks.removeIf(streak -> {
            streak.age += seconds;
            if (streak.age >= STREAK) {
                LocalPrefabs.destroy(streak.line);
                return true;
            }
            draw(streak);
            return false;
        });
        rings.removeIf(ring -> {
            ring.reach += GeneralComponent.RING_SPEED * 20f * seconds;
            ring.drawn += seconds;
            if (ring.drawn > 0.09f) {
                ring.drawn = 0f;
                round(ring);
            }
            return ring.reach > GeneralComponent.RING;
        });
        Vector3f quake = rings.isEmpty() ? new Vector3f() : new Vector3f().set(arena.toRoom(rings.getLast().middle));
        look.board.set(RoomLook.Board.QUAKE, quake, rings.isEmpty() ? 0f : rings.getLast().reach);
        if (hush > 0f && (hush -= seconds) <= 0f) {
            Vector3d floor = arena.toLevel(new Vector3d(Room.on(arena.down(), 0f, 0f, 0.3f)));
            effects.sound("landed", floor, 0.9f, 1f);
            effects.play("settle", floor, 1f, up());
        }
    }

    /** Dust and sparks all round where the ring is now. */
    private void round(Ring ring) {
        Vector3f up = new Vector3f(ring.side.up());
        Vector3f across = up.y != 0f ? new Vector3f(1f, 0f, 0f) : new Vector3f(0f, 1f, 0f);
        Vector3f along = new Vector3f(up).cross(across);
        int many = Math.round(4 + ring.reach);
        float turned = effects.random().nextFloat();
        for (int i = 0; i < many; i++) {
            double angle = 2 * Math.PI * (i + turned) / many;
            Vector3d at = new Vector3d(across).mul(Math.cos(angle) * ring.reach)
                    .add(new Vector3d(along).mul(Math.sin(angle) * ring.reach))
                    .add(ring.middle);
            if (Room.contains(arena.toRoom(at), -0.2)) {
                effects.play("ring", at, 1f, up);
            }
        }
        light(new Vector3d(ring.middle).add(new Vector3d(up)), Colours.FOE, ring.reach + 5f, 2f, 0.12f);
    }

    private static void draw(Streak streak) {
        float left = 1f - streak.age / STREAK;
        // its tail follows its head
        float gone = streak.length * (1f - left) * 0.6f;
        Vector3f way = streak.turned.transform(new Vector3f(0f, 0f, -gone));
        streak.line.place(new Vec3(streak.from.x + way.x, streak.from.y + way.y, streak.from.z + way.z), streak.turned);
        float thick = 0.034f * left;
        streak.line.root().transform().localScale(new Vector3f(thick, thick, streak.length - gone));
        Colours.paint(streak.glows, streak.colour, 1f);
    }

    void clear() {
        streaks.forEach(streak -> LocalPrefabs.destroy(streak.line));
        streaks.clear();
        rings.clear();
    }
}
