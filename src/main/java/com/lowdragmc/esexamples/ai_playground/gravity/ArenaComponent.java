package com.lowdragmc.esexamples.ai_playground.gravity;

import com.lowdragmc.entitystudio.core.rpc.ESRpcSchema;
import com.lowdragmc.entitystudio.core.rpc.RpcArgTypes;
import com.lowdragmc.entitystudio.core.rpc.RpcArgs;
import com.lowdragmc.entitystudio.core.state.ESStateField;
import com.lowdragmc.entitystudio.core.state.ESStateSchema;
import com.lowdragmc.entitystudio.runtime.prefab.ESComponent;
import com.lowdragmc.esexamples.ai_playground.gravity.client.GravityClient;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Match;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Room;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Score;
import com.lowdragmc.esexamples.ai_playground.gravity.rules.Side;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The room of the game: which of its sides is down, and how the game in it stands, for every client. The game itself is
 * played by a {@link Round} on the server, from when somebody comes in until the last has left.
 */
public final class ArenaComponent extends Actor {

    public static final String TYPE = "es_examples_gravity:arena";

    private static final String CUE = "cue";

    /** From the shot at a panel to the turn, ticks: what a player's own body takes to be turned on both ends at once. */
    public static final int TURN_DELAY = 6;
    /** From one turn until a panel answers again, ticks. */
    public static final int RECHARGE = 50;

    private Side down = Side.FLOOR;
    private boolean charged = true;
    private Match.Phase phase = Match.Phase.IDLE;
    private int wave;
    private int left;
    private int points;
    private int streak;
    /** How the game went that is over, until the next. */
    private int kills;
    private int fallen;
    private int longest;
    private int turns;
    private int seconds;
    /** The most points anybody made in this room. */
    private int best;
    /** Whether it has been put straight and onto the ground, once in its life. */
    private boolean placed;
    private transient Vec3 origin = Vec3.ZERO;

    @Nullable
    private transient Round round;

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    protected void defineState(ESStateSchema.Builder<ESComponent> builder) {
        super.defineState(builder);
        builder.as(ArenaComponent.class)
                .varInt("down", ESStateField.NET, a -> a.down.ordinal(), (a, v) -> a.down = Side.at(v))
                .bool("charged", ESStateField.NET, a -> a.charged, (a, v) -> a.charged = v)
                .varInt("phase", ESStateField.NET, a -> a.phase.ordinal(), (a, v) -> a.phase = Match.Phase.at(v))
                .varInt("wave", ESStateField.NET, a -> a.wave, (a, v) -> a.wave = v)
                .varInt("left", ESStateField.NET, a -> a.left, (a, v) -> a.left = v)
                .varInt("points", ESStateField.NET, a -> a.points, (a, v) -> a.points = v)
                .varInt("streak", ESStateField.NET, a -> a.streak, (a, v) -> a.streak = v)
                .varInt("kills", ESStateField.NET, a -> a.kills, (a, v) -> a.kills = v)
                .varInt("fallen", ESStateField.NET, a -> a.fallen, (a, v) -> a.fallen = v)
                .varInt("longest", ESStateField.NET, a -> a.longest, (a, v) -> a.longest = v)
                .varInt("turns", ESStateField.NET, a -> a.turns, (a, v) -> a.turns = v)
                .varInt("seconds", ESStateField.NET, a -> a.seconds, (a, v) -> a.seconds = v)
                .varInt("best", ESStateField.NET | ESStateField.SAVE, a -> a.best, (a, v) -> a.best = v)
                .bool("placed", ESStateField.SAVE, a -> a.placed, (a, v) -> a.placed = v);
    }

    @Override
    protected void defineRpcs(ESRpcSchema.Builder<ESComponent> builder) {
        super.defineRpcs(builder);
        builder.as(ArenaComponent.class)
                .multicast(
                        CUE,
                        RpcArgs.of(RpcArgTypes.INT, RpcArgTypes.VEC3D, RpcArgTypes.VEC3D, RpcArgTypes.INT, RpcArgTypes.FLOAT),
                        (self, args, call) -> {
                            if (self.level().isClientSide()) {
                                GravityClient.cue(
                                        self,
                                        Cue.at((int) args[0]),
                                        (Vector3d) args[1],
                                        (Vector3d) args[2],
                                        (int) args[3],
                                        (float) args[4]);
                            }
                        });
    }

