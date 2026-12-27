package dev.besslab.check;

import static org.assertj.core.api.Assertions.assertThat;

import dev.besslab.check.Finding.Kind;
import dev.besslab.check.Judge.Pair;
import java.util.Arrays;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

/** Watts at rest, into the grid and out of it, with a tolerance of 1000 W. */
class JudgeTest {

    private static final double[] WATTS = {0, 100_000, 100_000, -100_000};

    @Test
    void aSmallDifferenceIsFine() {
        assertThat(kind(watt -> watt + 900)).isEqualTo(Kind.OK);
        assertThat(kind(watt -> watt - 900)).isEqualTo(Kind.OK);
    }

    @Test
    void eachMistakeHasItsName() {
        assertThat(kind(watt -> -watt)).isEqualTo(Kind.SIGN);
        assertThat(kind(watt -> watt * 10)).isEqualTo(Kind.SCALE);
        assertThat(kind(watt -> watt / 100)).isEqualTo(Kind.SCALE);
        assertThat(kind(watt -> watt / 1000)).isEqualTo(Kind.UNIT);
        assertThat(kind(watt -> watt / 2)).isEqualTo(Kind.FACTOR);
        assertThat(kind(watt -> watt + 4000)).isEqualTo(Kind.OFFSET);
        assertThat(kind(watt -> 100_000)).isEqualTo(Kind.FROZEN);
        assertThat(kind(watt -> 0)).isEqualTo(Kind.FROZEN);
        assertThat(kind(watt -> Double.NaN)).isEqualTo(Kind.MISSING);
        assertThat(kind(Math::abs)).as("right in one direction only").isEqualTo(Kind.VALUE);
    }

    @Test
    void signAndScaleTogetherAreBothSaid() {
        assertThat(judge(1000, WATTS, watt -> watt * -10).text()).contains("de 10 ori prea mult").contains("semn invers");
    }

    @Test
    void celsiusAndKelvinAreToldApart() {
        assertThat(judge(1, new double[] {30, 45, 45, 45}, celsius -> celsius + 273.15).kind()).isEqualTo(Kind.UNIT);
    }

    @Test
    void aValueThatHardlyMovedGetsNoFalseExplanation() {
        assertThat(judge(2, new double[] {400, 400, 401, 400}, volt -> volt - 20).kind()).as("offset or factor: nobody can know").isEqualTo(Kind.VALUE);
        assertThat(judge(1, new double[] {231, 231, 231, 231}, volt -> volt * Math.sqrt(3)).kind()).isEqualTo(Kind.UNIT);
    }

    private static Kind kind(DoubleUnaryOperator device) {
        return judge(1000, WATTS, device).kind();
    }

    private static Finding judge(double tolerance, double[] measured, DoubleUnaryOperator device) {
        return Judge.judge("X", tolerance, Arrays.stream(measured).mapToObj(value -> new Pair(value, device.applyAsDouble(value))).toList());
    }
}
