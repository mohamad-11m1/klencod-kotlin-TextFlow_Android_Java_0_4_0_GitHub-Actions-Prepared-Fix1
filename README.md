# TextFlow — Android Java starter

هذه نسخة تأسيسية أولى لمشروع Android مستقل.

## ما الموجود
- مشروع Android Java مستقل.
- خدمة Quick Settings Tile باسم TextFlow.
- شاشة بدء وطلب موافقة MediaProjection.
- زر إغلاق واضح.
- تحذير صريح بأن التطبيقات التي تستخدم FLAG_SECURE قد تمنع التقاط الشاشة.

## ما لم يكتمل بعد
هذه ليست نسخة OCR مكتملة بعد. لم تتم إضافة محرك OCR أو واجهة تحديد الكلمات حتى الآن.
المرحلة التالية هي دمج Tesseract مع ملفات اللغة العربية والإنجليزية، ثم إنشاء طبقة تحديد نص تعتمد على صناديق الكلمات الناتجة من OCR.

## البناء
افتح المجلد في Android Studio ثم نفّذ Gradle Sync وابنِ التطبيق.
قد يحتاج Android Studio إلى تنزيل Android Gradle Plugin وAndroid SDK لأول مرة.
