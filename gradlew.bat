@echo off
setlocal
set GRADLE_VERSION=9.6.0
if "%GRADLE_USER_HOME%"=="" set GRADLE_USER_HOME=%USERPROFILE%\.gradle
set INSTALL_ROOT=%GRADLE_USER_HOME%\jmsg-wrapper\gradle-%GRADLE_VERSION%
set GRADLE_BIN=%INSTALL_ROOT%\gradle-%GRADLE_VERSION%\bin\gradle.bat
if exist "%GRADLE_BIN%" goto run_gradle
if not exist "%INSTALL_ROOT%" mkdir "%INSTALL_ROOT%"
set ZIP_PATH=%INSTALL_ROOT%\gradle-%GRADLE_VERSION%-bin.zip
set URL=https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip
echo Gradle %GRADLE_VERSION% is not installed; downloading it.
powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -UseBasicParsing '%URL%' -OutFile '%ZIP_PATH%'; Expand-Archive -LiteralPath '%ZIP_PATH%' -DestinationPath '%INSTALL_ROOT%' -Force; Remove-Item -LiteralPath '%ZIP_PATH%' -Force"
if errorlevel 1 exit /b %errorlevel%
:run_gradle
call "%GRADLE_BIN%" %*
exit /b %errorlevel%
