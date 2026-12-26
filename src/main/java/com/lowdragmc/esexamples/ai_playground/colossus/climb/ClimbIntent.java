package com.lowdragmc.esexamples.ai_playground.colossus.climb;

import com.lowdragmc.entitystudio.core.movement.MoveIntentBlock;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlockType;
import com.lowdragmc.entitystudio.core.movement.MoveIntentBlocks;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.esexamples.ai_playground.colossus.ColossusExample;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Want;
import net.minecraft.util.Mth;

/**
 * What a player asks for in one tick, and which of the giant's ticks they saw as they asked. The server moves them over
 * the giant as it was then: they stand where they saw themselves stand, however long their word took.
 */
public final class ClimbIntent implements MoveIntentBlock {

    private static final int JUMP = 1;
    private static final int HOLD = 2;
    private static final int DROP = 4;
    private static final int STRIKE = 8;

    public static final ESStateSchema<ClimbIntent> SCHEMA = ESStateSchema.<ClimbIntent>builder()
            .varInt("tick", ESStateField.NET, b -> b.tick, (b, v) -> b.tick = v)
            .f32("right", ESStateField.NET, b -> b.want.right, (b, v) -> b.want.right = v)
            .f32("ahead", ESStateField.NET, b -> b.want.ahead, (b, v) -> b.want.ahead = v)
            .f32("yaw", ESStateField.NET, b -> b.want.yaw, (b, v) -> b.want.yaw = v)
            .varInt("keys", ESStateField.NET, ClimbIntent::keys, ClimbIntent::keys)
            .build();

    public static final MoveIntentBlockType<ClimbIntent> TYPE =
            MoveIntentBlocks.register(ColossusExample.NS + ":climb", ClimbIntent::new, SCHEMA);

    public int tick;
    public final Want want = new Want();

    /** So that both sides know of it before the first request is read. */
    public static void bootstrap() {}

    private int keys() {
        return (want.jump ? JUMP : 0) | (want.hold ? HOLD : 0) | (want.drop ? DROP : 0) | (want.strike ? STRIKE : 0);
    }

    private void keys(int keys) {
        want.jump = (keys & JUMP) != 0;
        want.hold = (keys & HOLD) != 0;
        want.drop = (keys & DROP) != 0;
        want.strike = (keys & STRIKE) != 0;
    }

    @Override
    public void copyFrom(MoveIntentBlock other) {
        ClimbIntent from = (ClimbIntent) other;
        tick = from.tick;
        want.copyFrom(from.want);
    }

    @Override
    public boolean matches(MoveIntentBlock other) {
        return other instanceof ClimbIntent b
                && tick == b.tick
                && want.right == b.want.right
                && want.ahead == b.want.ahead
                && want.yaw == b.want.yaw
                && keys() == b.keys();
    }

    @Override
    public void reset() {
        tick = 0;
        want.copyFrom(new Want());
    }

    @Override
    public void sanitise() {
        want.right = Float.isFinite(want.right) ? Mth.clamp(want.right, -1f, 1f) : 0f;
        want.ahead = Float.isFinite(want.ahead) ? Mth.clamp(want.ahead, -1f, 1f) : 0f;
        want.yaw = Float.isFinite(want.yaw) ? Mth.wrapDegrees(want.yaw) : 0f;
    }
}
