package dev.besslab.modbus;

import dev.besslab.plan.RegisterMap.Register;

/** How SunSpec puts a number into registers: the high part first, and one special number that means "I do not have this". */
public final class Codec {

    private Codec() {}

    public static void write(Register one, long raw, byte[] into, int at) {
        for (int i = one.size() * 2 - 1; i >= 0; i--) {
            into[at + i] = (byte) raw;
            raw >>= 8;
        }
    }

    /** @return NaN when the device does not have this value */
    public static double read(Register one, byte[] from, int at) {
        long raw = 0;
        for (int i = 0; i < one.size() * 2; i++) {
            raw = raw << 8 | from[at + i] & 0xFF;
        }
        if (raw == (missing(one) & mask(one)) && !one.type().equals("acc32")) {
            return Double.NaN;
        }
        int unused = 64 - bits(one);
        return signed(one) ? raw << unused >> unused : raw;
    }

    /** The nearest number that the register can hold, and never the one that means "missing". */
    static long fit(Register one, double value) {
        long most = signed(one) ? mask(one) >>> 1 : one.type().startsWith("bitfield") ? mask(one) >>> 1 : bits(one) == 64 ? Long.MAX_VALUE : mask(one) - 1;
        return Math.clamp(Math.round(value), signed(one) ? -most : 0, most);
    }

    static long missing(Register one) {
        return switch (one.type()) {
            case "acc32", "string" -> 0;
            case "uint16", "enum16", "uint32", "uint64" -> mask(one);
            default -> 1L << bits(one) - 1; // signed numbers, scales, bit fields and padding
        };
    }

    private static boolean signed(Register one) {
        return one.type().startsWith("int") || one.type().equals("sunssf");
    }

    private static int bits(Register one) {
        return Math.min(64, one.size() * 16);
    }

    private static long mask(Register one) {
        return bits(one) == 64 ? -1 : (1L << bits(one)) - 1;
    }
}
