# 多阶段构建
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /app

# 复制父POM和公共模块
COPY pom.xml .
COPY common ./common
COPY integration-service ./integration-service

# 构建integration-service
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -pl integration-service -am clean package -DskipTests

# 运行时镜像
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# 复制构建好的jar
COPY --from=builder /app/integration-service/target/*.jar app.jar

# 健康检查
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8089/actuator/health || exit 1

EXPOSE 8089

ENTRYPOINT ["java", "-jar", "app.jar"]
