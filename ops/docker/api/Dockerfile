# syntax=docker/dockerfile:1
# The API from the source, without a JDK on your machine:  docker build -f ops/docker/api/Dockerfile -t janus:local api
# The ones in api/src/main/docker take what ./mvnw package left in target

# Java is the same for all processors, so this part never has to pretend to be another one
FROM --platform=$BUILDPLATFORM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
# The next build finds what this one downloads
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -q package -DskipTests

FROM eclipse-temurin:25-jre-noble AS runtime
# What was fixed since the base image was built
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*

WORKDIR /janus

# What changes seldom comes first, so that a new version only brings its own classes
COPY --from=build /build/target/quarkus-app/lib/ lib/
COPY --from=build /build/target/quarkus-app/quarkus/ quarkus/
COPY --from=build /build/target/quarkus-app/*.jar ./
COPY --from=build /build/target/quarkus-app/app/ app/

# Nobody has this number, not even on the machine around the container, and the files belong to root
USER 10001

# The API and the pages, and what only operators may see: health and metrics
EXPOSE 8080 9000

# Argon2 is a native library. A process that ran out of memory does nothing well, so it is better to start it again
ENV JAVA_TOOL_OPTIONS="--enable-native-access=ALL-UNNAMED -XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"

HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --start-interval=1s CMD ["bash", "-c", \
    "exec 3<>/dev/tcp/127.0.0.1/9000 && printf 'GET /q/health/ready HTTP/1.0\\r\\n\\r\\n' >&3 && head -1 <&3 | grep -q 200"]

ENTRYPOINT ["java", "-jar", "quarkus-run.jar"]
