package com.lowdragmc.esexamples.ai_playground.gravity.client;

import com.lowdragmc.esexamples.ai_playground.gravity.FoeComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.GeneralComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.Puppet;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** The General: everything they do is a clip of its own, and gold runs in the cracks of every fall. */
final class GeneralLook extends FoeLook {

    private final GeneralComponent general;

    GeneralLook(GeneralComponent general) {
        super(general, Puppet.URN);
        this.general = general;
    }

    int cracks() {
        return general.cracks();
    }

    @Override
    void enters() {
        room.general(this);
    }

    @Override
    void hurt(float by) {}

    @Override
    void changed(FoeComponent.Act before, FoeComponent.Act now) {
        switch (now) {
            case FALL -> {
                figure.keep("tumble");
                if (room != null) {
                    room.effects.sound("tumble", foe.middle(), 1f, 0.55f);
                }
            }
            case HOLD -> figure.keep("hold");
            case HUNT -> figure.keep(null);
            case LAND -> figure.play("land");
            case ROAR -> figure.play("roar");
            case SLAM -> figure.play("slam");
            case SWEEP -> figure.play("sweep");
            case SPEW -> figure.play("spew");
            case CRASH -> figure.play("crash");
            case BURST -> figure.play("burst");
            default -> {}
        }
    }

    @Override
    public void tick() {
        super.tick();
        figure.cracked(general.cracks() / (float) general.kind().health());
        if (general.act() == FoeComponent.Act.BURST && room != null) {
            // it shakes, and gold light breaks out of it
            figure.flash(Colours.GOLD, 0.55f);
            Vector3d at = general.middle();
            Vector3d around = new Vector3d(room.effects.random().nextGaussian(), room.effects.random().nextGaussian(), room.effects.random().nextGaussian());
            room.effects.play("gold", around.mul(0.6).add(at), 1f, null);
            room.lights.flash(room.arena.toRoom(at), Colours.GOLD, 14f, 5f, 0.25f);
            Effects.shake(at, 0.12f);
        }
    }

    @Override
    void step() {
        room.effects.sound("urn_step", general.feet(), 0.9f);
        room.effects.play("dust", new Vector3d(general.feet()).sub(new Vector3d(room.arena.down().up())), 1.6f, new Vector3f(room.arena.down().up()));
        Effects.shake(general.middle(), 0.16f);
    }

    @Override
    void shade() {
        Vec3 at = drawnAt();
        Vector3f up = Eyes.up(general.hostEntity());
        for (float high : new float[] {0.5f, 1.8f, 3.2f}) {
            room.body(new Vector3d(at.x + high * up.x, at.y + high * up.y, at.z + high * up.z), high > 1f ? 1.1f : 0.9f);
        }
        room.lights.shine(room.arena.toRoom(new Vector3d(at.x, at.y, at.z).add(new Vector3d(up).mul(4))), Colours.FOE, 7f, 0.9f);
    }

    @Override
    public void close() {
        super.close();
        if (room != null && room.general() == this) {
            room.general(null);
        }
    }
}
