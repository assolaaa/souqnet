# سوق الجملة للخضر والفواكه — دليل التشغيل والنشر

## 🏗️ بنية المشروع

```
src/main/java/com/market/
├── app/
│   ├── MainApp.java          ← نقطة الدخول + سلسلة التهيئة
│   └── Navigator.java        ← التنقل بين الصفحات
├── config/
│   └── AppConfig.java        ← الإعدادات المركزية + AppData paths
├── db/                       ← ✅ CRUD محلي SQLite
│   ├── DatabaseManager.java  ← فتح SQLite + إنشاء الجداول تلقائياً
│   ├── LocalUserRepository.java
│   ├── LocalProductRepository.java
│   ├── LocalOrderRepository.java
│   ├── LocalShipmentRepository.java
│   ├── LocalInvoiceRepository.java
│   └── LocalMarketRepository.java
├── sync/                     ← ✅ نظام المزامنة Offline-First
│   ├── InternetChecker.java  ← مراقبة الاتصال كل 30 ثانية
│   ├── RemoteRepository.java ← طبقة HTTP → Supabase
│   └── SyncService.java      ← محرك المزامنة (push + pull)
├── model/                    ← نماذج البيانات
├── repository/               ← بوابات الوصول للذاكرة
├── viewmodel/                ← منطق الأعمال (MVVM)
├── view/                     ← الواجهات (JavaFX)
│   └── SyncStatusBar.java    ← ✅ شريط حالة المزامنة
└── util/                     ← أدوات مساعدة
    ├── SharedData.java       ← الذاكرة المشتركة (محملة من SQLite)
    └── SupabaseSync.java     ← واجهة توافق → SyncService
```

## 🗄️ مسار قاعدة البيانات

```
Windows : %APPDATA%\MarketApp\market.db
Linux   : ~/.config/MarketApp/market.db
macOS   : ~/Library/Application Support/MarketApp/market.db
```

## 🔄 سلسلة التهيئة عند التشغيل

```
MainApp.start()
  ↓
AppConfig.init()          → تحديد مسار AppData
  ↓
DatabaseManager.init()    → فتح SQLite + إنشاء الجداول (إن لم تكن موجودة)
  ↓
SyncService.init()        → تحميل البيانات من SQLite إلى الذاكرة
  ↓                          + بدء المزامنة الدورية مع Supabase
SharedData.initCounters() → تهيئة عدادات المعرفات
  ↓
SelectionView.show()      → عرض شاشة اختيار الدور
```

## 🧱 منطق Offline-First

```
كل عملية كتابة:
  ↓ حفظ في SQLite (sync_status = 'pending')
  ↓ تحديث الذاكرة (SharedData)
  ↓ عرض البيانات فوراً

كل دقيقة (أو عند عودة الإنترنت):
  ↓ PUSH: رفع كل السجلات pending → Supabase
  ↓ PULL: جلب أي تحديثات جديدة ← Supabase
  ↓ تحديث SQLite المحلية (sync_status = 'synced')
  ↓ تحديث الذاكرة (Platform.runLater)

حالات sync_status:
  pending  ← حُفظ محلياً، لم يُرفع بعد
  synced   ← مرفوع وموثق في Supabase
  failed   ← فشل الرفع، سيُعاد المحاولة
```

---

## 🚀 كيفية Build المشروع

