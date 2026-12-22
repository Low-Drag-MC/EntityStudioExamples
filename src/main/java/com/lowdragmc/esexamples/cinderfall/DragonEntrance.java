package com.lowdragmc.esexamples.cinderfall;

import com.lowdragmc.entitystudio.core.movement.MovementModes;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.movement.MovementComponent;
import com.lowdragmc.entitystudio.runtime.sequence.SequencePlayer;
import com.lowdragmc.entitystudio.runtime.sequence.Sequences;
import com.lowdragmc.entitystudio.runtime.warp.MotionWarpingComponent;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The dragon's entrance: a sequence ({@code dev/DragonStage} makes it) played once, the first time somebody comes onto
 * its ground. It wakes on its perch, flies round over the ground, comes down in the middle of it and breathes fire at
 * the sky; everybody there watches it through the sequence's cameras.
 *
 * <p>What the sequence's one role does is a montage's, whose take has the whole way of the body. What a sequence does not
 * say itself is said here: when the body is on its wings, by the sequence's events, as walking would not let it rise;
 * and where it comes down, which is the middle of the ground its {@link LairComponent} keeps.
 */
public final class DragonEntrance {

    public static final String SEQUENCE = BladeMoves.ref("sequence/dreadmaw_entrance.es_sequence.nbt");

    /** The sequence's role that is the dragon. */
    public static final String DRAGON = "dragon";

    // ---- its events

    public static final String TAKES_OFF = "takes_off";
    public static final String LANDS = "lands";

    private DragonEntrance() {}

    /** On the server; null when it has none left to make, nobody is there to see it, or its sequence is not to be had. */
    @Nullable
    static SequencePlayer play(LairComponent lair) {
        Entity self = lair.hostEntity();
        MovementComponent mover = self == null ? null : ESEntityRuntime.find(self, MovementComponent.class);
        String sequence = lair.entrance();
        List<ServerPlayer> watching = lair.visitors();
        if (mover == null
                || sequence.isEmpty()
                || watching.isEmpty()
                || !(self.level() instanceof ServerLevel level)) {
            return null;
        }
        lair.enter();
        Vec3 middle = lair.centre();
        MotionWarpingComponent warping = ESEntityRuntime.find(self, MotionWarpingComponent.class);
        if (warping != null) {
            warping.addOrUpdateWarpTargetFromLocationAndYaw(
                    DragonLeaps.STRIKE, middle.x, middle.y, middle.z, lair.homeYaw());
        }
        return Sequences.play(level, sequence)
                .bind(DRAGON, self)
                .origin(middle, lair.homeYaw())
                .viewers(watching)
                .protect(DRAGON)
                .onEvent(TAKES_OFF, event -> mover.queueNextMode(MovementModes.FLYING))
                .onEvent(LANDS, event -> mover.queueNextMode(MovementModes.FALLING))
                .start();
    }
}
