package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.entitystudio.runtime.fx.FxHandle;
import com.lowdragmc.entitystudio.runtime.prefab.ESObject;
import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Mark;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import com.lowdragmc.esexamples.ai_playground.gravity.Shown;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.FoeKind;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** A foe as it is seen and heard: it does what its server says it is about, and its eye says how it is. */
class FoeLook implements Shown {

    /** What it does over the ground from one step to the next, blocks. */
    private static final float STRIDE = 1.4f;

    final FoeComponent foe;
    final Figure figure;
    @Nullable
    ArenaLook room;

    private float health = -1f;
    private float speed;
    private float walked;
    @Nullable
    private Vec3 was;
    private FoeComponent.Act act = FoeComponent.Act.HUNT;
    /** Rocked by a shot: leans away from it and swings back. */
    private final Vector3f lean = new Vector3f();
    private final Vector3f leanSpeed = new Vector3f();
    @Nullable
    private FxHandle steam;

    FoeLook(FoeComponent foe, Puppet who) {
        this.foe = foe;
        ESObject root = foe.owner().root();
        figure = new Figure(who, root);
        if (who != Puppet.URN && foe.hostEntity().tickCount < 20) {
            figure.play("rise");
        }
        if (who == Puppet.TEAPOT) {
            steam = Effects.on(figure.look, "steam", 1f);
            Minecraft.getInstance().getSoundManager().play(new Loop("teapot_loop", foe.hostEntity(), 0.6f));
        }
    }

    /** Where it is as it is drawn now. */
    Vec3 drawnAt() {
        return foe.hostEntity().getPosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }

    @Override
    public void tick() {
        if (room == null) {
            room = ArenaLook.at(foe.hostEntity().position());
            if (room != null) {
                room.board.show(foe.owner().root());
                enters();
            }
        }
        if (health >= 0f && foe.health() < health) {
            hurt(health - foe.health());
        }
        health = foe.health();
        FoeComponent.Act now = foe.act();
        if (now != act) {
            FoeComponent.Act before = act;
            act = now;
            changed(before, now);
        }
        go();
        eyes(now);
        figure.tick();
        if (foe.kind() == FoeKind.DRONE) {
            face();
        }
    }

    void enters() {
        if (figure.who == Puppet.VASE && foe.hostEntity().tickCount < 20) {
            room.effects.play("straw", new Vector3d(foe.feet()), 1f, new Vector3f(room.arena.down().up()));
            room.effects.sound("rise", foe.middle(), 0.7f);
        }
    }

    void hurt(float by) {
        figure.flash(Colours.HIT, by > 20f ? 1f : 0.6f);
        if (by > 20f && foe.act() == FoeComponent.Act.HUNT) {
            figure.play("hurt");
        }
    }

    /** It is shot from {@code way}, in the level. */
    void rocked(Vector3f way, float hard) {
        Vector3f own = foe.owner().root().levelMatrix(new Matrix4f(), 1f).getNormalizedRotation(new Quaternionf()).invert().transform(new Vector3f(way));
        // tips over the axis across the shot
        leanSpeed.add(new Vector3f(0f, 1f, 0f).cross(own).mul(hard));
    }

    void changed(FoeComponent.Act before, FoeComponent.Act now) {
        switch (now) {
            case FALL -> {
                figure.keep(foe.kind() == FoeKind.DRONE ? "reel" : "tumble");
                if (room != null && foe.kind() == FoeKind.WALKER) {
                    room.effects.sound("tumble", foe.middle(), 0.6f);
                }
            }
            case WINDUP -> {
                boolean walks = foe.kind() == FoeKind.WALKER;
                figure.play(walks ? foe.hostEntity().getRandom().nextBoolean() ? "strike" : "shears" : "spit");
                if (room != null) {
                    room.effects.sound(walks ? "windup" : "whistle", foe.middle(), 0.8f);
                }
            }
            case HUNT -> {
                figure.keep(null);
                if (before == FoeComponent.Act.FALL && foe.kind() == FoeKind.WALKER) {
                    figure.play("land", 1.6f);
                }
            }
            default -> {}
        }
    }

