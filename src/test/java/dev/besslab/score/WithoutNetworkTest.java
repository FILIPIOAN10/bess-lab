package dev.besslab.score;

import static org.assertj.core.api.Assertions.assertThat;

import dev.besslab.score.Marker.Mark;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The web page has no network. It must come to exactly the same report as Modbus TCP. */
class WithoutNetworkTest {

    @ParameterizedTest
    @ValueSource(strings = {"S00", "D02", "D09"})
    void theReportIsTheSameAsOverTheNetwork(String id) throws Exception {
        HiddenCase one = new HiddenCase(id, Double.NaN, 7);
        assertThat(one.examineWithoutNetwork(site -> { }, what -> { }).toString()).isEqualTo(one.examine().toString());
    }

    @Test
    void theWholeExamGivesTheSameScore() throws Exception {
        Map<String, Mark> marks = new ConcurrentHashMap<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            Exam.cases().forEach(one -> pool.submit(() -> marks.put(one.id(), Marker.mark(one.id(), one.examineWithoutNetwork(site -> { }, what -> { }).problems()).mark())));
        }
        assertThat(marks).hasSize(16).allSatisfy((id, mark) -> assertThat(mark).isEqualTo(id.startsWith("D") ? Mark.FOUND : Mark.CLEAN));
    }
}
