# ADR-0014: Container images are built by Spring Boot with buildpacks

**Status:** Accepted. Replaces the multi-stage `Dockerfile`.

## Context

The images were built by one hand-written multi-stage `Dockerfile`: Maven ran inside Docker, the jar was extracted
into layers and started with `JarLauncher` on an `eclipse-temurin:21-jre` base, with a hand-made non-root user and
`-XX:MaxRAMPercentage`. Compose built the images itself (`docker compose up --build`). The Dockerfile had to track
Spring Boot's layering and launcher changes, and the base image, user and JVM flags were ours to maintain.

## Decision

* **`spring-boot:build-image`** (Cloud Native Buildpacks, Paketo `builder-noble-java-tiny`) builds one image per
  service. Configured once in the root `pom.xml`:
  * name `shop/${project.artifactId}:${project.version}`, plus the tag `shop/${project.artifactId}:latest`;
  * `BP_JVM_VERSION=${java.version}`, so the image runs on the Java version we compile for. Otherwise the buildpack
    takes the version of the JDK that ran Maven;
  * `spring-boot.build-image.skip=true` by default; the services set it to `false`, so the reactor parent and the
    platform libraries are skipped.
* **Compose only runs images.** `docker/docker-compose.yml` refers to `shop/<service>:${SHOP_IMAGE_TAG:-latest}` and
  has no `build:` sections. All Docker runtime files live in `docker/`. The Compose project name is fixed
  (`name: shop-microservices`), so containers and networks keep their names.
* The `Dockerfile` and `.dockerignore` are removed.

## Consequences

* + No Dockerfile to maintain: layering, launcher, non-root user and JVM memory settings (memory calculator) come from
  Spring Boot and the buildpacks and follow their upgrades.
* + Small, distroless-like run image without a shell or package manager; images are reproducible.
* + The same command works locally and in CI and can push to a registry (`-Dspring-boot.build-image.publish=true`
  with registry settings).
* − Building images needs JDK 21 and Maven on the host; Docker alone is no longer enough.
* − The first build pulls the builder and run images (network access); later builds reuse them.
* − Less direct control over the base image. Buildpack settings (`BP_*` environment variables) replace Dockerfile
  instructions.
* − No shell in the run image: debug with `docker exec` is limited; use the actuator endpoints and logs.