    /** How fast it goes, and its feet on the tiles. */
    private void go() {
        Vec3 at = foe.hostEntity().position();
        if (was != null) {
            Vector3f way = new Vector3f((float) (at.x - was.x), (float) (at.y - was.y), (float) (at.z - was.z));
            if (room != null) {
                Vector3f down = new Vector3f(room.arena.down().down());
                way.fma(-way.dot(down), down);
            }
            float now = way.length() * 20f;
            speed += (now - speed) * 0.5f;
            walked += way.length();
        }
        was = at;
        if (foe.kind() == FoeKind.DRONE) {
            return;
        }
        boolean cheers = foe.hasGivenUp() && act == FoeComponent.Act.HUNT && figure.who == Puppet.VASE;
        if (cheers) {
            figure.keep("cheer");
        }
        figure.speed(speed);
        float stride = foe.kind() == FoeKind.GENERAL ? 1.8f : STRIDE;
        if (walked > stride) {
            walked = 0f;
            if (act == FoeComponent.Act.HUNT && room != null) {
                step();
            }
        }
    }

    void step() {
        room.effects.sound("step", foe.feet(), 0.4f);
    }

    void eyes(FoeComponent.Act now) {
        figure.eye(switch (now) {
            case WINDUP, SLAM, SWEEP, SPEW -> 3.2f;
            case ROAR, BURST -> 3.8f;
            case FALL, CRASH -> 0.45f;
            default -> 1f;
        });
    }

    /** Turns the teapot to the nearest player, however its body has been knocked about. */
    private void face() {
        Vector3d at = foe.middle();
        Player nearest = Minecraft.getInstance().level.getNearestPlayer(at.x, at.y, at.z, 64, false);
        if (nearest == null || act == FoeComponent.Act.FALL) {
            return;
        }
        Vector3f way = Reach.way(at, Mark.over(nearest, 1)).normalize();
        Vector3f up = room == null ? Eyes.up(nearest) : new Vector3f(room.arena.down().up());
        if (Math.abs(way.dot(up)) > 0.98f) {
            return;
        }
        Quaternionf body = foe.owner().root().transform().levelMatrix().getUnnormalizedRotation(new Quaternionf());
        Quaternionf wanted = new Matrix4f().lookAlong(way, up).invert().getUnnormalizedRotation(new Quaternionf());
        Quaternionf now = new Quaternionf(figure.look.transform().localRotation());
        figure.look.transform().localRotation(now.slerp(body.invert().mul(wanted), 0.35f));
    }

    @Override
    public void frame(float seconds) {
        seconds = Math.min(seconds, 0.05f);
        if (foe.kind() == FoeKind.WALKER) {
            leanSpeed.fma(-140f * seconds, lean).mul(Math.max(0f, 1f - 9f * seconds));
            lean.fma(seconds, leanSpeed);
            float much = Math.min(lean.length(), 0.6f);
            Quaternionf turned = new Quaternionf();
            if (much > 0.002f) {
                Vector3f axis = new Vector3f(lean).normalize();
                turned.rotationAxis(much, axis.x, axis.y, axis.z);
            }
            figure.look.transform().localRotation(turned);
        }
        if (room != null) {
            shade();
        }
    }

    /** What it takes from the light: its feet and its belly. */
    void shade() {
        Vec3 at = drawnAt();
        if (foe.kind() == FoeKind.DRONE) {
            room.body(new Vector3d(at.x, at.y, at.z), 0.42f);
            return;
        }
        Vector3f up = Eyes.up(foe.hostEntity());
        room.body(new Vector3d(at.x + 0.25 * up.x, at.y + 0.25 * up.y, at.z + 0.25 * up.z), 0.34f);
        room.body(new Vector3d(at.x + up.x, at.y + up.y, at.z + up.z), 0.36f);
    }

    /** It bursts into its pieces, {@code speed} blocks/s fast as it was; its own body is gone in a moment. */
    void breaks(Vector3f speed, float force) {
        if (room == null) {
            return;
        }
        Vec3 origin = room.arena.origin();
        Matrix4f from = figure.look.levelMatrix(new Matrix4f(), 1f, origin.x, origin.y, origin.z);
        room.shards.breaks(figure.who, from, speed, force);
        figure.look.setVisible(false);
    }

    @Override
    public void close() {
        if (steam != null) {
            steam.stop(false);
        }
    }
}
