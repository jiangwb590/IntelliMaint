FROM eclipse-temurin:21-jdk-alpine

WORKDIR /app

# 添加应用 Jar
COPY target/conversation-service-*.jar app.jar

# 暴露端口
EXPOSE 8087

# 启动命令
ENTRYPOINT ["java", "-jar", "app.jar"]
