package dev.besslab.modbus;

import com.digitalpetri.modbus.ExceptionCode;
import com.digitalpetri.modbus.FunctionCode;
import com.digitalpetri.modbus.exceptions.ModbusResponseException;
import java.util.Map;
import java.util.function.Consumer;

/** What one device answers, whoever asks and over whatever connection. */
final class Device implements Line {

    private static final int MOST_REGISTERS = 125;

    private final RegisterBank bank;
    private final Consumer<Map<String, Double>> command;

    /** @param command gets the written values by name; it refuses with IllegalArgumentException (wrong value) or IllegalStateException (not now) */
    Device(RegisterBank bank, Consumer<Map<String, Double>> command) {
        this.bank = bank;
        this.command = command;
    }

    @Override
    public byte[] read(int address, int quantity) throws ModbusResponseException {
        check(quantity >= 1 && quantity <= MOST_REGISTERS, FunctionCode.READ_HOLDING_REGISTERS, ExceptionCode.ILLEGAL_DATA_VALUE);
        byte[] bytes = bank.read(address, quantity);
        check(bytes != null, FunctionCode.READ_HOLDING_REGISTERS, ExceptionCode.ILLEGAL_DATA_ADDRESS);
        return bytes;
    }

    @Override
    public void write(int address, byte[] values) throws ModbusResponseException {
        write(FunctionCode.WRITE_MULTIPLE_REGISTERS, address, values);
    }

    void write(FunctionCode function, int address, byte[] values) throws ModbusResponseException {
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

    static void check(boolean fine, FunctionCode function, ExceptionCode otherwise) throws ModbusResponseException {
        if (!fine) {
            throw new ModbusResponseException(function, otherwise);
        }
    }

    @Override
    public void close() {}
}
