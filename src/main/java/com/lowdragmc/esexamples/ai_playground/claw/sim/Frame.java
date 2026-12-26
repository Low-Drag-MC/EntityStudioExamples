package com.lowdragmc.esexamples.ai_playground.claw.sim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What is sent of the machine after a tick: the crane, and the toys that moved in it. A toy that sleeps is not in it. Packed
 * by hand, as it goes out twenty times a second: about 30 bytes for the crane and 27 for a toy of five parts.
 */
public final class Frame {
    private static final int FULL = 1;
    private static final int CRANE = 2;
    private static final float LOWEST = -1.5f;
    private static final float SPAN = 4f;
    /** A finger's angles in a byte. */
    private static final float WIDEST = 1.2f;
    private static final float NARROWEST = -0.2f;
    private static final float HALF_ROOT = 0.70710678f;

    /** A toy as it lies after the tick. {@code held}: the claw has it. */
    public record Toy(int id, boolean held, ToyPose pose) {
    }

    /** Something that happened in the tick, to be seen and heard when the tick is shown. */
    public record Note(Moment moment, int number) {
    }

    public int tick;
    /** Whether every toy there is, is in it. */
    public boolean full;
    public boolean hasCrane;
    public Program.Phase phase = Program.Phase.IDLE;
    public int phaseTicks;
    /** The last of the driver's ticks that were played. */
    public int played;
    public final Rail rail = new Rail(Machine.HOME_X, Machine.HOME_Z);
    public float cable;
    public final Vector3f head = new Vector3f();
    public final Quaternionf headTurn = new Quaternionf();
    public final float[] fingers = new float[Crane.FINGERS];
    public final List<Toy> toys = new ArrayList<>();
    /** Toys that are no more in the machine. */
    public final List<Integer> gone = new ArrayList<>();
    public final List<Note> notes = new ArrayList<>();

    public boolean isEmpty() {
        return !full && !hasCrane && toys.isEmpty() && gone.isEmpty() && notes.isEmpty();
    }

    public byte[] write() {
        Packer out = new Packer();
        out.number(tick);
        out.u8((full ? FULL : 0) | (hasCrane ? CRANE : 0));
        if (hasCrane) {
            out.u8(phase.ordinal());
            out.number(phaseTicks);
            out.number(played);
            // as they are: the driver's client goes on from them and must come to the same place
            out.real(rail.x);
            out.real(rail.z);
            out.real(rail.speedX);
            out.real(rail.speedZ);
            out.length(cable);
            out.place(head);
            out.turn(headTurn);
            for (float finger : fingers) {
                out.u8(Math.clamp(Math.round((finger - NARROWEST) / (WIDEST - NARROWEST) * 255f), 0, 255));
            }
        }
        out.number(toys.size());
        for (Toy toy : toys) {
            out.number(toy.id);
            out.u8(toy.pose.kind.index() << 1 | (toy.held ? 1 : 0));
            out.place(toy.pose.trunk);
            for (Quaternionf turn : toy.pose.turns) {
                out.turn(turn);
            }
        }
        out.number(gone.size());
        gone.forEach(out::number);
        out.number(notes.size());
        for (Note note : notes) {
            out.u8(note.moment.ordinal());
            out.number(note.number);
        }
        return out.done();
    }

