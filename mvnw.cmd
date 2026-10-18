@REM ============================================================
@REM Maven Wrapper startup batch file for Windows
@REM Run this to start the BookStore application!
@REM ============================================================
@echo off

SET MAVEN_OPTS=-Xms256m -Xmx512m

IF NOT EXIST "%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.5" (
    echo Downloading Maven 3.9.5 for the first time...
    echo This may take a minute. Please wait...
)

SET CURRENT_DIR=%cd%
SET MAVEN_HOME=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.5
SET MAVEN_CMD=%MAVEN_HOME%\bin\mvn.cmd

IF EXIST "%MAVEN_CMD%" (
    "%MAVEN_CMD%" %*
) ELSE (
    powershell -Command "& {
        $url = 'https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.5/apache-maven-3.9.5-bin.zip'
        $dest = '%USERPROFILE%\.m2\wrapper\dists'
        $zip = '%TEMP%\maven.zip'
        New-Item -ItemType Directory -Force -Path $dest | Out-Null
        Write-Host 'Downloading Maven...'
        Invoke-WebRequest -Uri $url -OutFile $zip
        Write-Host 'Extracting Maven...'
        Expand-Archive -Path $zip -DestinationPath $dest -Force
        Remove-Item $zip
    }"
    SET MAVEN_CMD=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.5\bin\mvn.cmd
    "%MAVEN_CMD%" %*
)
