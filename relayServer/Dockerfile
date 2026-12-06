# Run ./gradlew :relayServer:installDist, then build with relayServer as the context.
FROM eclipse-temurin:21-jre
WORKDIR /opt/relay
COPY build/install/relayServer/ ./
ENV BIND_HOST=0.0.0.0 PORT=8080
USER 65532:65532
EXPOSE 8080
ENTRYPOINT ["bin/relayServer"]
