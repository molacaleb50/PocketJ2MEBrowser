@echo off
setlocal enabledelayedexpansion

set APP_NAME=PocketJ2MEBrowser
set CLASSES_DIR=build\classes
set DIST_DIR=dist
set BOOT_CP=lib\cldcapi11.jar;lib\midpapi20.jar

if not exist lib\midpapi20.jar (
  echo Missing lib\cldcapi11.jar and lib\midpapi20.jar.
  echo Place MIDP-2.0 / CLDC-1.1 API JARs inside the lib\ folder.
  exit /b 1
)

if exist build rmdir /s /q build
if exist dist rmdir /s /q dist
mkdir "%CLASSES_DIR%" "%DIST_DIR%"

dir /s /b src\*.java > build\sources.txt
javac -source 1.3 -target 1.3 -bootclasspath "%BOOT_CP%" -d "%CLASSES_DIR%" @build\sources.txt

if exist res xcopy /e /y /i res\* "%CLASSES_DIR%\" >nul
jar cfm "%DIST_DIR%\%APP_NAME%.jar" META-INF\MANIFEST.MF -C "%CLASSES_DIR%" .

for %%A in ("%DIST_DIR%\%APP_NAME%.jar") do set JAR_SIZE=%%~zA
copy /y "PocketJ2MEBrowser.jad" "%DIST_DIR%\%APP_NAME%.jad" >nul
echo Built %DIST_DIR%\%APP_NAME%.jar (!JAR_SIZE! bytes)
