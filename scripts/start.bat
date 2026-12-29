@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0.."

REM 用法：scripts\start.bat [端口，可省略，默认 8080]
if "%PORT%"=="" set PORT=8080
if "%DB_USERNAME%"=="" set DB_USERNAME=root
if "%DB_PASSWORD%"=="" set DB_PASSWORD=123456

if not exist "target\eduadmin-0.0.1-SNAPSHOT.jar" (
  echo 未找到可执行包，正在打包（跳过测试）...
  call mvn -q -DskipTests package
  if errorlevel 1 (
    echo 打包失败，请检查 JDK 17+ 与 Maven 是否就绪。
    exit /b 1
  )
)

echo 启动 EduAdmin：端口 %PORT%，数据库 eduadmin@%DB_USERNAME%（密码来自 DB_PASSWORD）
echo 访问 http://localhost:%PORT%   Ctrl+C 停止
java -jar "target\eduadmin-0.0.1-SNAPSHOT.jar" --server.port=%PORT%
