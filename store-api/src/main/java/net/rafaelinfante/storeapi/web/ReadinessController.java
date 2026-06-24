package net.rafaelinfante.storeapi.web;

import java.util.Map;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Flips the app's readiness so you can watch a probe failure remove the pod from the Service's
 * endpoints (traffic stops) while the container stays alive (liveness still passes, so no restart).
 * Unauthenticated on purpose — this is a demo workload; in a real service it would sit behind auth.
 */
@RestController
class ReadinessController {

    private final ApplicationEventPublisher events;

    ReadinessController(ApplicationEventPublisher events) {
        this.events = events;
    }

    @PostMapping("/api/admin/readiness/{state}")
    Map<String, String> setReadiness(@PathVariable String state) {
        ReadinessState target = switch (state.toLowerCase()) {
            case "up", "accepting" -> ReadinessState.ACCEPTING_TRAFFIC;
            case "down", "refusing" -> ReadinessState.REFUSING_TRAFFIC;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "state must be up or down");
        };
        AvailabilityChangeEvent.publish(events, this, target);
        return Map.of("readiness", target.name());
    }
}
