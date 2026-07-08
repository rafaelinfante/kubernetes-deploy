# syntax=docker/dockerfile:1

# Build stage: compile, then unpack the layered jar so dependencies (which rarely change) land in
# a separate image layer from application code (which changes often) for fast incremental rebuilds.
FROM eclipse-temurin:24.0.2_12-jdk-noble AS builder
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -DskipTests package
RUN java -Djarmode=tools -jar target/store-api-*.jar extract --layers --destination extracted \
    && mv extracted/application/*.jar extracted/application/application.jar

# Runtime stage: JRE only, runs as an unprivileged user, no build tooling left behind.
FROM eclipse-temurin:24.0.2_12-jre-noble AS runtime
LABEL org.opencontainers.image.title="store-api" \
      org.opencontainers.image.description="Cloud-native sample service for the kubernetes-deploy project" \
      org.opencontainers.image.source="https://github.com/rafaelinfante/kubernetes-deploy" \
      org.opencontainers.image.licenses="MIT"

RUN groupadd --system --gid 1001 spring \
    && useradd --system --uid 1001 --gid spring --home-dir /app --shell /usr/sbin/nologin spring
WORKDIR /app

# Copy least-volatile layers first to maximise Docker cache reuse.
COPY --from=builder --chown=spring:spring /build/extracted/dependencies/ ./
COPY --from=builder --chown=spring:spring /build/extracted/spring-boot-loader/ ./
COPY --from=builder --chown=spring:spring /build/extracted/snapshot-dependencies/ ./
COPY --from=builder --chown=spring:spring /build/extracted/application/ ./

USER 1001
EXPOSE 8080 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "application.jar"]
