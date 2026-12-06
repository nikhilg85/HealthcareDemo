FROM maven:3.9-eclipse-temurin-21 AS b
WORKDIR /w
COPY pom.xml . 
RUN mvn -q dependency:go-offline
COPY src src
RUN mvn -q package -DskipTests
FROM eclipse-temurin:21-jre
COPY --from=b /w/target/medaxis-1.0.0.jar /app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
