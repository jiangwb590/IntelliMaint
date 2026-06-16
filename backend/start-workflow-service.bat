@echo off
echo ========================================
echo 启动工作流服务...
echo ========================================
cd /d %~dp0workflow-service
call mvnw.cmd spring-boot:run

pause