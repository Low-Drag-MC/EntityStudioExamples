package com.lowdragmc.esexamples.ai_playground.tabletop.rules;

import java.util.Arrays;

/** Numbers one behind the other in as many bits as each needs: written on one side, read in the same order on the other. */
final class Bits {

    private byte[] bytes;
    private int at;

    Bits() {
        bytes = new byte[256];
    }

    Bits(byte[] bytes) {
        this.bytes = bytes;
    }

    byte[] take() {
        return Arrays.copyOf(bytes, (at + 7) >> 3);
    }

    /** The lowest {@code bits} of {@code value}. */
    void put(int value, int bits) {
        if (at + bits > bytes.length * 8) {
            bytes = Arrays.copyOf(bytes, bytes.length * 2);
        }
        for (int i = 0; i < bits; i++, at++) {
            if ((value >>> i & 1) != 0) {
                bytes[at >> 3] |= (byte) (1 << (at & 7));
            }
        }
    }

    void put(boolean value) {
        put(value ? 1 : 0, 1);
    }

    /** A number that is mostly small. */
    void putAny(int value) {
        while (value >>> 7 != 0) {
            put(value & 0x7f | 0x80, 8);
            value >>>= 7;
        }
        put(value, 8);
    }

    int get(int bits) {
        if (at + bits > bytes.length * 8) {
            throw new IllegalArgumentException("cut short");
        }
        int value = 0;
        for (int i = 0; i < bits; i++, at++) {
            value |= (bytes[at >> 3] >>> (at & 7) & 1) << i;
        }
        return value;
    }

    boolean get() {
        return get(1) != 0;
    }

    int getAny() {
        int value = 0;
        for (int shift = 0; shift < 32; shift += 7) {
            int part = get(8);
            value |= (part & 0x7f) << shift;
            if ((part & 0x80) == 0) {
                break;
            }
        }
        return value;
    }
}
