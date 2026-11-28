# 云托管构建用：构建上下文是仓库根目录，源码在 server/ 子目录
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY server/pom.xml .
RUN mvn -B -q dependency:go-offline
COPY server/src ./src
RUN mvn -B -q clean package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
ENV TZ=Asia/Shanghai \
    SERVER_PORT=80 \
    SPRING_PROFILES_ACTIVE=prod
COPY --from=build /build/target/*.jar /app/app.jar
EXPOSE 80
CMD ["java", "-Duser.timezone=Asia/Shanghai", "-jar", "/app/app.jar"]
