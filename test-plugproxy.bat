@ECHO OFF
SETLOCAL

PUSHD "%~dp0"

CALL mvn package
IF ERRORLEVEL 1 GOTO :build_failed

IF "%~1"=="" (
    java -jar target\plugproxy.jar localhost 8080 9000 -v -s
) ELSE (
    java -jar target\plugproxy.jar %*
)

IF ERRORLEVEL 1 GOTO :run_failed
POPD
ENDLOCAL
EXIT /B 0

:build_failed
ECHO Maven build failed.
POPD
ENDLOCAL
EXIT /B 1

:run_failed
ECHO PlugProxy exited with an error.
POPD
ENDLOCAL
EXIT /B 1
