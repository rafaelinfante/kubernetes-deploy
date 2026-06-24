package net.rafaelinfante.storeapi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Deploy-time config: greeting and region come from a ConfigMap, the API token from a Secret.
 * Keeping it in one typed object makes the 12-factor wiring visible in the Helm chart and trivial
 * to assert in {@code /api/info}. Defaults live in application.yaml.
 */
@ConfigurationProperties(prefix = "store")
public record StoreProperties(String greeting, String region, Features features, String apiToken) {

    public record Features(boolean reportsEnabled) {}
}
