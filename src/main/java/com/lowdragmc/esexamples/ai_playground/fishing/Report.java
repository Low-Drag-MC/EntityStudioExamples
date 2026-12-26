package com.lowdragmc.esexamples.ai_playground.fishing;

import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fight;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fish;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Fisher;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Hull;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.LureKind;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Moment;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.OldOne;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Sea;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Strokes;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Tackle;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Track;
import com.lowdragmc.esexamples.ai_playground.fishing.rules.Voyage;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** How the voyage stands at one tick, in few bytes: where the boats and the lines are, how the fish go on, what happened. */
public final class Report {

    /** A boat, and up to which stroke of who rows it. */
    public record Boat(int number, Hull hull, int done, Vector3f pull) {}

    /**
     * One's line.
     *
     * @param fish the number of the fish on it; −1 for none, {@link #OLD} for the Old One
     * @param out how much of it is out
     * @param strain how tight it is, 1 is as much as it bears
     * @param danger how near it is to its end, and by what: one of {@link Fight.End} by number
     */
    public record Line(int who, Tackle.State state, LureKind lure, boolean reels, boolean gives, float yaw, float pitch, Vector3f cork, float hangs,
            float depth, int fish, float out, float strain, float danger, int by) {

        /** The same with other hands at the reel. */
        public Line with(boolean reels, boolean gives) {
            return new Line(who, state, lure, reels, gives, yaw, pitch, cork, hangs, depth, fish, out, strain, danger, by);
        }
    }

    public static final int OLD = 63;

    public record Told(int fish, Fish.Mood mood, float size, Track track) {}

    public record Old(OldOne.Phase phase, int since, int who, int side, float stamina, Track track) {}

    private static final float PLACE = 512f;
    private static final float FINE = 9000f;

    public int tick;
    /** Everything there is, for who comes to it anew. */
    public boolean whole;
    public final List<Boat> boats = new ArrayList<>();
    public final List<Line> lines = new ArrayList<>();
    public final List<Told> fish = new ArrayList<>();
    @Nullable
    public Old old;
    public final List<Moment> moments = new ArrayList<>();

    // ---- written on the server

    /** What was told of a voyage already, that need not be told again. */
    static final class Known {
        private final Hull[] boats = new Hull[2];
        private final int[] boatsAt = new int[2];
        private Fish.Mood[] moods;
        private OldOne.Phase phase;
    }

    /**
     * @param known what everybody who gets this has been told, or null for all of it anew: then nothing is taken for told
     */
    static byte[] write(Voyage voyage, Strokes[] strokes, @Nullable Known known, List<Moment> moments) {
        FriendlyByteBuf out = new FriendlyByteBuf(Unpooled.buffer(256));
        out.writeVarInt(voyage.tick);
        out.writeBoolean(known == null);
        boats(out, voyage, strokes, known);
        int count = 0;
        for (Fisher one : voyage.fishers) {
            count += one != null ? 1 : 0;
        }
        out.writeByte(count);
        for (Fisher one : voyage.fishers) {
            if (one != null) {
                line(out, one, voyage);
            }
        }
        fish(out, voyage, known);
        old(out, voyage, known);
        out.writeVarInt(moments.size());
        for (Moment moment : moments) {
            out.writeByte(moment.type().ordinal());
            out.writeByte(moment.who());
            out.writeVarInt(moment.what() + 1);
            out.writeFloat(moment.much());
            place(out, moment.at());
        }
        byte[] bytes = new byte[out.readableBytes()];
        out.readBytes(bytes);
        out.release();
        return bytes;
    }

