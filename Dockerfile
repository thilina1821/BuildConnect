FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src/main src/main
RUN mvn -B -ntp package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/buildconnect-1.0.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=cloud
ENV GOOGLE_APPLICATION_CREDENTIALS=/etc/secrets/firebase-key.json
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50", "-jar", "app.jar"]