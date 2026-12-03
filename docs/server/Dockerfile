# Сборка: контекст – корень репозитория (нужен openapi.yaml для Swagger UI).
FROM gradle:8.14.3-jdk21 AS build
WORKDIR /src
COPY openapi.yaml ./openapi.yaml
COPY server/ ./server/
WORKDIR /src/server
RUN gradle installDist --no-daemon -q

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/server/build/install/stalzone-server/ /app/
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /data/models /data/icons
ENV MODELS_DIR=/data/models ICONS_DIR=/data/icons PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=40s \
  CMD curl -fsS http://localhost:8080/api/v1/health >/dev/null || exit 1
CMD ["/app/bin/stalzone-server"]
