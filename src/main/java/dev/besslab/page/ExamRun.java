package dev.besslab.page;

import dev.besslab.score.Exam;
import dev.besslab.score.HiddenCase;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The exam as the page sees it. What was hidden is told only when every case has an answer. */
final class ExamRun {

    private final List<HiddenCase> cases;
    private final String[] at;
    private List<Exam.Done> done;
    private String failure;

    ExamRun(List<HiddenCase> cases) {
        this.cases = cases;
        at = new String[cases.size()];
        Arrays.fill(at, "WAITING");
    }

    void start() {
        Thread.ofPlatform().daemon().name("exam").start(() -> {
            try {
                List<Exam.Done> all = Exam.run(cases, this::progress);
                synchronized (this) {
                    done = all;
                }
            } catch (Exception e) {
                synchronized (this) {
                    failure = "Examenul s-a oprit: " + e.getClass().getSimpleName();
                }
            }
        });
    }

    private synchronized void progress(int index, boolean ready) {
        at[index] = ready ? "READY" : "WORKING";
    }

    synchronized boolean finished() {
        return done != null || failure != null;
    }

    synchronized Map<String, Object> state(Map<String, Choice> choices) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (int i = 0; i < at.length; i++) {
            Map<String, Object> one = new LinkedHashMap<>(Map.of("at", at[i]));
            if (done != null) {
                Exam.Done answer = done.get(i);
                one.putAll(Map.of("id", answer.secret().id(), "name", choices.get(answer.secret().id()).name(), "mark", answer.marked().mark().name(), "problems", Run.problems(answer.problems())));
            }
            list.add(one);
        }
        Map<String, Object> state = new LinkedHashMap<>(Map.of("cases", list, "finished", finished()));
        if (failure != null) {
            state.put("failure", failure);
        }
        return state;
    }
}
