# LLMOPS 后端本地开发环境配置

## 环境要求
- Java 17+
- Maven 3.6+
- PostgreSQL 12+
- Redis 5.0+
- Nacos 2.x

## 数据库配置
所有服务都已配置为使用 PostgreSQL 数据库：
- URL: jdbc:postgresql://localhost:5432/dianer_llmops
- 用户名: postgres
- 密码: postgres

## Redis 配置
每个服务使用不同的 Redis 数据库：
- Auth Service: 数据库 0
- App Service: 数据库 1
- Workflow Service: 数据库 2
- Conversation Service: 数据库 3
- Knowledge Service: 数据库 4
- Plugin Service: 数据库 5
- Gateway Service: 数据库 6

## Nacos 配置（已启用）
已启用 Nacos 服务发现和配置中心。

### Nacos 地址
- HTTP 控制台: http://localhost:8848/nacos
- 用户名/密码: nacos/nacos

### 使用的端口
- 8848 (HTTP)
- 9848 (gRPC) - 服务注册必需
- 9849 (gRPC for cluster)

### 服务发现
Gateway 使用 `lb://service-name` 进行负载均衡路由：
- lb://auth-service
- lb://app-service
- lb://workflow-service
- lb://conversation-service
- lb://knowledge-service
- lb://plugin-service

### 服务地址
- Gateway Service: http://localhost:8080
- Auth Service: http://localhost:8081
- App Service: http://localhost:8082
- Workflow Service: http://localhost:8083
- Conversation Service: http://localhost:8084
- Knowledge Service: http://localhost:8085
- Plugin Service: http://localhost:8086

## 启动步骤

### 1. 启动基础设施
```bash
# 启动 PostgreSQL
# 确保数据库 dianer_llmops 已创建

# 启动 Redis
redis-server

# 启动 Nacos（必须）
# Windows: startup.cmd -m standalone
# Linux/Mac: sh startup.sh -m standalone
# 访问: http://localhost:8848/nacos
# 用户名/密码: nacos/nacos
```

### 2. 启动后端服务
启动顺序建议：
1. auth-service (8081)
2. app-service (8082)
3. workflow-service (8083)
4. conversation-service (8084)
5. knowledge-service (8085)
6. plugin-service (8086)
7. gateway-service (8080)

```bash
# 方法一：使用启动脚本（推荐）
cd backend
start-services.bat

# 方法二：手动逐个启动
cd auth-service
mvn spring-boot:run -Dspring.profiles.active=dev
```

### 3. 验证服务
- Gateway Swagger UI: http://localhost:8080/swagger-ui.html
- Nacos 控制台: http://localhost:8848/nacos
  - 查看服务列表，确认所有服务已注册

## 技术栈版本
- Spring Boot: 3.4.0
- Spring Cloud: 2024.0.0
- Spring Cloud Alibaba: 2023.0.3.2
- Nacos: 2.x

## 注意事项
- 首次启动时，数据库表会自动创建（ddl-auto: update）
- Nacos 必须启动，否则服务无法注册和发现
- 服务启动顺序不重要，但建议先启动基础服务
- 如果某个服务启动失败，请检查 Nacos 是否正常运行

## 常见问题

### 1. Nacos gRPC 端口连接失败
错误：`Server check fail, please check server localhost, port 9848 is available`

解决方案：
- 确保 Nacos 2.x 已正确启动
- 检查 9848 端口是否被占用
- Windows 防火墙是否阻止了该端口

### 2. 端口占用
```bash
# Windows 查看端口占用
netstat -ano | findstr :8080
# Linux/Mac
lsof -i :8080
```

### 3. 数据库连接失败
- 确保 PostgreSQL 正在运行
- 检查数据库 dianer_llmops 是否存在
- 验证用户名密码是否正确

### 4. Redis 连接失败
- 确保 Redis 正在运行
- 检查 Redis 端口 6379 是否开放

### 5. 服务发现失败
- 检查 Nacos 是否正常运行
- 确认服务是否正确注册到 Nacos
- 查看服务日志中的注册信息
