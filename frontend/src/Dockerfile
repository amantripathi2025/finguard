# ---- stage 1: build ----
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app

# pehle pom.xml copy karo — dependencies cache ho jayengi
COPY pom.xml .
RUN mvn -q dependency:go-offline

# phir source copy karke jar banao
COPY src ./src
RUN mvn -q -DskipTests package

# ---- stage 2: run ----
FROM eclipse-temurin:25-jre
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
