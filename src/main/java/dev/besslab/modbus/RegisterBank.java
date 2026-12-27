package dev.besslab.modbus;

import dev.besslab.plan.RegisterMap;
import dev.besslab.plan.RegisterMap.Register;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** The registers of one device: 16 bits each, whole numbers, with the scale in a register of its own. */
public final class RegisterBank {

    private final RegisterMap map;
    private final byte[] bytes;
    private final Map<Integer, Short> announced = new HashMap<>();

    RegisterBank(String device) {
        map = RegisterMap.of(device);
        bytes = new byte[(map.end() + 2 - RegisterMap.START) * 2];
        System.arraycopy("SunS".getBytes(StandardCharsets.US_ASCII), 0, bytes, 0, 4);
        map.all().values().forEach(one -> put(one, Codec.missing(one)));
        for (int model : RegisterMap.DEVICES.get(device)) {
            Register id = map.get(model, "ID");
            put(id, model);
            int next = RegisterMap.DEVICES.get(device).stream().map(other -> map.get(other, "ID").address()).filter(address -> address > id.address())
                    .min(Integer::compare).orElse(map.end());
            put(map.get(model, "L"), next - id.address() - 2);
        }
        Arrays.fill(bytes, bytes.length - 4, bytes.length - 2, (byte) 0xFF); // the end mark, with length 0
    }

    /** Writes a value in its own unit; the scale must be there already. NaN means that the device does not have it. */
    synchronized void set(String name, double value) {
        Register one = register(name);
        put(one, Double.isNaN(value) ? Codec.missing(one) : Codec.fit(one, value / unit(one)));
    }

    synchronized void text(String name, String text) {
        Register one = register(name);
        byte[] letters = Arrays.copyOf(text.getBytes(StandardCharsets.US_ASCII), one.size() * 2);
        System.arraycopy(letters, 0, bytes, at(one.address()), letters.length);
    }

    /** From now on the device tells everybody another scale than the one it uses. */
    synchronized void announceScale(String name, int scale) {
        announced.put(register(name).scaleAt(), (short) scale);
    }

    /** @return null when an address does not exist */
    synchronized byte[] read(int address, int quantity) {
        if (address < RegisterMap.START || address + quantity > map.end() + 2) {
            return null;
        }
        byte[] copy = Arrays.copyOfRange(bytes, at(address), at(address + quantity));
        announced.forEach((where, scale) -> {
            if (where >= address && where < address + quantity) {
                copy[(where - address) * 2] = (byte) (scale >> 8);
                copy[(where - address) * 2 + 1] = scale.byteValue();
            }
        });
        return copy;
    }

    /** What a client wants to write, by name. @return null when it hits something else than whole, writable values */
    synchronized Map<String, Double> wishes(int address, byte[] values) {
        Map<String, Double> wishes = new LinkedHashMap<>();
        int covered = 0;
        for (var entry : map.all().entrySet()) {
            Register one = entry.getValue();
            if (one.writable() && one.address() >= address && one.address() + one.size() <= address + values.length / 2) {
                wishes.put(entry.getKey(), Codec.read(one, values, (one.address() - address) * 2) * unit(one));
                covered += one.size();
            }
        }
        return covered * 2 == values.length ? wishes : null;
    }

    private double unit(Register one) {
        if (one.scaleAt() == null) {
            return 1;
        }
        int at = at(one.scaleAt());
        return Math.pow(10, (short) (bytes[at] << 8 | bytes[at + 1] & 0xFF));
    }

    private Register register(String name) {
        int dot = name.indexOf('.');
        return map.get(Integer.parseInt(name.substring(0, dot)), name.substring(dot + 1));
    }

    private void put(Register one, long raw) {
        Codec.write(one, raw, bytes, at(one.address()));
    }

    private static int at(int address) {
        return (address - RegisterMap.START) * 2;
    }
}
