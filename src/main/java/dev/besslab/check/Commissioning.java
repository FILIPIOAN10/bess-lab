package dev.besslab.check;

import dev.besslab.ems.Ems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Everything one after the other, as on the site: first the signals, then the functions. The result is a list of problems. */
public final class Commissioning {

    /** @param where the signal or the test, for example M01 or T13; {@code kind} is what is wrong with a signal, else empty */
    public record Problem(String where, String kind, String text) {}

    public record Report(SignalTest.Result signals, List<Check> checks) {

        public List<Problem> problems() {
            List<Problem> problems = new ArrayList<>();
            signals.wrong().forEach(one -> problems.add(new Problem(one.signal(), one.kind().name(), one.kind().romanian + ", " + one.text())));
            checks.stream().filter(one -> one.status() == Check.Status.FAILED)
                    .forEach(one -> problems.add(new Problem(one.id(), "", one.name() + ": " + one.measured() + "; verifică " + one.lookAt())));
            return problems;
        }
    }

    private Commissioning() {}

    /** @param progress hears what is being done now */
    public static Report run(Ems ems, Tools tools, Hands hands, Runnable oneSecond, Consumer<String> progress) {
        SignalTest.Result signals = new SignalTest(ems, tools, oneSecond, progress).run();
        return new Report(signals, new FunctionTest(ems, tools, hands, oneSecond, progress).run());
    }
}
