package dev.besslab.modbus;

import com.digitalpetri.modbus.client.ModbusTcpClient;
import com.digitalpetri.modbus.exceptions.ModbusException;
import com.digitalpetri.modbus.pdu.ReadHoldingRegistersRequest;
import com.digitalpetri.modbus.pdu.WriteMultipleRegistersRequest;
import com.digitalpetri.modbus.tcp.client.NettyTcpClientTransport;
import java.time.Duration;

/** Modbus TCP, as on a real site. */
public final class TcpLine implements Line {

    private static final int UNIT = 1;

    private final ModbusTcpClient client;

    public TcpLine(String host, int port) throws ModbusException {
        client = ModbusTcpClient.create(NettyTcpClientTransport.create(settings -> settings.setHostname(host).setPort(port).setConnectTimeout(Duration.ofSeconds(2))),
                settings -> settings.setRequestTimeout(Duration.ofSeconds(2)));
        try {
            client.connect();
        } catch (ModbusException | RuntimeException e) {
            client.disconnect();
            throw e;
        }
    }

    @Override
    public byte[] read(int address, int quantity) throws ModbusException {
        return client.readHoldingRegisters(UNIT, new ReadHoldingRegistersRequest(address, quantity)).registers();
    }

    @Override
    public void write(int address, byte[] values) throws ModbusException {
        client.writeMultipleRegisters(UNIT, new WriteMultipleRegistersRequest(address, values.length / 2, values));
    }

    @Override
    public void close() throws ModbusException {
        client.disconnect();
    }
}
