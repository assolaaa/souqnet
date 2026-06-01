#!/bin/bash
# ===================================================
#  build-installer.sh — إنشاء مثبّت Linux/macOS
#  المتطلبات: JDK 21+ في PATH ، Maven في PATH
# ===================================================

APP_NAME="MarketApp"
APP_VERSION="1.0.0"
MAIN_CLASS="com.market.app.MainApp"
JAR_NAME="market-1.0.0-fat.jar"

echo ""
echo "=========================================="
echo "   بناء وتغليف سوق الجملة للخضر والفواكه"
echo "=========================================="
echo ""

# 1. بناء الـ JAR
echo "[1/3] بناء المشروع..."
mvn clean package -q || { echo "[خطأ] فشل بناء المشروع"; exit 1; }
echo "[OK] تم بناء JAR بنجاح"

mkdir -p dist

# 2. تحديد نوع المثبّت
OS=$(uname -s)
if [[ "$OS" == "Darwin" ]]; then
    TYPE="dmg"
else
    TYPE="deb"  # أو rpm
fi

# 3. تشغيل jpackage
echo "[2/3] إنشاء الـ Installer ($TYPE)..."
jpackage \
  --type "$TYPE" \
  --name "$APP_NAME" \
  --app-version "$APP_VERSION" \
  --description "نظام إدارة سوق الجملة للخضر والفواكه" \
  --vendor "MarketApp" \
  --input target \
  --main-jar "$JAR_NAME" \
  --main-class "$MAIN_CLASS" \
  --dest dist \
  --java-options "--add-opens=javafx.graphics/com.sun.javafx.css=ALL-UNNAMED" \
  --java-options "-Dfile.encoding=UTF-8"

echo "[3/3] الانتهاء!"
echo ""
echo "الملف جاهز في: dist/"
ls -lh dist/
