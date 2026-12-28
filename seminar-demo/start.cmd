@echo off
setlocal
pushd "%~dp0" || exit /b 1
set "RUNJAVA=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "RUNJAVA=%JAVA_HOME%\bin\java.exe"
if not exist "runtime\seminar.jar" goto missing
if not exist "runtime\fixed.jar" goto missing
"%RUNJAVA%" -Dfile.encoding=UTF-8 -jar "runtime\seminar.jar"
if not errorlevel 1 goto done
echo.
echo Java 17 or later is needed. Opening the offline HTML instead.
goto offline
:missing
echo Extract the entire ZIP before starting the Java runner.
:offline
for %%F in (00_*.html) do start "" "%%~fF"
pause
:done
popd
endlocal
