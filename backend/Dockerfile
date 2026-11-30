FROM maven:3.9.8-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -g 1000 -S omseek && adduser -u 1000 -S omseek -G omseek
COPY --from=build /app/target/omseek-backend-1.0.0-SNAPSHOT.jar app.jar
RUN mkdir -p /data/uploads/public /data/uploads/private /data/uploads/tmp && chown -R omseek:omseek /data/uploads && chmod 755 /data/uploads /data/uploads/public && chmod 700 /data/uploads/private /data/uploads/tmp
USER omseek
EXPOSE 8084 8081
ENTRYPOINT ["java", "-jar", "app.jar"]