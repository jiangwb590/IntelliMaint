@echo off
echo ========================================
echo 停止所有 Java 进程...
echo ========================================
taskkill /F /IM java.exe 2>nul
if %errorlevel% equ 0 (
    echo 已停止 Java 进程
) else (
    echo 没有运行中的 Java 进程
)

echo.
echo ========================================
echo 删除 target 目录...
echo ========================================
cd /d %~dp0
if exist target (
    rd /s /q target
    echo 已删除 target 目录
) else (
    echo target 目录不存在
)

echo.
echo ========================================
echo 重新编译整个项目...
echo ========================================
call mvnw.cmd clean install -DskipTests

if %errorlevel% equ 0 (
    echo.
    echo ========================================
    echo 编译成功！
    echo ========================================
    echo 现在可以启动工作流服务了
    echo ========================================
) else (
    echo.
    echo ========================================
    echo 编译失败！请检查错误信息
    echo ========================================
    pause
)

pause