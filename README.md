# Ouroboros

แอป Android ที่ให้งูกินหางโผล่มาเตือนเมื่อไถฟีดนานเกินไป โดยไม่บล็อกแอปและไม่ตัดแจ้งเตือน
ข้อมูลอยู่ในเครื่องเท่านั้น แอปไม่ขอสิทธิ์ `INTERNET` (มี `PrivacyTest` คุมไว้)

## Build

เปิดโฟลเดอร์นี้ด้วย Android Studio หรือรัน (ต้องมี Android SDK 37.1 และ JDK 21 ขึ้นไป):

```
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## เปิดใช้บนมือถือ

1. Android 13+ ที่ติดตั้งจาก APK: ตั้งค่า > แอป > Ouroboros > เมนู ⋮ > **Allow restricted settings**
2. เปิดแอป กดปุ่ม "เปิดการตั้งค่าการเข้าถึง" แล้วเปิด Ouroboros
3. Xiaomi/Oppo/vivo: ปิด battery optimization ให้แอปนี้

ดู event การไถ: `adb logcat -s ScrollWatcher:D`

## สถานะ

- [x] โปรเจกต์ Compose, หน้าขอสิทธิ์, `ScrollWatcherService` log ชื่อแอปและ scroll
- [ ] FeedClassifier + SessionTracker + Room
- [ ] SnakeOverlay
- [ ] หน้าแรก: งูตาม Doom Level, กราฟ 7 วัน, ตั้งค่าเกณฑ์
