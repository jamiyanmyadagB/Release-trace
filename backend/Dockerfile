# syntax=docker/dockerfile:1
# Release-Trace API image. The same Dockerfile builds the worker image by
# overriding START_CLASS (see Dockerfile.worker), so both processes share one
# dependency layer.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline
COPY src ./src
ARG START_CLASS=com.releasetrace.ReleaseTraceApplication
RUN mvn -B -q -DskipTests -Dstart-class=${START_CLASS} package \
    && cp target/*.jar /build/application.jar

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S releasetrace && adduser -S -G releasetrace -h /app releasetrace
WORKDIR /app
COPY --from=build /build/application.jar /app/application.jar
RUN chown -R releasetrace:releasetrace /app
USER releasetrace
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseContainerSupport"
HEALTHCHECK --interval=20s --timeout=5s --start-period=45s --retries=6 \
  CMD wget -qO- http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health/readiness >/dev/null || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/application.jar"]