### المتطلبات
- **JDK 21+** — [تنزيل](https://adoptium.net/)
- **Maven 3.9+** — [تنزيل](https://maven.apache.org/)
- **WiX Toolset** (لإنشاء EXE) — [تنزيل](https://wixtoolset.org/)

### خطوات البناء

```bash
# 1. استنساخ / فتح المشروع
cd market

# 2. تشغيل مباشر (للتطوير)
mvn javafx:run

# 3. بناء Fat JAR
mvn clean package

# الملف الناتج: target/market-1.0.0-fat.jar
```

---

## 🖥️ إنشاء ملف EXE (Windows Installer)

### المتطلبات الإضافية
```
✅ JDK 21+ (ليس JRE فقط)
✅ WiX Toolset 3.x مثبت ومضاف لـ PATH
```

### الطريقة السريعة (Windows)
```cmd
:: شغّل هذا الأمر من مجلد المشروع
packaging\build-installer.bat
```

### الطريقة اليدوية
```cmd
:: 1. بناء الـ JAR أولاً
mvn clean package

:: 2. إنشاء الـ Installer
jpackage ^
  --type exe ^
  --name "MarketApp" ^
  --app-version "1.0.0" ^
  --input target ^
  --main-jar market-1.0.0-fat.jar ^
  --main-class com.market.app.MainApp ^
  --dest dist ^
  --win-dir-chooser ^
  --win-menu ^
  --win-shortcut ^
  --java-options "--add-opens=javafx.graphics/com.sun.javafx.css=ALL-UNNAMED"

:: النتيجة: dist\MarketApp-1.0.0.exe
```

### إضافة أيقونة مخصصة
```cmd
:: ضع الملف packaging\icon.ico ثم أضف:
--icon packaging\icon.ico
```

---

## ☁️ رفع التطبيق للتحميل

### الخيار 1: GitHub Releases (موصى به)

```bash
# 1. إنشاء tag
git tag v1.0.0
git push origin v1.0.0

# 2. من GitHub.com:
#    Releases → Create a new release → اختر v1.0.0
#    ارفع ملف: dist/MarketApp-1.0.0.exe
#    انشر الـ Release

# رابط التحميل المباشر:
# https://github.com/YOUR_USERNAME/REPO/releases/download/v1.0.0/MarketApp-1.0.0.exe
```

### الخيار 2: Google Drive

```
1. ارفع dist\MarketApp-1.0.0.exe إلى Google Drive
2. انقر بالزر الأيمن → مشاركة → "أي شخص لديه الرابط"
3. انسخ الرابط
4. حوّل رابط المشاركة إلى رابط تحميل مباشر:
   من: https://drive.google.com/file/d/FILE_ID/view
   إلى: https://drive.google.com/uc?export=download&id=FILE_ID
```

---

## ⚙️ إعداد Supabase (للمزامنة السحابية)

الجداول المطلوبة في Supabase (نفس بنية SQLite):

```sql
-- أنشئ هذه الجداول في Supabase SQL Editor
CREATE TABLE IF NOT EXISTS markets (
    id TEXT PRIMARY KEY,
    name TEXT, wilaya TEXT, city TEXT, manager_id TEXT,
    sync_status TEXT DEFAULT 'synced',
    updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS users (
    username TEXT PRIMARY KEY,
    password TEXT, full_name TEXT, role TEXT,
    market_id TEXT DEFAULT '', phone TEXT DEFAULT '',
    email TEXT DEFAULT '', join_status TEXT DEFAULT '',
    join_market_id TEXT DEFAULT '', is_disabled BOOLEAN DEFAULT false,
    last_login TIMESTAMPTZ, updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS products (
    id TEXT PRIMARY KEY,
    name TEXT, type TEXT, wholesaler_id TEXT, wholesaler_name TEXT,
    price NUMERIC DEFAULT 0, profit_margin NUMERIC DEFAULT 0,
    quantity INT DEFAULT 0, reserved_quantity INT DEFAULT 0,
    kg_per_box INT DEFAULT 20, box_type TEXT DEFAULT 'صندوق كبير',
    shipment_id TEXT DEFAULT '', market_id TEXT DEFAULT '',
    deleted BOOLEAN DEFAULT false, updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS orders (
    id TEXT PRIMARY KEY,
    retailer_id TEXT, retailer_name TEXT,
    wholesaler_id TEXT, wholesaler_name TEXT,
    status TEXT DEFAULT 'قيد الانتظار',
    date TEXT, created_at TIMESTAMPTZ,
    total_amount NUMERIC DEFAULT 0,
    items JSONB DEFAULT '[]',
    updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS invoices (
    id TEXT PRIMARY KEY,
    type TEXT, from_name TEXT, to_name TEXT,
    amount NUMERIC DEFAULT 0, status TEXT DEFAULT 'معلقة',
    date TEXT, related_order_id TEXT DEFAULT '',
    driver_id TEXT DEFAULT '',
    updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE IF NOT EXISTS shipments (
    id TEXT PRIMARY KEY,
    wholesaler_id TEXT, wholesaler_name TEXT,
    driver_id TEXT, driver_name TEXT, driver_phone TEXT DEFAULT '',
    unloading_cost NUMERIC DEFAULT 0, market_tax NUMERIC DEFAULT 0,
    profit_margin_per_kg NUMERIC DEFAULT 0,
    total_amount NUMERIC DEFAULT 0, driver_net NUMERIC DEFAULT 0,
    status TEXT DEFAULT 'معلقة', date TEXT,
    updated_at TIMESTAMPTZ DEFAULT now()
);
```

**ملاحظة:** قم بتفعيل Row Level Security (RLS) في Supabase لتأمين البيانات.

---

## 📋 معلومات إضافية

| العنصر | القيمة |
|--------|--------|
| قاعدة البيانات | SQLite 3.45 (محلية) |
| المزامنة | Supabase REST API |
| Java | 21 LTS |
| JavaFX | 21.0.1 |
| Log files | `AppData/MarketApp/logs/` |
| فاصل المزامنة | 60 ثانية |
| فاصل فحص الإنترنت | 30 ثانية |
