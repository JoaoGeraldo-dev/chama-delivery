# Render — Chama Delivery V09.3, Java 21 / Spring Boot
# No painel Render: Root Directory = backend ; Runtime/Language = Docker.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY src ./src
RUN mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/*.jar /app/app.jar
# Sem disco persistente, esta pasta e as fotos serão apagadas em reinícios/deploys.
# Com disco persistente do Render, monte exatamente em /var/data.
RUN mkdir -p /var/data
ENV SPRING_PROFILES_ACTIVE=render
ENV JAVA_TOOL_OPTIONS="-Djava.awt.headless=true -Duser.home=/var/data -XX:MaxRAMPercentage=65.0"
EXPOSE 10000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
