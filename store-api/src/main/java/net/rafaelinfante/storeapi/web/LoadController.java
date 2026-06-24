package net.rafaelinfante.storeapi.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Burns CPU for a bounded window so a load generator can push the pods past their HPA target and you
 * can watch the autoscaler add replicas. Kept deliberately simple — the sink stops the JIT from
 * optimising the loop away.
 */
@RestController
class LoadController {

    private static final long MAX_MILLIS = 10_000;

    @GetMapping("/api/load")
    Map<String, Object> load(@RequestParam(defaultValue = "200") long millis) {
        long budget = Math.clamp(millis, 1, MAX_MILLIS);
        long deadline = System.nanoTime() + budget * 1_000_000;
        long iterations = 0;
        double sink = 0;
        while (System.nanoTime() < deadline) {
            sink += Math.sqrt(iterations * 7919.0 + 1);
            iterations++;
        }
        return Map.of(
                "requestedMillis", millis,
                "appliedMillis", budget,
                "iterations", iterations,
                "checksum", Double.hashCode(sink));
    }
}
