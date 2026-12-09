# Etapa de compilacion
FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl unzip \
    && rm -rf /var/lib/apt/lists/*

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

RUN chmod +x mvnw

COPY src/ src/

RUN ./mvnw -B -ntp clean package

# Etapa de ejecucion
FROM eclipse-temurin:21-jre-jammy

WORKDIR /app

RUN groupadd --system sgra \
    && useradd --system --gid sgra sgra

COPY --from=build /app/target/*.jar app.jar

ENV SERVER_ADDRESS=0.0.0.0

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

USER sgra

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]