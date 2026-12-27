package dev.besslab.ems;

import com.digitalpetri.modbus.client.ModbusTcpClient;
import com.digitalpetri.modbus.exceptions.ModbusException;
import com.digitalpetri.modbus.pdu.ReadHoldingRegistersRequest;
import com.digitalpetri.modbus.pdu.WriteMultipleRegistersRequest;
import com.digitalpetri.modbus.tcp.client.NettyTcpClientTransport;
import dev.besslab.modbus.Codec;
import dev.besslab.plan.RegisterMap;
import dev.besslab.plan.RegisterMap.Register;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Talks to one device. It asks the device itself where its models are and which scale it uses, and believes the answer. */
public final class SunSpecClient implements AutoCloseable {

    private static final int UNIT = 1;
    private static final int MOST_REGISTERS = 125;

    private final RegisterMap map;
    private final ModbusTcpClient client;
    /** Where each model starts on this device. */
    private final Map<Integer, Integer> starts = new HashMap<>();
    /** The scale of the power command, asked once. */
    private Integer powerScale;

    public SunSpecClient(String device, String host, int port) throws ModbusException {
        map = RegisterMap.of(device);
        client = ModbusTcpClient.create(NettyTcpClientTransport.create(settings -> settings.setHostname(host).setPort(port).setConnectTimeout(Duration.ofSeconds(2))),
                settings -> settings.setRequestTimeout(Duration.ofSeconds(2)));
        try {
            client.connect();
            if (ByteBuffer.wrap(registers(RegisterMap.START, 2)).getInt() != 0x53756E53) {
                throw new ModbusException("No SunSpec device at " + host + ":" + port);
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
            client.disconnect();
            throw e;
        }
    }

    /** All values of one model in their own units. A value the device does not have is missing. */
    public Map<String, Double> read(int model) throws ModbusException {
        TreeMap<Integer, Map.Entry<String, Register>> points = new TreeMap<>();
        map.all().entrySet().stream().filter(one -> one.getKey().startsWith(model + ".")).forEach(one -> points.put(one.getValue().address(), one));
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
        client.writeMultipleRegisters(UNIT, new WriteMultipleRegistersRequest(address, bytes.length / 2, bytes));
    }

    private int start(int model) throws ModbusException {
        Integer start = starts.get(model);
        if (start == null) {
            throw new ModbusException("The device has no model " + model);
        }
        return start;
    }

    private byte[] registers(int address, int quantity) throws ModbusException {
        return client.readHoldingRegisters(UNIT, new ReadHoldingRegistersRequest(address, quantity)).registers();
    }

    @Override
    public void close() throws ModbusException {
        client.disconnect();
    }
}
