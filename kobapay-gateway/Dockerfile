# Runtime-only image: the jar is built beforehand with "./mvnw clean package"
FROM eclipse-temurin:21-jre-alpine

# Dedicated non-root user and group
RUN addgroup -S koba && adduser -S -G koba koba

WORKDIR /app
COPY  target/*.jar app.jar

USER koba
EXPOSE 8000

ENTRYPOINT ["java", "-jar", "app.jar"]
