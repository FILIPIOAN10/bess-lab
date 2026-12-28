package dev.besslab.ems;

import com.digitalpetri.modbus.exceptions.ModbusException;
import dev.besslab.modbus.Codec;
import dev.besslab.modbus.Line;
import dev.besslab.modbus.TcpLine;
import dev.besslab.plan.RegisterMap;
import dev.besslab.plan.RegisterMap.Register;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Talks to one device. It asks the device itself where its models are and which scale it uses, and believes the answer. */
public final class SunSpecClient implements AutoCloseable {

    private static final int MOST_REGISTERS = 125;

    private final RegisterMap map;
    private final Line line;
    /** Where each model starts on this device. */
    private final Map<Integer, Integer> starts = new HashMap<>();
    private final Map<Integer, TreeMap<Integer, Map.Entry<String, Register>>> models = new HashMap<>();
    /** The scale of the power command, asked once. */
    private Integer powerScale;

    public SunSpecClient(String device, String host, int port) throws ModbusException {
        this(device, new TcpLine(host, port));
    }

    public SunSpecClient(String device, Line line) throws ModbusException {
        map = RegisterMap.of(device);
        this.line = line;
        try {
            if (ByteBuffer.wrap(registers(RegisterMap.START, 2)).getInt() != 0x53756E53) {
                throw new ModbusException("No SunSpec device here: " + device);
            }
            int at = RegisterMap.START + 2;
            while (true) {
                ByteBuffer head = ByteBuffer.wrap(registers(at, 2));
                int model = head.getShort() & 0xFFFF;
                int length = head.getShort() & 0xFFFF;
                if (model == 0xFFFF) {
                    break;
                }
                starts.put(model, at);
                at += length + 2;
            }
        } catch (ModbusException | RuntimeException e) {
            line.close();
            throw e;
        }
    }

    /** All values of one model in their own units. A value the device does not have is missing. */
    public Map<String, Double> read(int model) throws ModbusException {
        TreeMap<Integer, Map.Entry<String, Register>> points = models.computeIfAbsent(model, this::points);
        int first = points.firstKey();
        int size = points.lastKey() + points.lastEntry().getValue().getValue().size() - first;
        ByteBuffer all = ByteBuffer.allocate(size * 2);
        for (int from = 0; from < size;) {
            int to = Math.min(size, from + MOST_REGISTERS);
            if (to < size) {
                to = points.floorKey(first + to) - first; // never cut a value in two
            }
            all.put(registers(start(model) + from, to - from));
            from = to;
        }
        Map<String, Double> values = new HashMap<>();
        for (var one : points.values()) {
            Register register = one.getValue();
            if (register.type().equals("string") || register.type().equals("pad")) {
                continue;
            }
            double raw = Codec.read(register, all.array(), (register.address() - first) * 2);
            double scale = register.scaleAt() == null ? 0 : all.getShort((register.scaleAt() - first) * 2);
            if (!Double.isNaN(raw)) {
                values.put(one.getKey(), raw * Math.pow(10, scale));
            }
        }
        return values;
    }

    /** Everything in one model, in the order of the addresses. */
    private TreeMap<Integer, Map.Entry<String, Register>> points(int model) {
        TreeMap<Integer, Map.Entry<String, Register>> points = new TreeMap<>();
        map.all().entrySet().stream().filter(one -> one.getKey().startsWith(model + ".")).forEach(one -> points.put(one.getValue().address(), one));
        return points;
    }

    /** Writes one whole number, without a scale: a choice or a sign of life. */
    public void write(int model, String point, long value) throws ModbusException {
        Register register = map.get(model, point);
        byte[] bytes = new byte[register.size() * 2];
        Codec.write(register, value, bytes, 0);
        send(model, register, bytes);
    }

    /** Switch, unit and power in one message, so that the inverter never sees only half of it. */
    public void writePower(double watt) throws ModbusException {
        if (powerScale == null) {
            Register scaleRegister = map.get(704, map.nameAt(map.get(704, "WSet").scaleAt()).substring(4));
            powerScale = (int) Codec.read(scaleRegister, registers(start(704) + scaleRegister.address() - map.get(704, "ID").address(), 1), 0);
        }
        List<Register> three = List.of(map.get(704, "WSetEna"), map.get(704, "WSetMod"), map.get(704, "WSet"));
        long[] values = {1, 1, Math.round(watt / Math.pow(10, powerScale))};
        byte[] bytes = new byte[8];
        for (int i = 0; i < 3; i++) {
            Codec.write(three.get(i), values[i], bytes, (three.get(i).address() - three.get(0).address()) * 2);
        }
        send(704, three.get(0), bytes);
    }

    private void send(int model, Register first, byte[] bytes) throws ModbusException {
        int address = start(model) + first.address() - map.get(model, "ID").address();
        line.write(address, bytes);
    }

    private int start(int model) throws ModbusException {
        Integer start = starts.get(model);
        if (start == null) {
            throw new ModbusException("The device has no model " + model);
        }
        return start;
    }

    private byte[] registers(int address, int quantity) throws ModbusException {
        return line.read(address, quantity);
    }

    @Override
    public void close() throws ModbusException {
        line.close();
    }
}
