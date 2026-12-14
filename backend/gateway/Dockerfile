# The Kairos provider gateway (ADR-0007, ADR-0009): Ktor on JVM 21 with the heap capped at
# 256 MB. The base image is multi-arch, so the same file builds on the arm64 VM. CI stages this
# file next to kairos-gateway.jar (artifact "kairos-gateway"); build it from that directory.
FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home --uid 10001 kairos
WORKDIR /app
COPY kairos-gateway.jar /app/kairos-gateway.jar
USER kairos
# Plain HTTP on loopback; nginx terminates TLS (ADR-0009). Run with --network host.
ENV KAIROS_HOST=127.0.0.1 \
    KAIROS_PORT=8787
EXPOSE 8787
ENTRYPOINT ["java", "-Xmx256m", "-Xss512k", "-XX:MaxMetaspaceSize=96m", "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/kairos-gateway.jar"]
