package dev.besslab.page;

import java.util.stream.Stream;
import org.teavm.classlib.ResourceSupplier;
import org.teavm.classlib.ResourceSupplierContext;

/** Tells TeaVM which files go inside the JavaScript. */
public final class WebFiles implements ResourceSupplier {

    @Override
    public String[] supplyResources(ResourceSupplierContext context) {
        return Stream.concat(Stream.of("plant/signals.csv", "answers/defects.csv", "answers/healthy.csv", "answers/key.csv"),
                Stream.of(1, 203, 701, 704, 714, 715, 802, 803).map(model -> "sunspec/model_" + model + ".json")).toArray(String[]::new);
    }
}
