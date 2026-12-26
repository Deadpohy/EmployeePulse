ARG JRE_IMAGE=eclipse-temurin:21-jre-jammy
FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /src
COPY --chmod=755 gradlew .
COPY gradle gradle
COPY settings.gradle.kts build.gradle.kts gradle.properties ./
COPY shared/build.gradle.kts shared/
COPY identity/build.gradle.kts identity/
COPY mail/build.gradle.kts mail/
COPY surveys/build.gradle.kts surveys/
COPY shared/src shared/src
COPY identity/src identity/src
RUN --mount=type=cache,target=/root/.gradle,sharing=locked ./gradlew --no-daemon :identity:installDist

FROM ${JRE_IMAGE}
WORKDIR /app
RUN useradd --system --user-group --no-create-home --shell /usr/sbin/nologin otklik
COPY --from=build /src/identity/build/install/identity/ ./
USER otklik
EXPOSE 8080 9090
ENTRYPOINT ["./bin/identity"]
