package dev.besslab.check;

import static org.assertj.core.api.Assertions.assertThat;

import dev.besslab.check.Finding.Kind;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.SiteServer;
import dev.besslab.sim.Battery;
import dev.besslab.sim.SimTools;
import dev.besslab.sim.Site;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@Execution(ExecutionMode.CONCURRENT)
class SignalTestTest {

    @Test
    void aHealthySiteHasNoWrongSignal() throws Exception {
        SignalTest.Result result = run(site(60, 25), 1, server -> {});
        assertThat(result.wrong()).isEmpty();
        assertThat(result.notes()).isEmpty();
        assertThat(result.findings()).hasSize(44);
        assertThat(result.findings().stream().filter(one -> one.kind() == Kind.OK)).hasSize(38);
        assertThat(result.findings().stream().filter(one -> one.kind() == Kind.LATER)).hasSize(6);
    }

    @Test
    void aColdDayIsNotAFault() throws Exception {
        healthy(site(60, 5), 2);
    }

    @Test
    void aHotDayIsNotAFault() throws Exception {
        healthy(site(60, 38), 3);
    }

    @Test
    void aHighButAllowedGridVoltageIsNotAFault() throws Exception {
        Site site = site(60, 25);
        site.gridVolt(415);
        healthy(site, 4);
    }

    @Test
    void slightlyDifferentCellsAreNotAFault() throws Exception {
        healthy(new Site(new Battery(60, 25).withCell(17, 0.97).withCell(120, 0.98), 25), 5);
    }

    @Test
    void eachWrongSignalIsFoundAndNamedAndNoOther() throws Exception {
        SignalTest.Result result = run(site(60, 25), 6, server -> {
            server.makeWrong("P10", amps -> -amps);
            server.announceScale("P06", 0);
            server.makeWrong("B03", amps -> amps + 4);
            server.makeWrong("P05", hertz -> Double.NaN);
            server.makeWrong("B08", celsius -> celsius + 273.15);
            server.makeWrong("M05", volt -> volt * Math.sqrt(3));
            server.makeWrong("P11", same -> same);
        });
        assertThat(kinds(result)).isEqualTo(Map.of("P10", Kind.SIGN, "P06", Kind.SCALE, "B03", Kind.OFFSET, "P05", Kind.MISSING, "B08", Kind.UNIT, "M05", Kind.UNIT));
    }

    @Test
    void aSecondSetOfWrongSignals() throws Exception {
        double[] first = {Double.NaN};
        SignalTest.Result result = run(site(60, 25), 7, server -> {
            server.makeWrong("B01", soc -> first[0] = Double.isNaN(first[0]) ? soc : first[0]);
            server.makeWrong("M06", amps -> amps / 2);
            server.makeWrong("P01", watt -> watt / 1000);
            server.makeWrong("P16", life -> 7);
            server.makeWrong("B11", contactors -> 3);
            server.makeWrong("M08", energy -> energy / 2);
        });
        assertThat(kinds(result)).isEqualTo(Map.of("B01", Kind.FROZEN, "M06", Kind.FACTOR, "P01", Kind.UNIT, "P16", Kind.FROZEN, "B11", Kind.FROZEN, "M08", Kind.FACTOR));
    }

    @Test
    void aMeterMountedTheWrongWayRoundIsWrongInAllItsPowers() throws Exception {
        SignalTest.Result result = run(site(60, 25), 8, server -> {
            for (String id : new String[] {"M01", "M02", "M03", "M04"}) {
                server.makeWrong(id, watt -> -watt);
            }
        });
        assertThat(kinds(result)).isEqualTo(Map.of("M01", Kind.SIGN, "M02", Kind.SIGN, "M03", Kind.SIGN, "M04", Kind.SIGN));
    }

    @Test
    void aWrongScaleOfTheCommandIsSeenInWhatTheSiteReallyDoes() throws Exception {
        SignalTest.Result result = run(site(60, 25), 10, server -> server.announceScale("P13", 2));
        assertThat(result.notes()).isNotEmpty().allMatch(note -> note.endsWith("verifică scara comenzii P13"));
        assertThat(result.findings().stream().filter(one -> one.signal().equals("B01"))).as("at 10 kW the level hardly moves").singleElement()
                .extracting(Finding::kind).isEqualTo(Kind.NOT_TESTED);
    }

    @Test
    void whenTheSiteDoesNotStartTheTestSaysSoInsteadOfFine() throws Exception {
        Site site = site(60, 25);
        site.pressButton();
        SignalTest.Result result = run(site, 9, server -> {});
        assertThat(result.notes()).anyMatch(note -> note.startsWith("Nu am ajuns la"));
        assertThat(result.findings().stream().filter(one -> one.signal().equals("M01"))).singleElement().extracting(Finding::kind).isEqualTo(Kind.NOT_TESTED);
    }

    @Test
    void theTestProgramKnowsNeitherTheAnswersNorTheSimulator() throws IOException {
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/dev/besslab/check"))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                assertThat(Files.readString(file)).as(file.toString()).doesNotContain("answers").doesNotContain("besslab.sim").doesNotContain("besslab.modbus");
            }
        }
    }

    private static Site site(double soc, double ambient) {
        return new Site(new Battery(soc, ambient), ambient);
    }

    private static void healthy(Site site, long seed) throws Exception {
        SignalTest.Result result = run(site, seed, server -> {});
        assertThat(result.wrong()).isEmpty();
        assertThat(result.notes()).isEmpty();
    }

    private static Map<String, Kind> kinds(SignalTest.Result result) {
        Map<String, Kind> kinds = new TreeMap<>();
        result.wrong().forEach(one -> kinds.put(one.signal(), one.kind()));
        return kinds;
    }

    private static SignalTest.Result run(Site site, long seed, Consumer<SiteServer> faults) throws Exception {
        int[] ports = {freePort(), freePort(), freePort()};
        try (SiteServer server = new SiteServer(site, ports[0], ports[1], ports[2], seed)) {
            faults.accept(server);
            try (Ems ems = new Ems("127.0.0.1", ports[0], ports[1], ports[2])) {
                return new SignalTest(ems, new SimTools(site, seed + 100), () -> server.step(1)).run();
            }
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}
