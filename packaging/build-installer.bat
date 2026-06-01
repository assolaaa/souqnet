@echo off
REM ===================================================
REM  build-installer.bat — إنشاء مثبّت Windows
REM  المتطلبات: JDK 21+ في PATH ، Maven في PATH
REM ===================================================

setlocal enabledelayedexpansion

set APP_NAME=MarketApp
set APP_VERSION=1.0.0
set MAIN_CLASS=com.market.app.MainApp
set JAR_NAME=market-1.0.0-fat.jar
set ICON=packaging\icon.ico

echo.
echo ==========================================
echo   بناء وتغليف سوق الجملة للخضر والفواكه
echo ==========================================
echo.

REM 1. بناء الـ JAR
echo [1/3] بناء المشروع...
call mvn clean package -q
if %ERRORLEVEL% neq 0 (
    echo [خطأ] فشل بناء المشروع
    exit /b 1
)
echo [OK] تم بناء JAR بنجاح

REM 2. إنشاء مجلد الإخراج
if not exist "dist" mkdir dist

REM 3. تشغيل jpackage
echo [2/3] إنشاء الـ Installer...
jpackage ^
  --type exe ^
  --name "%APP_NAME%" ^
  --app-version "%APP_VERSION%" ^
  --description "نظام إدارة سوق الجملة للخضر والفواكه" ^
  --vendor "MarketApp" ^
  --input target ^
  --main-jar "%JAR_NAME%" ^
  --main-class "%MAIN_CLASS%" ^
  --dest dist ^
  --win-dir-chooser ^
  --win-menu ^
  --win-shortcut ^
  --win-menu-group "MarketApp" ^
  --java-options "--add-opens=javafx.graphics/com.sun.javafx.css=ALL-UNNAMED" ^
  --java-options "-Dfile.encoding=UTF-8"

REM إضافة الأيقونة إن وجدت
REM  --icon "%ICON%"   (أضف هذا السطر بعد إضافة icon.ico)

if %ERRORLEVEL% neq 0 (
    echo [خطأ] فشل إنشاء الـ Installer
    exit /b 1
)

echo [3/3] الانتهاء!
echo.
echo ===========================================
echo   الملف جاهز في: dist\%APP_NAME%-1.0.0.exe
echo ===========================================
