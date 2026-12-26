package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.core.movement.MoveStateBlock;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveStateBlocks;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateIn;
import com.lowdragmc.entitystudio.core.state.ESStateOut;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import org.joml.Vector3f;

/** A {@link Climb} as a part of a mover's predicted state. */
public final class ClimbBlock implements MoveStateBlock {

    public static final ESStateSchema<ClimbBlock> SCHEMA = ESStateSchema.<ClimbBlock>builder()
            .custom("seen", ESStateField.NET, ClimbBlock::writeSeen, ClimbBlock::readSeen)
            .custom("own", 0, ClimbBlock::writeOwn, ClimbBlock::readOwn)
            .build();

    public static final MoveStateBlockType<ClimbBlock> TYPE =
            MoveStateBlocks.register(ColossusExample.NS + ":climb", ClimbBlock::new, SCHEMA);

    public final Climb climb = new Climb();

    public static void bootstrap() {}

    @Override
    public void copyFrom(MoveStateBlock other) {
        climb.copyFrom(((ClimbBlock) other).climb);
    }

    @Override
    public boolean matches(MoveStateBlock other) {
        return other instanceof ClimbBlock b && climb.matches(b.climb);
    }

    @Override
    public void reset() {
        climb.copyFrom(new Climb());
    }

    /** What everybody sees of them. */
    private static void writeSeen(ClimbBlock b, ESStateOut out) {
        Climb c = b.climb;
        out.i8(c.phase.ordinal());
        out.varInt(c.bone);
        vector(out, c.at);
        out.f32(c.turn.x);
        out.f32(c.turn.y);
        out.f32(c.turn.z);
        out.f32(c.turn.w);
        out.varInt(c.charge);
        out.varInt(c.recover);
        out.varInt(c.roll);
        out.varInt(c.plunges);
        out.varInt(c.plungeSeal + 1);
        out.f32(c.plungePower);
        out.bool(c.loose > 0);
    }

    private static void readSeen(ClimbBlock b, ESStateIn in) {
        Climb c = b.climb;
        c.phase = Climb.Phase.of(in.i8());
        c.bone = in.varInt();
        vector(in, c.at);
        c.turn.set(in.f32(), in.f32(), in.f32(), in.f32());
        c.charge = in.varInt();
        c.recover = in.varInt();
        c.roll = in.varInt();
        c.plunges = in.varInt();
        c.plungeSeal = in.varInt() - 1;
        c.plungePower = in.f32();
        c.loose = in.bool() ? Math.max(1, c.loose) : 0;
    }

    /** What only their own machine has to know, to go on from here as the server does. */
    private static void writeOwn(ClimbBlock b, ESStateOut out) {
        Climb c = b.climb;
        vector(out, c.slack);
        out.f32(c.height);
        out.f32(c.hopHeight);
        vector(out, c.hopFrom);
        vector(out, c.hopOut);
        out.varInt(c.phaseTicks);
        out.f32(c.grip);
        out.varInt(c.rested);
        out.varInt(c.loose);
        out.varInt(c.cooldown);
        out.bool(c.side > 0);
        out.varInt(c.pressed);
        out.varInt(c.rollAsked);
        vector(out, c.rollWay);
        out.varInt(c.tick);
        out.varInt(c.blow + 1);
        out.f32(c.harm);
        out.bool(c.jumpHeld);
        out.bool(c.dropHeld);
    }

    private static void readOwn(ClimbBlock b, ESStateIn in) {
        Climb c = b.climb;
        vector(in, c.slack);
        c.height = in.f32();
        c.hopHeight = in.f32();
        vector(in, c.hopFrom);
        vector(in, c.hopOut);
        c.phaseTicks = in.varInt();
        c.grip = in.f32();
        c.rested = in.varInt();
        c.loose = in.varInt();
        c.cooldown = in.varInt();
        c.side = in.bool() ? 1 : -1;
        c.pressed = in.varInt();
        c.rollAsked = in.varInt();
        vector(in, c.rollWay);
        c.tick = in.varInt();
        c.blow = in.varInt() - 1;
        c.harm = in.f32();
        c.jumpHeld = in.bool();
        c.dropHeld = in.bool();
    }

    private static void vector(ESStateOut out, Vector3f v) {
        out.f32(v.x);
        out.f32(v.y);
        out.f32(v.z);
    }

    private static void vector(ESStateIn in, Vector3f v) {
        v.set(in.f32(), in.f32(), in.f32());
    }

}