    private static void boats(FriendlyByteBuf out, Voyage voyage, Strokes[] strokes, @Nullable Known known) {
        int which = 0;
        for (int i = 0; i < 2; i++) {
            Hull hull = voyage.boats[i];
            Hull told = known == null ? null : known.boats[i];
            boolean still = told != null && told.x == hull.x && told.z == hull.z && told.yaw == hull.yaw && hull.stroke == 0;
            // now and then all the same: the strokes that were done are told with it
            if (!still || voyage.tick - known.boatsAt[i] > 10) {
                which |= 1 << i;
            }
        }
        out.writeByte(which);
        for (int i = 0; i < 2; i++) {
            if ((which & 1 << i) != 0) {
                Hull hull = voyage.boats[i];
                if (known != null) {
                    known.boats[i] = new Hull().set(hull);
                    known.boatsAt[i] = voyage.tick;
                }
                out.writeFloat(hull.x);
                out.writeFloat(hull.z);
                out.writeFloat(hull.yaw);
                out.writeFloat(hull.vx);
                out.writeFloat(hull.vz);
                out.writeFloat(hull.spin);
                out.writeByte(hull.stroke);
                out.writeByte(hull.ahead + 1 | hull.turn + 1 << 2);
                out.writeVarInt(strokes[i].done);
                Vector3f pull = voyage.pulls[i];
                out.writeShort(Math.round(pull.x * 1000));
                out.writeShort(Math.round(pull.y * 1000));
                out.writeShort(Math.round(pull.z * 1000));
            }
        }
    }

    private static void line(FriendlyByteBuf out, Fisher one, Voyage voyage) {
        Tackle tackle = one.tackle;
        out.writeByte(one.who | tackle.state.ordinal() << 2 | (one.pulls ? 32 : 0) | (one.gives ? 64 : 0));
        out.writeByte(tackle.lure.ordinal() | Math.round(tackle.depth * 4f) << 2);
        out.writeShort(Math.round(Math.clamp(one.yaw, -3.6f, 3.6f) * FINE));
        out.writeByte(Math.round(one.pitch * 80f));
        if (tackle.state == Tackle.State.FLIES || tackle.state == Tackle.State.SWIMS) {
            place(out, tackle.cork);
            out.writeByte(Math.round(tackle.hangs * 16f));
        } else if (tackle.state == Tackle.State.FAST) {
            Fight fight = one.fight;
            boolean old = fight == null;
            out.writeByte(old ? OLD : one.hooked.id);
            out.writeShort(Math.round((old ? voyage.old.out : fight.out) * 100f));
            out.writeByte(Math.round(Math.clamp(old ? voyage.old.strain : fight.strain, 0f, 2.5f) * 100f));
            float[] ends = old ? new float[] {voyage.old.snap, 0f, 0f, 0f} : new float[] {fight.snap, fight.loose, fight.torn, fight.frayed};
            int by = 0;
            for (int i = 1; i < ends.length; i++) {
                by = ends[i] > ends[by] ? i : by;
            }
            out.writeByte(Math.round(Math.clamp(ends[by], 0f, 1f) * 63f) << 2 | by);
        }
    }

    private static void fish(FriendlyByteBuf out, Voyage voyage, @Nullable Known known) {
        List<Fish> all = voyage.sea.fish;
        if (known != null && known.moods == null) {
            known.moods = new Fish.Mood[all.size()];
        }
        List<Fish> tell = new ArrayList<>();
        for (Fish one : all) {
            if (known == null) {
                if (one.told == null) {
                    Sea.tell(one, voyage.tick, 0f);
                }
                tell.add(one);
                continue;
            }
            boolean other = known.moods[one.id] != one.mood;
            if (other) {
                known.moods[one.id] = one.mood;
                one.told = null;
            }
            float off = one.mood == Fish.Mood.FAST ? 0.05f : one.isTempted() ? 0.07f : 0.12f;
            if (one.mood == Fish.Mood.CAUGHT ? other : Sea.tell(one, voyage.tick, off) != null) {
                tell.add(one);
            }
        }
        out.writeByte(tell.size());
        for (Fish one : tell) {
            out.writeByte(one.id);
            out.writeByte(one.mood.ordinal() | Math.round((Math.clamp(one.size, 0.7f, 1.45f) - 0.7f) / 0.75f * 31f) << 3);
            if (one.mood != Fish.Mood.CAUGHT) {
                // for one who comes anew the last word again, from when it was
                out.writeByte(voyage.tick - one.told.tick());
                out.writeLong(one.told.pack());
            }
        }
    }

