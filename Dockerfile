FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src src
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/financeflow-*.jar /app/app.jar
USER 10001
ENV SPRING_PROFILES_ACTIVE=cloud
EXPOSE 10000
ENTRYPOINT ["java","-Xmx250m","-XX:ActiveProcessorCount=2","-jar","/app/app.jar"]
