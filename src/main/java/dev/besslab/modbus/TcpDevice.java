package dev.besslab.modbus;

import static dev.besslab.modbus.Device.check;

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

/**
 * One device that answers over Modbus TCP. Modbus has no password: who can reach the port can give commands. So it listens
 * only on this computer.
 */
final class TcpDevice implements ModbusServices, AutoCloseable {

    private static final int UNIT = 1;

    private final Device device;
    private final ModbusTcpServer server;

    TcpDevice(Device device, int port) throws Exception {
        this.device = device;
        server = ModbusTcpServer.create(NettyTcpServerTransport.create(settings -> settings.setBindAddress("127.0.0.1").setPort(port)), this);
        server.start();
    }

    @Override
    public ReadHoldingRegistersResponse readHoldingRegisters(ModbusRequestContext context, int unit, ReadHoldingRegistersRequest request) throws ModbusResponseException {
        check(unit == UNIT, FunctionCode.READ_HOLDING_REGISTERS, ExceptionCode.GATEWAY_TARGET_DEVICE_FAILED_TO_RESPONSE);
        return new ReadHoldingRegistersResponse(device.read(request.address(), request.quantity()));
    }

    @Override
    public WriteSingleRegisterResponse writeSingleRegister(ModbusRequestContext context, int unit, WriteSingleRegisterRequest request) throws ModbusResponseException {
        check(unit == UNIT, FunctionCode.WRITE_SINGLE_REGISTER, ExceptionCode.GATEWAY_TARGET_DEVICE_FAILED_TO_RESPONSE);
        device.write(FunctionCode.WRITE_SINGLE_REGISTER, request.address(), request.value());
        return new WriteSingleRegisterResponse(request.address(), request.value());
    }

    @Override
    public WriteMultipleRegistersResponse writeMultipleRegisters(ModbusRequestContext context, int unit, WriteMultipleRegistersRequest request)
            throws ModbusResponseException {
        check(unit == UNIT, FunctionCode.WRITE_MULTIPLE_REGISTERS, ExceptionCode.GATEWAY_TARGET_DEVICE_FAILED_TO_RESPONSE);
        device.write(request.address(), request.values());
        return new WriteMultipleRegistersResponse(request.address(), request.quantity());
    }

    @Override
    public void close() throws Exception {
        server.stop();
    }
}
