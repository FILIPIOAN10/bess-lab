package dev.besslab.modbus;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;

/** Free ports for sites that run at the same time: none is given out twice. */
public final class Ports {

    private static int next = 21_000; // below the ports that the system gives to clients

    private Ports() {}

    public static synchronized int free() {
        while (true) {
            int port = next++;
            try (ServerSocket socket = new ServerSocket(port, 1, InetAddress.getLoopbackAddress())) {
                return socket.getLocalPort();
            } catch (IOException taken) {
                // the next one
            }
        }
    }
}
