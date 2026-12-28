@ECHO OFF
SETLOCAL

PUSHD "%~dp0"

CALL mvn package
IF ERRORLEVEL 1 GOTO :build_failed

START "" javaw -jar target\plugproxy.jar -g %*

POPD
ENDLOCAL
EXIT /B 0

:build_failed
ECHO Maven build failed.
POPD
ENDLOCAL
EXIT /B 1
