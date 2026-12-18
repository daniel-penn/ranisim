@echo off
setlocal
set "APP_DIR=%~dp0"
set "JAR_PATH=%APP_DIR%ranisim-2.7.1.jar"

if not exist "%JAR_PATH%" (
    echo Ranisim archive not found at "%JAR_PATH%". >&2
    exit /b 1
)

set "JAVA_EXE="
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javaw.exe" set "JAVA_EXE=%JAVA_HOME%\bin\javaw.exe"
)
if not defined JAVA_EXE (
    for %%I in (javaw.exe) do set "JAVA_EXE=%%~$PATH:I"
)

if not defined JAVA_EXE (
    echo Java Runtime Environment 8 or newer is required to run Ranisim. >&2
    echo Install Java 8+ (e.g. Eclipse Temurin) or set JAVA_HOME. >&2
    exit /b 1
)

start "" "%JAVA_EXE%" -jar "%JAR_PATH%" %*
