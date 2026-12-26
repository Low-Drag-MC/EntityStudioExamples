package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.esexamples.ai_playground.gravity.rules.Reach;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** What a drone shoots: flies straight on, whichever way is down, until it meets a player or a wall. */
public final class BoltComponent extends Actor implements Resident {

    public static final String TYPE = "es_examples_gravity:bolt";

    private static final float RADIUS = 0.2f;
    /** Half as thick as a player is, and how tall one is. */
    private static final float PLAYER = 0.35f;

    @Nullable
    private transient Round round;
    private final transient Vector3f velocity = new Vector3f();
    private transient float damage;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void moveIn(Round round) {
        this.round = round;
    }

    /** Before it ticks. {@code velocity} in blocks/s. */
    void fly(Vector3f velocity, float damage) {
        this.velocity.set(velocity);
        this.damage = damage;
    }

    @Override
    protected void play() {
        if (round == null) {
            return;
        }
        Entity host = hostEntity();
        Vector3d from = new Vector3d(host.getX(), host.getY(), host.getZ());
        Vector3f way = new Vector3f(velocity).normalize();
        double step = velocity.length() / 20;
        double clear = Room.trace(round.arena().toRoom(from), way, step);
        KitComponent hit = null;
        for (KitComponent kit : round.kits()) {
            if (kit.isUp()) {
                Vector3d feet = Mark.over(kit.hostEntity(), PLAYER);
                Vector3d head = Mark.over(kit.hostEntity(), 1.8 - PLAYER);
                double at = Reach.along(from, way, step, feet, head, PLAYER + RADIUS);
                if (at <= clear) {
                    clear = at;
                    hit = kit;
                }
            }
        }
        Vector3d to = new Vector3d(way).mul(clear).add(from);
        if (hit != null) {
            hit.hurt(damage, new Vector3d(from).sub(new Vector3d(way).mul(4)));
        }
        if (hit != null || clear < step) {
            round.arena().cue(Cue.BOLT_HIT, to, to, host, 0f);
            host.discard();
            return;
        }
        host.setPos(to.x, to.y, to.z);
    }
}
