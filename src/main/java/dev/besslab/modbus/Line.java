package dev.besslab.modbus;

import com.digitalpetri.modbus.exceptions.ModbusException;

/** The connection to one device: over the network, or straight into its registers. What travels is the same. */
public interface Line extends AutoCloseable {

    byte[] read(int address, int quantity) throws ModbusException;

    void write(int address, byte[] values) throws ModbusException;

    @Override
    default void close() throws ModbusException {}
}
