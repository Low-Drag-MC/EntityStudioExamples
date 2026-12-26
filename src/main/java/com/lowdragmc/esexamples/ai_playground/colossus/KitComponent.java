package com.lowdragmc.esexamples.ai_playground.colossus;

import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.entity.ESEntityRuntime;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.colossus.body.Climb;
import com.lowdragmc.esexamples.ai_playground.colossus.climb.ClimberMovement;
import com.lowdragmc.esexamples.ai_playground.colossus.rules.Vitals;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** What a player wears in the arena: which arena it is, and how they are. */
public final class KitComponent extends ESComponent {

    public static final String TYPE = ColossusExample.NS + ":kit";

    /** Ticks nothing hurts them after they were struck down. */
    private static final int MERCY = 50;

    private int arenaId = -1;
    private final Vitals vitals = new Vitals();
    /** How often they were struck down: a client sees by it that it has just happened. */
    private int downs;

    @Nullable
    private transient ArenaComponent arena;

    // server: of the climb's own counts, what has been reckoned with
    private transient float harm;
    private transient int plunges;
    private transient int mercy;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(KitComponent.class)
                .varInt("arena", ESStateField.NET, k -> k.arenaId + 1, (k, v) -> k.arenaId = v - 1)
                .varInt("downs", ESStateField.NET, k -> k.downs, (k, v) -> k.downs = v)
                .f32("health", ESStateField.NET, k -> k.vitals.health, (k, v) -> k.vitals.health = v);
    }

    /** Server. */
    void join(ArenaComponent arena) {
        arenaId = arena.hostEntity().getId();
        markStateDirty();
    }

    public boolean isJoined() {
        return arenaId >= 0;
    }

    /** The arena they are in, null until it is known here. */
    @Nullable
    public ArenaComponent arena() {
        Entity host = arenaId < 0 || level() == null ? null : level().getEntity(arenaId);
        if (host == null) {
            arena = null;
        } else if (arena == null || arena.hostEntity() != host) {
            arena = ESEntityRuntime.find(host, ArenaComponent.class);
        }
        return arena;
    }

    public float health() {
        return vitals.health;
    }

    public int downs() {
        return downs;
    }

    public ClimberMovement mover() {
        return owner().getComponent(ClimberMovement.class);
    }

    /** Server, every tick in the arena: what their last moves have cost them, and done to the giant. */
    void live(ArenaComponent arena, Fight fight) {
        Climb climb = mover().climb();
        float before = vitals.health;
        if (mercy > 0) {
            mercy--;
        } else if (!arena.isWon()) {
            vitals.hurt(climb.harm - harm);
        }
        harm = climb.harm;
        if (climb.plunges > plunges) {
            fight.strike(climb.plungeSeal, climb.plungePower);
        }
        plunges = climb.plunges;
        vitals.tick();
        if (vitals.isDown()) {
            vitals.restore();
            downs++;
            mercy = MERCY;
            fight.struckDown();
            mover().restart();
        }
        if (vitals.health != before || mercy == MERCY) {
            markStateDirty();
        }
    }
}
