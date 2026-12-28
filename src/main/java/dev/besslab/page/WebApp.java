package dev.besslab.page;

import dev.besslab.check.Commissioning;
import dev.besslab.ems.Ems;
import dev.besslab.modbus.SiteServer;
import dev.besslab.plan.Json;
import dev.besslab.score.Exam;
import dev.besslab.score.HiddenCase;
import dev.besslab.score.Marker;
import dev.besslab.sim.Site;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The same simulator and the same test program, translated to JavaScript by TeaVM. It lives in a worker of the browser: it
 * hears [what, value] and answers with JSON. A new start gets a new worker, so nothing has to be stopped here.
 */
public final class WebApp {

    private static final int MILLIS_BETWEEN_NEWS = 50;

    private static final Map<String, Choice> CHOICES = Choice.all();
    private static final Random RANDOM = new Random();
    private static Run run;
    private static Drive drive;
    private static long told;

    private WebApp() {}

    public static void main(String[] args) {
        listen(WebApp::hear);
    }

    private static void hear(String what, String value) {
        switch (what) {
            case "alegeri" -> tell(Json.write(CHOICES));
            case "proba" -> examine(Choice.hidden(value, CHOICES, RANDOM));
            case "arata-proba" -> {
                run.reveal();
                tell(Json.write(run.state(CHOICES)));
            }
            case "raport" -> tell(Json.write(Report.html(run.report(), value)));
            case "condu" -> drive(Choice.hidden(value, CHOICES, RANDOM));
            case "examen" -> exam(Integer.parseInt(value));
            default -> drive.order(what, value);
        }
    }

    private static void examine(HiddenCase secret) {
        run = new Run(secret);
        run.work((watch, progress) -> secret.examineWithoutNetwork(site -> {
            watch.accept(site);
            if (System.currentTimeMillis() - told > MILLIS_BETWEEN_NEWS) {
                told = System.currentTimeMillis();
                tell(Json.write(run.state(CHOICES)));
            }
        }, progress));
        tell(Json.write(run.state(CHOICES)));
    }

    private static void drive(HiddenCase secret) {
        drive = new Drive(secret);
        try {
            Site site = secret.site();
            SiteServer server = new SiteServer(site, secret.seed());
            secret.hide(site, server);
            pass(site, server, new Ems(server));
        } catch (Exception e) {
            failed(e);
        }
    }

    private static void pass(Site site, SiteServer server, Ems ems) {
        try {
            long began = System.currentTimeMillis();
            drive.pass(site, server, ems);
            tell(Json.write(drive.state(CHOICES)));
            later(() -> pass(site, server, ems), (int) Math.max(1, Drive.PAUSE_MILLIS - (System.currentTimeMillis() - began)));
        } catch (Exception e) {
            failed(e);
        }
    }

    /** One case of the exam. The page shows the answer only when it has all of them. */
    private static void exam(int index) {
        HiddenCase one = Exam.cases().get(index);
        try {
            List<Commissioning.Problem> problems = one.examineWithoutNetwork(site -> { }, what -> { }).problems();
            tell(Json.write(Map.of("index", index, "id", one.id(), "name", CHOICES.get(one.id()).name(), "mark", Marker.mark(one.id(), problems).mark().name(), "problems", Run.problems(problems))));
        } catch (Exception e) {
            failed(e);
        }
    }

    private static void failed(Exception e) {
        tell(Json.write(Map.of("failure", "Simularea s-a oprit: " + e.getClass().getSimpleName())));
    }

    @JSFunctor
    interface Heard extends JSObject {
        void on(String what, String value);
    }

    @JSFunctor
    interface Task extends JSObject {
        void run();
    }

    @JSBody(params = "heard", script = "self.onmessage = function(event) { heard(event.data[0], String(event.data[1])); };")
    private static native void listen(Heard heard);

    @JSBody(params = "text", script = "self.postMessage(text);")
    private static native void tell(String text);

    @JSBody(params = {"task", "millis"}, script = "setTimeout(task, millis);")
    private static native void later(Task task, int millis);
}
