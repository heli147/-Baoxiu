@echo off
chcp 936 >nul
setlocal EnableExtensions
title 宿舍报修系统 - 一键启动
cd /d "%~dp0"

rem ============================================================
rem  宿舍报修与工单调度系统 一键启动脚本
rem  功能：检查 MySQL -> 切到 JDK 17 -> 启动 Spring Boot
rem        -> 等待服务就绪后自动在浏览器打开系统首页
rem  可选参数：--no-browser  只启动服务，不自动打开浏览器
rem ============================================================

set "NO_BROWSER="
if /i "%~1"=="--no-browser" set "NO_BROWSER=1"

echo ============================================================
echo   宿舍报修与工单调度系统 一键启动
echo ============================================================
echo.

rem ---------- [1/5] 检查 MySQL80 服务 ----------
sc.exe query MySQL80 | findstr /C:"RUNNING" >nul
if errorlevel 1 (
    echo [1/5] MySQL80 未运行，正在尝试启动...
    net start MySQL80 >nul 2>nul
    sc.exe query MySQL80 | findstr /C:"RUNNING" >nul
    if errorlevel 1 (
        echo [错误] MySQL80 启动失败。请右键本脚本选择“以管理员身份运行”，
        echo        或先手动启动 MySQL80 服务后再重试。
        pause
        exit /b 1
    )
)
echo [1/5] MySQL80 运行正常。

rem ---------- [2/5] 定位 JDK 17 ----------
set "JDK_DIR="
for /d %%D in ("%USERPROFILE%\.jdks\ms-17.*") do (
    if exist "%%~fD\bin\java.exe" set "JDK_DIR=%%~fD"
)
if not defined JDK_DIR (
    echo [错误] 未找到 JDK 17（目录：%USERPROFILE%\.jdks\ms-17.*）。
    echo        请确认 IDEA 已下载 JDK 17，或修改本脚本中的 JDK 路径。
    pause
    exit /b 1
)
set "JAVA_HOME=%JDK_DIR%"
set "PATH=%JAVA_HOME%\bin;%PATH%"
echo [2/5] 使用 JDK：%JAVA_HOME%

rem ---------- [3/5] 定位 Maven 与本地仓库 ----------
set "MVN_CMD=D:\maven\apache-maven-3.6.3\bin\mvn.cmd"
if not exist "%MVN_CMD%" (
    echo [错误] 未找到 Maven：%MVN_CMD%
    echo        请确认 Maven 路径，或修改本脚本中的 MVN_CMD。
    pause
    exit /b 1
)
set "M2_REPO=%USERPROFILE%\.m2\repository"
echo [3/5] 使用 Maven：%MVN_CMD%

rem ---------- [4/5] 若服务已在运行，直接打开系统首页 ----------
curl.exe -s --max-time 3 "http://127.0.0.1:8080/v3/api-docs" | findstr /C:"/api/orders/available" >nul
if not errorlevel 1 (
    echo [4/5] 检测到服务已在运行，无需重复启动。
    if not defined NO_BROWSER (
        echo       正在打开系统首页...
        start "" "http://127.0.0.1:8080/"
    )
    echo.
    echo 系统首页：http://127.0.0.1:8080/
    echo Swagger ：http://127.0.0.1:8080/swagger-ui/index.html
    pause
    exit /b 0
)

rem 端口被其他程序占用时给出明确提示
powershell -NoProfile -Command "if (Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue) { exit 0 } else { exit 1 }"
if not errorlevel 1 (
    echo [错误] 8080 端口已被其他程序占用，但不是本系统服务。
    echo        请先关闭占用 8080 端口的程序后重试。
    pause
    exit /b 1
)

rem ---------- [5/5] 启动服务并在就绪后自动打开浏览器 ----------
echo [4/5] 8080 端口空闲，准备启动 Spring Boot 服务...
if not defined NO_BROWSER (
    start "" /min powershell -NoProfile -WindowStyle Hidden -Command "$end=(Get-Date).AddSeconds(120); while((Get-Date) -lt $end){ try { $r=Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8080/v3/api-docs' -TimeoutSec 2; if($r.StatusCode -eq 200 -and $r.Content -match '/api/orders/available'){ Start-Process 'http://127.0.0.1:8080/'; break } } catch {}; Start-Sleep -Seconds 2 }"
)
echo [5/5] 正在启动，首次启动约 10~20 秒，就绪后会自动打开系统首页。
echo       系统首页：http://127.0.0.1:8080/
echo       Swagger ：http://127.0.0.1:8080/swagger-ui/index.html
echo       服务日志显示在下方；按 Ctrl+C 或直接关闭本窗口即可停止服务。
echo ============================================================
call "%MVN_CMD%" "-Dmaven.repo.local=%M2_REPO%" spring-boot:run
set "EXIT_CODE=%ERRORLEVEL%"
echo.
if not "%EXIT_CODE%"=="0" (
    echo [错误] 服务启动失败或异常退出，退出码：%EXIT_CODE%
    echo        请查看上方日志；常见原因：数据库账号密码错误、8080 端口被占用。
)
pause
endlocal & exit /b %EXIT_CODE%