    @Override
    protected void play() {
        Entity host = hostEntity();
        if (!placed) {
            // its sides are the world's: it stands straight however it was put down, and its floor on the ground, not in it
            placed = true;
            host.moveTo(host.getX(), host.getY() + Room.WALL, host.getZ(), 180f, 0f);
        }
        if (round != null) {
            round.tick();
            if (round.isLeft()) {
                closeRound();
            } else {
                publish(round);
            }
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        closeRound();
    }

    private void closeRound() {
        if (round != null) {
            Round over = round;
            round = null;
            over.close();
            down = Side.FLOOR;
            charged = true;
            phase = Match.Phase.IDLE;
            markStateDirty();
        }
    }

    private void publish(Round round) {
        Match match = round.match();
        boolean ready = round.isCharged();
        int nowStreak = match.score().streak();
        if (down != round.down()
                || charged != ready
                || phase != match.phase()
                || wave != match.wave()
                || left != match.left()
                || points != match.score().points()
                || streak != nowStreak) {
            down = round.down();
            charged = ready;
            if (phase != match.phase() && match.phase().isOver()) {
                sum(match.score());
            }
            phase = match.phase();
            wave = match.wave();
            left = match.left();
            points = match.score().points();
            streak = nowStreak;
            markStateDirty();
        }
    }

    private void sum(Score score) {
        kills = score.kills();
        fallen = score.killsByGravity();
        longest = score.longest();
        turns = score.turns();
        seconds = score.seconds();
        best = Math.max(best, score.points());
    }

    /** Server. The game going on in it, begun when there is none. */
    public Round round() {
        if (round == null) {
            round = new Round(this, (ServerLevel) level());
        }
        return round;
    }

    /** Server. The game going on in it, null while nobody plays. */
    @Nullable
    public Round roundOrNull() {
        return round;
    }

    /** Server. Tells every client that can see the room. */
    void cue(Cue cue, Vector3dc from, Vector3dc to, @Nullable Entity who, float amount) {
        rpc(CUE, cue.ordinal(), new Vector3d(from), new Vector3d(to), who == null ? -1 : who.getId(), amount);
    }

    /** The middle of the floor, in the level. What was in the room may ask for a moment after it is gone. */
    public Vec3 origin() {
        Entity host = hostEntity();
        if (host != null) {
            origin = host.position();
        }
        return origin;
    }

    /** {@code at} measured from {@link #origin}, as {@link Room} has it. */
    public Vector3d toRoom(Vector3dc at) {
        Vec3 origin = origin();
        return new Vector3d(at).sub(origin.x, origin.y, origin.z);
    }

    public Vector3d toLevel(Vector3dc inRoom) {
        Vec3 origin = origin();
        return new Vector3d(inRoom).add(origin.x, origin.y, origin.z);
    }

    /** The side everything falls to. */
    public Side down() {
        return round == null ? down : round.down();
    }

    /** Whether a panel would answer a shot. */
    public boolean isCharged() {
        return round == null ? charged : round.isCharged();
    }

    public Match.Phase phase() {
        return phase;
    }

    public int wave() {
        return wave;
    }

    /** How many of the wave are still to be killed. */
    public int left() {
        return left;
    }

    public int points() {
        return points;
    }

    /** How many the last turn has killed. */
    public int streak() {
        return streak;
    }

    /** How many the game that is over has seen in pieces. */
    public int kills() {
        return kills;
    }

    /** How many of them by a fall. */
    public int fallen() {
        return fallen;
    }

    /** The most of them by one turn. */
    public int longest() {
        return longest;
    }

    public int turns() {
        return turns;
    }

    public int seconds() {
        return seconds;
    }

    public int best() {
        return best;
    }
}
