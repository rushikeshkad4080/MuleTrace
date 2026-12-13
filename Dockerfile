FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp clean package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/money-mule-detection-*.jar /app/muletrace.jar
USER 10001:10001
ENTRYPOINT ["java","-XX:MaxRAMPercentage=65.0","-jar","/app/muletrace.jar","--spring.profiles.active=postgres,railway"]