    private static void old(FriendlyByteBuf out, Voyage voyage, @Nullable Known known) {
        OldOne old = voyage.old;
        boolean there = voyage.phase != Voyage.Phase.FISHING && old.phase != OldOne.Phase.GONE;
        out.writeByte(there ? 1 : 0);
        if (there) {
            out.writeByte(old.phase.ordinal() | (old.side > 0 ? 16 : 0));
            out.writeVarInt(old.since);
            out.writeByte(old.who);
            out.writeByte(Math.round(old.stamina * 100f));
            place(out, old.at);
            out.writeLong(new Track(voyage.tick, old.at.x, old.at.y, old.at.z, old.yaw, old.pitch, old.speed, old.turns).pack());
        }
    }

    private static void place(FriendlyByteBuf out, Vector3f at) {
        out.writeShort(Math.round(at.x * PLACE));
        out.writeShort(Math.round(at.y * PLACE));
        out.writeShort(Math.round(at.z * PLACE));
    }

    // ---- read on a client

    static Report read(byte[] bytes) {
        FriendlyByteBuf in = new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes));
        Report report = new Report();
        int tick = report.tick = in.readVarInt();
        report.whole = in.readBoolean();
        int which = in.readByte();
        for (int i = 0; i < 2; i++) {
            if ((which & 1 << i) != 0) {
                Hull hull = new Hull(in.readFloat(), in.readFloat(), in.readFloat());
                hull.vx = in.readFloat();
                hull.vz = in.readFloat();
                hull.spin = in.readFloat();
                hull.stroke = in.readByte();
                int way = in.readByte();
                hull.ahead = (way & 3) - 1;
                hull.turn = (way >> 2 & 3) - 1;
                report.boats.add(new Boat(i, hull, in.readVarInt(), new Vector3f(in.readShort(), in.readShort(), in.readShort()).mul(0.001f)));
            }
        }
        for (int left = in.readByte(); left > 0; left--) {
            report.lines.add(line(in));
        }
        for (int left = in.readByte(); left > 0; left--) {
            int id = in.readByte();
            int how = in.readUnsignedByte();
            Fish.Mood mood = Fish.Mood.values()[how & 7];
            float size = 0.7f + (how >> 3) / 31f * 0.75f;
            Track track = mood == Fish.Mood.CAUGHT ? null : Track.unpack(tick - in.readByte(), in.readLong());
            report.fish.add(new Told(id, mood, size, track));
        }
        if (in.readByte() != 0) {
            int how = in.readByte();
            int since = in.readVarInt();
            int who = in.readByte();
            float stamina = in.readByte() / 100f;
            Vector3f at = place(in);
            Track track = Track.unpack(tick, in.readLong());
            // its place is told finer than a fish's: it is big, and near
            report.old = new Old(OldOne.Phase.values()[how & 15], since, who, (how & 16) != 0 ? 1 : -1, stamina,
                    new Track(tick, at.x, at.y, at.z, track.yaw(), track.pitch(), track.speed(), track.turns()));
        }
        for (int left = in.readVarInt(); left > 0; left--) {
            report.moments.add(new Moment(
                    Moment.Type.values()[in.readByte()], in.readByte(), in.readVarInt() - 1, in.readFloat(), place(in)));
        }
        return report;
    }

    private static Line line(FriendlyByteBuf in) {
        int how = in.readByte();
        int lure = in.readUnsignedByte();
        Tackle.State state = Tackle.State.values()[how >> 2 & 7];
        float yaw = in.readShort() / FINE;
        float pitch = in.readByte() / 80f;
        Vector3f cork = new Vector3f();
        float hangs = 0f;
        int fish = -1;
        float out = 0f;
        float strain = 0f;
        int danger = 0;
        if (state == Tackle.State.FLIES || state == Tackle.State.SWIMS) {
            cork = place(in);
            hangs = in.readUnsignedByte() / 16f;
        } else if (state == Tackle.State.FAST) {
            fish = in.readByte();
            out = in.readShort() / 100f;
            strain = in.readUnsignedByte() / 100f;
            danger = in.readUnsignedByte();
        }
        return new Line(how & 3, state, LureKind.at(lure & 3), (how & 32) != 0, (how & 64) != 0, yaw, pitch, cork, hangs, (lure >> 2) / 4f, fish, out, strain,
                (danger >> 2) / 63f, danger & 3);
    }

    private static Vector3f place(FriendlyByteBuf in) {
        return new Vector3f(in.readShort(), in.readShort(), in.readShort()).div(PLACE);
    }
}
