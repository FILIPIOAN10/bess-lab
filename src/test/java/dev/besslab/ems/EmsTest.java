package dev.besslab.ems;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.digitalpetri.modbus.exceptions.ModbusResponseException;
import dev.besslab.modbus.SiteServer;
import dev.besslab.plan.Signal;
import dev.besslab.sim.Battery;
import dev.besslab.sim.Bms;
import dev.besslab.sim.Inverter;
import dev.besslab.sim.Site;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The whole way over real Modbus TCP connections on this computer; only the time is simulated. */
class EmsTest {

    private final Site site = new Site(new Battery(60, 25), 25);
    private int[] ports;
    private SiteServer server;
    private Ems ems;

    @BeforeEach
    void open() throws Exception {
        ports = freePorts();
        server = new SiteServer(site, ports[0], ports[1], ports[2], 1);
        ems = new Ems("127.0.0.1", ports[0], ports[1], ports[2]);
    }

    @AfterEach
    void close() throws Exception {
        ems.close();
        server.close();
    }

    @Test
    void theBatteryComesFirstThenTheInverterThenThePower() {
        ems.power(50);
        List<String> order = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            pass(1);
            String now = site.cabinet().bms().state() + " " + site.inverter().state();
            if (order.isEmpty() || !order.getLast().equals(now)) {
                order.add(now);
            }
        }
        assertThat(order).containsExactly("INITIALIZING OFF", "CONNECTED STARTING", "CONNECTED RUNNING");
        assertThat(site.cabinet().gridKw()).isEqualTo(50);
        assertThat(ems.problem()).isEmpty();
    }

    @Test
    void thePowerChangesInARampAndGoesThroughZero() {
        running(50);
        ems.power(-50);
        double before = 50;
        for (int i = 0; i < 8; i++) {
            pass(1);
            double now = site.cabinet().gridKw();
            assertThat(before - now).isBetween(0.0, Inverter.KW_PER_SECOND);
            before = now;
        }
        assertThat(before).isEqualTo(-50);
        assertThat(ems.value("P01")).as("charging is minus, at the inverter").isCloseTo(-50_000, within(1000.0));
        assertThat(ems.value("B03")).as("and at the battery").isNegative();
    }

    @Test
    void allSignalsArriveWithTheRightValue() {
        running(80);
        assertThat(Signal.all().stream().map(Signal::id).filter(id -> Double.isNaN(ems.value(id)))).as("missing").isEmpty();
        assertThat(ems.value("B01")).isCloseTo(site.cabinet().battery().soc(), within(1.0));
        assertThat(ems.value("B02")).isCloseTo(site.cabinet().battery().volt(), within(Signal.byId("B02").tolerance()));
        assertThat(ems.value("B03")).isCloseTo(site.cabinet().battery().amps(), within(Signal.byId("B03").tolerance()));
        assertThat(ems.value("B05")).isCloseTo(site.cabinet().battery().cellVoltMin(), within(0.01));
        assertThat(ems.value("P01")).isCloseTo(80_000, within(1000.0));
        assertThat(ems.value("P03")).as("three phases of 80 kW at 400 V").isCloseTo(3 * 80_000 / (Math.sqrt(3) * 400), within(5.0));
        assertThat(ems.value("M01")).as("1 kW is used inside").isCloseTo(79_000, within(1000.0));
        assertThat(ems.value("B11")).as("K1 and K2 closed, K3 open").isEqualTo(3);
    }

    @Test
    void theWayBackEndsWithoutCurrentAndWithOpenContactors() {
        running(100);
        ems.rest();
        pass(20);
        assertThat(site.inverter().state()).isEqualTo(Inverter.State.OFF);
        assertThat(site.cabinet().bms().state()).isEqualTo(Bms.State.DISCONNECTED);
        assertThat(ems.problem()).isEmpty();
    }

    @Test
    void whenTheEmsFallsSilentTheInverterGoesToZeroByItself() {
        running(100);
        for (int i = 0; i < Inverter.SILENCE_SECONDS - 1; i++) {
            server.step(1);
        }
        assertThat(site.cabinet().gridKw()).as("not at once").isEqualTo(100);
        for (int i = 0; i < 8; i++) {
            server.step(1);
        }
        assertThat(site.cabinet().gridKw()).isZero();
    }

    @Test
    void theRedButtonStopsEverythingAndNothingStartsByItself() throws Exception {
        running(100);
        site.pressButton();
        pass(1);
        assertThat(site.cabinet().gridKw()).isZero();
        assertThat(site.cabinet().bms().closed()).isFalse();
        assertThat(ems.problem()).startsWith("Alarmă");

        site.releaseButton();
        ems.resetAlarms();
        pass(20);
        assertThat(site.cabinet().bms().state()).as("the reset alone starts nothing").isEqualTo(Bms.State.DISCONNECTED);
        ems.power(30);
        pass(25);
        assertThat(site.cabinet().gridKw()).isEqualTo(30);
    }

    @Test
    void theInverterRefusesWhatItCannotDo() throws Exception {
        running(20);
        try (SunSpecClient pcs = new SunSpecClient("PCS", "127.0.0.1", ports[1]); SunSpecClient bms = new SunSpecClient("BMS", "127.0.0.1", ports[0])) {
            refused(3, () -> pcs.writePower(150_000, 1));
            refused(3, () -> pcs.write(715, "OpCtl", 7));
            refused(2, () -> pcs.write(701, "W", 5));
            refused(6, () -> bms.write(802, "SetOp", 2));
        }
        pass(3);
        assertThat(site.cabinet().gridKw()).as("a refused command changes nothing").isEqualTo(20);
    }

    @Test
    void theInverterDoesNotStartWithoutBattery() throws Exception {
        try (SunSpecClient pcs = new SunSpecClient("PCS", "127.0.0.1", ports[1])) {
            refused(6, () -> pcs.write(715, "OpCtl", 1));
        }
    }

    @Test
    void whenTheDevicesAreGoneTheEmsSaysSo() throws Exception {
        running(20);
        server.close();
        ems.tick();
        assertThat(ems.problem()).startsWith("Nu mai răspunde");
        assertThat(ems.value("B01")).as("no old value is shown as if it were new").isNaN();
    }

    @Test
    void atTheLimitTheBatteryStopsThePowerButNotTheConnection() {
        Site nearlyEmpty = new Site(new Battery(5.2, 25), 25);
        try (SiteServer other = new SiteServer(nearlyEmpty, freePort(), freePort(), freePort(), 1)) {
            nearlyEmpty.connect();
            for (int i = 0; i < 6; i++) {
                other.step(1);
            }
            nearlyEmpty.start();
            nearlyEmpty.inverter().setpoint(100);
            nearlyEmpty.inverter().enable(true);
            for (int i = 0; i < 60; i++) {
                nearlyEmpty.inverter().signOfLife();
                other.step(1);
            }
            assertThat(nearlyEmpty.cabinet().gridKw()).isZero();
            assertThat(nearlyEmpty.cabinet().bms().closed()).isTrue();
            assertThat(nearlyEmpty.cabinet().bms().empty()).isTrue();
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    private void running(double kw) {
        ems.power(kw);
        pass(30);
        assertThat(site.cabinet().gridKw()).isEqualTo(kw);
    }

    private void pass(int seconds) {
        for (int i = 0; i < seconds; i++) {
            server.step(1);
            ems.tick();
        }
    }

    private static void refused(int code, org.assertj.core.api.ThrowableAssert.ThrowingCallable command) {
        assertThatThrownBy(command).isInstanceOfSatisfying(ModbusResponseException.class, e -> assertThat(e.getExceptionCode()).isEqualTo(code));
    }

    private static int[] freePorts() throws Exception {
        return new int[] {freePort(), freePort(), freePort()};
    }

    private static int freePort() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
