@echo off
set "JAVA_HOME=C:\Users\ba0110\.jdks\ms-21.0.9"
set "PATH=%JAVA_HOME%\bin;C:\Program Files\apache-maven-3.9.8\bin;%PATH%"

echo ===================================================
echo [1/2] Spring Boot Uygulamasi Baslatiliyor...
echo ===================================================

cd /d "%~dp0"
call "C:\Program Files\apache-maven-3.9.8\bin\mvn.cmd" spring-boot:run
if errorlevel 1 (
    echo.
    echo [HATA] Spring Boot baslatilamadi!
    pause
)
