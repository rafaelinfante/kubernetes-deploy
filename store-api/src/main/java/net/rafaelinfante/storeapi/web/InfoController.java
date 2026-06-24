package net.rafaelinfante.storeapi.web;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import net.rafaelinfante.storeapi.config.StoreProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The window into a running pod. Hitting this across replicas shows the Service load-balancing
 * (the instance changes), a rollout (the version changes), and that ConfigMap/Secret values landed
 * (region/greeting from config, secretConfigured derived from the Secret without leaking it).
 */
@RestController
class InfoController {

    private final StoreProperties props;
    private final Environment env;
    private final ObjectProvider<BuildProperties> buildProperties;

    InfoController(StoreProperties props, Environment env, ObjectProvider<BuildProperties> buildProperties) {
        this.props = props;
        this.env = env;
        this.buildProperties = buildProperties;
    }

    @GetMapping("/api/info")
    Map<String, Object> info() {
        BuildProperties build = buildProperties.getIfAvailable();
        return Map.of(
                "app", build != null ? build.getName() : "store-api",
                "version", build != null ? build.getVersion() : "dev",
                "instance", instance(),
                "greeting", props.greeting(),
                "region", props.region(),
                "reportsEnabled", props.features().reportsEnabled(),
                "secretConfigured", !"unset".equals(props.apiToken()),
                "activeProfiles", List.of(env.getActiveProfiles()),
                "timestamp", Instant.now().toString());
    }

    /** Kubernetes injects POD_NAME via the downward API; fall back to the OS hostname off-cluster. */
    private String instance() {
        String pod = env.getProperty("POD_NAME");
        if (pod != null && !pod.isBlank()) {
            return pod;
        }
        String hostname = System.getenv("HOSTNAME");
        return hostname != null ? hostname : "local";
    }
}
