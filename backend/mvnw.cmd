@echo off
setlocal

where mvn >nul 2>&1
if %errorlevel%==0 (
    mvn %*
    exit /b %errorlevel%
)

set CACHED_MVN=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.11\03d7e36a140982eea48e22c1dcac01d8862b2550b2939e09a0809bbc5182a5bc\bin\mvn.cmd
if exist "%CACHED_MVN%" (
    call "%CACHED_MVN%" %*
    exit /b %errorlevel%
)

set MAVEN_VERSION=3.9.9
set MAVEN_HOME=%USERPROFILE%\.m2\wrapper\apache-maven-%MAVEN_VERSION%
set MAVEN_EXEC=%MAVEN_HOME%\bin\mvn.cmd

if not exist "%MAVEN_EXEC%" (
    echo Downloading Maven %MAVEN_VERSION%...
    mkdir "%USERPROFILE%\.m2\wrapper" 2>nul
    powershell -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri 'https://archive.apache.org/dist/maven/maven-3/%MAVEN_VERSION%/binaries/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile '%USERPROFILE%\.m2\wrapper\maven.zip'"
    powershell -Command "Expand-Archive -Path '%USERPROFILE%\.m2\wrapper\maven.zip' -DestinationPath '%USERPROFILE%\.m2\wrapper' -Force"
    del "%USERPROFILE%\.m2\wrapper\maven.zip"
)

call "%MAVEN_EXEC%" %*