    public static Frame read(byte[] bytes) {
        Packer in = new Packer(bytes);
        Frame frame = new Frame();
        frame.tick = in.number();
        int flags = in.u8();
        frame.full = (flags & FULL) != 0;
        frame.hasCrane = (flags & CRANE) != 0;
        if (frame.hasCrane) {
            frame.phase = Program.Phase.values()[in.u8()];
            frame.phaseTicks = in.number();
            frame.played = in.number();
            frame.rail.x = in.real();
            frame.rail.z = in.real();
            frame.rail.speedX = in.real();
            frame.rail.speedZ = in.real();
            frame.cable = in.length();
            in.readPlace(frame.head);
            in.readTurn(frame.headTurn);
            for (int i = 0; i < Crane.FINGERS; i++) {
                frame.fingers[i] = in.u8() / 255f * (WIDEST - NARROWEST) + NARROWEST;
            }
        }
        for (int left = in.number(); left > 0; left--) {
            int id = in.number();
            int what = in.u8();
            ToyPose pose = new ToyPose(ToyTable.kind(what >> 1));
            in.readPlace(pose.trunk);
            for (Quaternionf turn : pose.turns) {
                in.readTurn(turn);
            }
            frame.toys.add(new Toy(id, (what & 1) != 0, pose));
        }
        for (int left = in.number(); left > 0; left--) {
            frame.gone.add(in.number());
        }
        for (int left = in.number(); left > 0; left--) {
            frame.notes.add(new Note(Moment.values()[in.u8()], in.number()));
        }
        return frame;
    }

    /** Bytes, written one after another or read so. */
    private static final class Packer {
        private byte[] bytes;
        private int at;

        Packer() {
            bytes = new byte[512];
        }

        Packer(byte[] bytes) {
            this.bytes = bytes;
        }

        byte[] done() {
            return Arrays.copyOf(bytes, at);
        }

        void u8(int value) {
            if (at == bytes.length) {
                bytes = Arrays.copyOf(bytes, at * 2);
            }
            bytes[at++] = (byte) value;
        }

        int u8() {
            return bytes[at++] & 0xFF;
        }

        void u16(int value) {
            u8(value >> 8);
            u8(value);
        }

        int u16() {
            return u8() << 8 | u8();
        }

        void i32(int value) {
            u16(value >>> 16);
            u16(value);
        }

        int i32() {
            return u16() << 16 | u16();
        }

        void real(float value) {
            i32(Float.floatToRawIntBits(value));
        }

        float real() {
            return Float.intBitsToFloat(i32());
        }

        /** Not negative, seven bits a byte. */
        void number(int value) {
            int left = value;
            while ((left & ~0x7F) != 0) {
                u8(left & 0x7F | 0x80);
                left >>>= 7;
            }
            u8(left);
        }

        int number() {
            int value = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                int part = u8();
                value |= (part & 0x7F) << shift;
                if ((part & 0x80) == 0) {
                    return value;
                }
            }
            throw new IllegalArgumentException("a number without an end");
        }

        /** To a sixteenth of a millimetre of a block. */
        void length(float value) {
            u16(Math.clamp(Math.round((value - LOWEST) / SPAN * 65535f), 0, 65535));
        }

        float length() {
            return u16() / 65535f * SPAN + LOWEST;
        }

        void place(Vector3f place) {
            length(place.x);
            length(place.y);
            length(place.z);
        }

        void readPlace(Vector3f into) {
            into.set(length(), length(), length());
        }

        /** The three smallest of the four, ten bits each: right to a tenth of a degree. */
        void turn(Quaternionf turn) {
            float[] four = {turn.x, turn.y, turn.z, turn.w};
            int largest = 0;
            for (int i = 1; i < 4; i++) {
                if (Math.abs(four[i]) > Math.abs(four[largest])) {
                    largest = i;
                }
            }
            float sign = four[largest] < 0f ? -1f : 1f;
            int packed = largest;
            for (int i = 0; i < 4; i++) {
                if (i != largest) {
                    packed = packed << 10 | Math.clamp(Math.round((four[i] * sign / HALF_ROOT + 1f) / 2f * 1023f), 0, 1023);
                }
            }
            i32(packed);
        }

        void readTurn(Quaternionf into) {
            int packed = i32();
            int largest = packed >>> 30;
            float[] four = new float[4];
            float left = 1f;
            for (int i = 3; i >= 0; i--) {
                if (i != largest) {
                    four[i] = ((packed & 1023) / 1023f * 2f - 1f) * HALF_ROOT;
                    left -= four[i] * four[i];
                    packed >>>= 10;
                }
            }
            four[largest] = (float) Math.sqrt(Math.max(0f, left));
            into.set(four[0], four[1], four[2], four[3]).normalize();
        }
    }
}
