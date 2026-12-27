package dev.besslab.modbus;

import com.digitalpetri.modbus.ExceptionCode;
import com.digitalpetri.modbus.FunctionCode;
import com.digitalpetri.modbus.exceptions.ModbusResponseException;
import com.digitalpetri.modbus.pdu.ReadHoldingRegistersRequest;
import com.digitalpetri.modbus.pdu.ReadHoldingRegistersResponse;
import com.digitalpetri.modbus.pdu.WriteMultipleRegistersRequest;
import com.digitalpetri.modbus.pdu.WriteMultipleRegistersResponse;
import com.digitalpetri.modbus.pdu.WriteSingleRegisterRequest;
import com.digitalpetri.modbus.pdu.WriteSingleRegisterResponse;
import com.digitalpetri.modbus.server.ModbusRequestContext;
import com.digitalpetri.modbus.server.ModbusServices;
import com.digitalpetri.modbus.server.ModbusTcpServer;
import com.digitalpetri.modbus.tcp.server.NettyTcpServerTransport;
import java.util.Map;
import java.util.function.Consumer;

/**
 * One device that answers over Modbus TCP. Modbus has no password: who can reach the port can give commands. So it listens
 * only on this computer.
 */
final class Device implements ModbusServices, AutoCloseable {

    private static final int UNIT = 1;
    private static final int MOST_REGISTERS = 125;

    private final RegisterBank bank;
    private final Consumer<Map<String, Double>> command;
    private final ModbusTcpServer server;

    /** @param command gets the written values by name; it refuses with IllegalArgumentException (wrong value) or IllegalStateException (not now) */
    Device(RegisterBank bank, int port, Consumer<Map<String, Double>> command) throws Exception {
        this.bank = bank;
        this.command = command;
        server = ModbusTcpServer.create(NettyTcpServerTransport.create(settings -> settings.setBindAddress("127.0.0.1").setPort(port)), this);
        server.start();
    }

    @Override
    public ReadHoldingRegistersResponse readHoldingRegisters(ModbusRequestContext context, int unit, ReadHoldingRegistersRequest request) throws ModbusResponseException {
        check(unit == UNIT, FunctionCode.READ_HOLDING_REGISTERS, ExceptionCode.GATEWAY_TARGET_DEVICE_FAILED_TO_RESPONSE);
        check(request.quantity() >= 1 && request.quantity() <= MOST_REGISTERS, FunctionCode.READ_HOLDING_REGISTERS, ExceptionCode.ILLEGAL_DATA_VALUE);
        byte[] bytes = bank.read(request.address(), request.quantity());
        check(bytes != null, FunctionCode.READ_HOLDING_REGISTERS, ExceptionCode.ILLEGAL_DATA_ADDRESS);
        return new ReadHoldingRegistersResponse(bytes);
    }

    @Override
    public WriteSingleRegisterResponse writeSingleRegister(ModbusRequestContext context, int unit, WriteSingleRegisterRequest request) throws ModbusResponseException {
        write(unit, FunctionCode.WRITE_SINGLE_REGISTER, request.address(), request.value());
        return new WriteSingleRegisterResponse(request.address(), request.value());
    }

    @Override
    public WriteMultipleRegistersResponse writeMultipleRegisters(ModbusRequestContext context, int unit, WriteMultipleRegistersRequest request)
            throws ModbusResponseException {
        write(unit, FunctionCode.WRITE_MULTIPLE_REGISTERS, request.address(), request.values());
        return new WriteMultipleRegistersResponse(request.address(), request.quantity());
    }

    private void write(int unit, FunctionCode function, int address, byte[] values) throws ModbusResponseException {
        check(unit == UNIT, function, ExceptionCode.GATEWAY_TARGET_DEVICE_FAILED_TO_RESPONSE);
        Map<String, Double> wishes = bank.wishes(address, values);
        check(wishes != null, function, ExceptionCode.ILLEGAL_DATA_ADDRESS);
        try {
            command.accept(wishes);
        } catch (IllegalArgumentException e) {
            throw new ModbusResponseException(function, ExceptionCode.ILLEGAL_DATA_VALUE);
        } catch (IllegalStateException e) {
            throw new ModbusResponseException(function, ExceptionCode.SLAVE_DEVICE_BUSY);
        }
    }

    private static void check(boolean fine, FunctionCode function, ExceptionCode otherwise) throws ModbusResponseException {
        if (!fine) {
            throw new ModbusResponseException(function, otherwise);
        }
    }

    @Override
    public void close() throws Exception {
        server.stop();
    }
}
