FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    SERVER_PORT=80 \
    SPRING_PROFILES_ACTIVE=prod
COPY --from=build /build/target/*.jar /app/app.jar
EXPOSE 80
CMD ["java", "-Duser.timezone=Asia/Shanghai", "-jar", "/app/app.jar"]
