# Railway - Spring Boot 4 / Java 21
# Build feito no Railway; não exige Java nem Maven no seu celular.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/*.jar /app/app.jar
# Um volume Railway montado em /data preserva fotos de produtos e perfis.
RUN mkdir -p /data
ENV SPRING_PROFILES_ACTIVE=railway
ENV JAVA_TOOL_OPTIONS="-Djava.awt.headless=true -Duser.home=/data -XX:MaxRAMPercentage=75.0"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
