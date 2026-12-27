package dev.besslab.score;

import static org.assertj.core.api.Assertions.assertThat;

import dev.besslab.check.Commissioning.Problem;
import dev.besslab.plan.Table;
import dev.besslab.score.Marker.Mark;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.CONCURRENT)
class MarkerTest {

    @Test
    void theKeyHasEveryFault() {
        assertThat(Table.read("answers/key.csv").stream().map(row -> row.get("id"))).containsExactlyElementsOf(
                Table.read("answers/defects.csv").stream().map(row -> row.get("id")).toList());
    }

    @Test
    void onlyTheRightPlaceWithTheRightKindCounts() {
        assertThat(mark("D01", new Problem("M01", "SIGN", ""))).isEqualTo(Mark.FOUND);
        assertThat(mark("D01", new Problem("M01", "VALUE", ""))).as("seen, but the cause is wrong").isEqualTo(Mark.WRONG_PLACE);
        assertThat(mark("D10", new Problem("T14", "", ""))).isEqualTo(Mark.WRONG_PLACE);
        assertThat(mark("D10")).isEqualTo(Mark.MISSED);
    }

    @Test
    void aProblemThatTheFaultDoesNotExplainIsExtra() {
        Problem right = new Problem("M01", "SIGN", "");
        Problem follows = new Problem("M02", "SIGN", "");
        Problem invented = new Problem("T14", "", "");
        assertThat(Marker.mark("D01", List.of(right, follows, invented)).extra()).containsExactly(invented);
    }

    @Test
    void anyProblemOnAHealthySiteIsAFalseAlarm() {
        assertThat(mark("S02")).isEqualTo(Mark.CLEAN);
        assertThat(mark("S02", new Problem("T14", "", ""))).isEqualTo(Mark.FALSE_ALARM);
    }

    @ParameterizedTest
    @ValueSource(strings = {"D01", "D03", "D04", "D05"})
    void aHiddenFaultInTheSignalsIsFoundInTheWholeCommissioning(String id) throws Exception {
        Marker.Marked marked = Marker.mark(id, new HiddenCase(id, Double.NaN, 7).examine().problems());
        assertThat(marked.mark()).isEqualTo(Mark.FOUND);
        assertThat(marked.extra()).isEmpty();
    }

    private static Mark mark(String id, Problem... problems) {
        return Marker.mark(id, List.of(problems)).mark();
    }
}
