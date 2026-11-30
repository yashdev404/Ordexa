FROM eclipse-temurin:21-jre-alpine

WORKDIR /app
RUN addgroup -S ordexa && adduser -S ordexa -G ordexa

COPY build/libs/backend-1.0.0-SNAPSHOT.jar app.jar
RUN chown -R ordexa:ordexa /app
USER ordexa:ordexa

ENV PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD wget --quiet --tries=1 --spider http://localhost:8080/api/v1/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
