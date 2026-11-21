@echo off
set "JAVA_HOME=C:\Users\ba0110\.jdks\ms-21.0.9"
set "PATH=%JAVA_HOME%\bin;C:\Program Files\apache-maven-3.9.8\bin;%PATH%"

rem Kullanim: run_spring.bat        -> PostgreSQL (once: docker compose up -d)
rem           run_spring.bat h2     -> Docker olmadan, bellek ici H2
set "PROFILE=%~1"

cd /d "%~dp0"

echo ===================================================
echo [1/2] Moduller derleniyor...
echo ===================================================
call mvn.cmd -q install -DskipTests
if errorlevel 1 goto :error

echo ===================================================
echo [2/2] Spring Boot Uygulamasi Baslatiliyor...
echo ===================================================
if "%PROFILE%"=="" (
    call mvn.cmd -pl app spring-boot:run
) else (
    call mvn.cmd -pl app spring-boot:run -Dspring-boot.run.profiles=%PROFILE%
)
if errorlevel 1 goto :error
goto :eof

:error
echo.
echo [HATA] Spring Boot baslatilamadi!
pause
