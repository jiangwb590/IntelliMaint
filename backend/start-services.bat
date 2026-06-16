@echo off
echo Starting LLMOPS Backend Services...
echo.

REM Set Java options for better performance
set JAVA_OPTS=-Xms512m -Xmx1024m -XX:+UseG1GC

echo Starting Auth Service (Port 8081)...
cd auth-service
start cmd /k "title Auth Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..
timeout /t 10 /nobreak > nul

echo Starting App Service (Port 8082)...
cd app-service
start cmd /k "title App Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..
timeout /t 10 /nobreak > nul

echo Starting Workflow Service (Port 8083)...
cd workflow-service
start cmd /k "title Workflow Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..
timeout /t 10 /nobreak > nul

echo Starting Conversation Service (Port 8084)...
cd conversation-service
start cmd /k "title Conversation Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..
timeout /t 10 /nobreak > nul

echo Starting Knowledge Service (Port 8085)...
cd knowledge-service
start cmd /k "title Knowledge Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..
timeout /t 10 /nobreak > nul

echo Starting Plugin Service (Port 8086)...
cd plugin-service
start cmd /k "title Plugin Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..
timeout /t 10 /nobreak > nul

echo Starting Gateway Service (Port 8080)...
cd gateway-service
start cmd /k "title Gateway Service && mvn spring-boot:run -Dspring.profiles.active=dev"
cd ..

echo.
echo All services are starting up...
echo.
echo Service URLs:
echo - Gateway Service: http://localhost:8080
echo - Auth Service: http://localhost:8081
echo - App Service: http://localhost:8082
echo - Workflow Service: http://localhost:8083
echo - Conversation Service: http://localhost:8084
echo - Knowledge Service: http://localhost:8085
echo - Plugin Service: http://localhost:8086
echo.
echo Swagger UI is available at:
echo - Gateway Swagger: http://localhost:8080/swagger-ui.html
echo - Auth Service Swagger: http://localhost:8081/swagger-ui.html
echo - App Service Swagger: http://localhost:8082/swagger-ui.html
echo - Workflow Service Swagger: http://localhost:8083/swagger-ui.html
echo - Conversation Service Swagger: http://localhost:8084/swagger-ui.html
echo - Knowledge Service Swagger: http://localhost:8085/swagger-ui.html
echo - Plugin Service Swagger: http://localhost:8086/swagger-ui.html
echo.
echo Press any key to exit...
pause > nul