# CAPJI MikroPrint

تطبيق أندرويد لإدارة وطباعة كروت شبكات MikroTik من الهاتف، بدون سيرفر خارجي.

## هيكل المشروع

```
CAPJI-MikroPrint/
├── .github/workflows/android.yml      بناء APK والاختبارات
├── settings.gradle.kts
├── build.gradle.kts                   إصدارات الإضافات
└── app/
    ├── build.gradle.kts               الاعتماديات
    └── src/
        ├── main/java/com/capji/mikroprint/
        │   ├── MainActivity.kt
        │   ├── MikroPrintApp.kt       حقن الاعتماديات
        │   ├── data/
        │   │   ├── local/             Room + كلمات المرور المشفرة
        │   │   ├── remote/mikrotik/   عميل API وأوامر RouterOS
        │   │   └── repository/
        │   ├── domain/
        │   │   ├── model/
        │   │   └── repository/
        │   └── presentation/
        │       ├── theme/
        │       └── dashboard/         الشاشة الرئيسية و ViewModel
        └── test/                      اختبارات البروتوكول
```

المراحل القادمة تضيف: `presentation/generator`، `presentation/studio`، `presentation/ledger`، و `data/print` (PDF و ESC/POS).

## تنزيل التطبيق

تبويب **Actions** ← آخر تشغيل ناجح ← **CAPJI-MikroPrint-debug** من أسفل الصفحة.

## إعداد الراوتر

من Winbox: `IP > Services` ثم فعّل `api` (المنفذ 8728).

المنفذ 8728 **غير مشفر**: استخدمه داخل شبكتك المحلية فقط، ولا تفتحه على الإنترنت.

## حدود المرحلة الأولى

- الاتصال عبر API فقط (لا يدعم 80/443 ولا 8729 بعد).
- أوامر إضافة المستخدمين مكتوبة ولم تُجرّب على راوتر حقيقي.
