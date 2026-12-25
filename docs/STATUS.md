# สถานะโปรเจกต์ Ouroboros

อัปเดตล่าสุด: ศุกร์ 25 ธ.ค. 2026 · อัปเดตไฟล์นี้ทุกครั้งที่จบ phase

- **แผนเต็ม:** ไฟล์ PDF "แผนพัฒนาแอปงูกินหาง" ที่ root ของโปรเจกต์ (อยู่ในเครื่องเท่านั้น ไม่ได้ขึ้น repo)
- **Repo:** https://github.com/Jord018/ouroboros (private, branch `main`) · setup คือ commit `e801d33`
- **เส้นตาย:** feature freeze เสาร์ 26 ธ.ค. 22:00 · นำเสนออาทิตย์ 27 ธ.ค. 12:00

## กฎที่ห้ามพลาด

- ห้ามมีสิทธิ์ `INTERNET` ทั้งจากแอปและไลบรารี (ห้ามเพิ่ม `coil-network-*`) และห้ามเปิด backup มี `PrivacyTest` คุมทั้งสองเรื่อง
- ห้าม log หรือเก็บข้อความบนจอของผู้ใช้
- แอปไม่บล็อกอะไร และไม่ยุ่งกับการแจ้งเตือน
- ใช้คำว่า "Doom Level" หรือ "ระดับสมองล้า" ไม่เคลมทางการแพทย์

## เสร็จแล้ว: Phase set up (งาน Dev คืนวันศุกร์)

| ส่วน | ไฟล์ |
|---|---|
| โปรเจกต์ Kotlin + Compose, minSdk 26 | `app/build.gradle.kts`, `gradle/libs.versions.toml` |
| หน้าขอสิทธิ์ Accessibility และหน้า "งูพร้อมแล้ว" | `app/src/main/java/com/ouroboros/app/MainActivity.kt` |
| Service ที่ log ชื่อแอป, event, class, viewId และ `isWatcherEnabled()` | `app/src/main/java/com/ouroboros/app/ScrollWatcherService.kt` |
| รายชื่อแอปที่ฟังและชนิด event | `app/src/main/res/xml/scroll_watcher_service.xml` |
| Test 4 ข้อ | `app/src/test/java/com/ouroboros/app/` |

Room, KSP, DataStore และ Coil อยู่ใน dependencies แล้ว แต่ยังไม่มีโค้ดที่เรียกใช้

ผลทดสอบ 25 ธ.ค.:
- `testDebugUnitTest` ผ่าน 4/4, `assembleDebug` ผ่าน, `lintDebug` 0 errors (4 warnings เรื่องเวอร์ชันใหม่กว่า)
- Emulator Android 16: การไถถูก log และแอปนอกรายชื่อไม่ถูก log ทดสอบด้วยแอปจำลองที่ใช้ package `com.reddit.frontpage`

## ยังไม่ได้ตรวจ (ทำก่อนเขียน FeedClassifier)

- [ ] IG, FB, X, Reddit ตัวจริงบนมือถือเดโม: ส่ง scroll event ตอนไถ Reels ไหม ถี่แค่ไหน และ class/viewId ของหน้าฟีดกับหน้าแชตต่างกันอย่างไร
- [ ] เปิดสิทธิ์ผ่านหน้าตั้งค่าจริง (ที่ผ่านมาเปิดผ่าน adb) รวมถึง Allow restricted settings บน Android 13+

## ต้องทำต่อ (วันเสาร์ 26 ธ.ค.)

### 1. FeedClassifier + SessionTracker + Room (09:00–12:00)
- [ ] นับเป็นการไถเมื่อ scroll ต่อเนื่อง เว้นไม่เกิน ~20 วินาที และไม่ใช่หน้า DM/แชต (ค่าต้องจูนบนเครื่องจริง)
- [ ] สะสมวินาทีที่ไถ เขียนลง Room ทุกนาที ตาราง `scroll_minute`: วันที่, แอป, วินาที
- [ ] เก็บเกณฑ์เวลาใน DataStore: ค่าเริ่ม 60 นาที, โหมดเดโม 1 นาที
- สำรอง: ถ้าแยกแชตไม่แม่น ให้นับ "อยู่ในแอปฟีด + scroll ต่อเนื่อง"

### 2. SnakeOverlay (13:00–16:00) สำคัญที่สุดสำหรับเดโม
- [ ] ไถ**ต่อเนื่อง**ถึงเกณฑ์แล้วงูเดินเข้ากลางจอ ม้วนกินหาง แล้วหายไป ใน ~5 วินาที แตะปิดได้
- [ ] ใช้หน้าต่าง `TYPE_ACCESSIBILITY_OVERLAY` จาก `ScrollWatcherService` และพักก่อนแสดงซ้ำ
- สำรอง: `SYSTEM_ALERT_WINDOW` ถ้าไม่ขึ้นทับวิดีโอ, ภาพนิ่ง + การเคลื่อนไหวจาก Compose ถ้าไฟล์งูมาไม่ทัน
- **ถ้า 16:00 ยังไม่ขึ้นบน Reels ให้ตัดกราฟแล้วทุ่มให้ overlay**

### 3. หน้าแรก (16:00–19:00)
- [ ] งูตาม Doom Level 0–4 คิดจากนาทีไถ**รวมวันนี้**เทียบเกณฑ์: ไถน้อยงูยาวสดชื่น ไถมากงูสั้นและเหนื่อย
- [ ] กราฟแท่ง 7 วันล่าสุดจาก Room วาดด้วย Compose Canvas
- [ ] หน้าตั้งค่าเกณฑ์

### 4. ทดสอบและ freeze (19:00–22:00)
- [ ] ซ้อมสคริปต์เดโมเต็มรอบบนมือถือจริง รวมถึงแจ้งเตือน DM ที่ต้องเข้าตามปกติ
- [ ] วันอาทิตย์: อัดวิดีโอสำรอง และติดตั้ง APK บนเครื่องที่สอง

ทำเมื่อของหลักนิ่งแล้วเท่านั้น: มินิเกม 30 วินาที, แยกแจ้งเตือนงาน/เล่น, ส่งออก CSV, Lottie/Rive

## ยังไม่ได้ตัดสินใจ (แผนไม่ได้ระบุ)

- ช่วงแบ่ง Doom Level 0–4 เป็นกี่ % ของเกณฑ์
- พักนานเท่าไรก่อนงูโผล่ซ้ำ
- ไฟล์งูจากฝั่งมาสคอต (ปั๊ม) จะเป็น PNG เฟรมหรือ animated WebP/GIF

## ข้อควรรู้ตอนพัฒนา

- `TYPE_VIEW_SCROLLED` ยิงตอนเปิดหน้าได้เองแม้ผู้ใช้ไม่ได้ปัด อย่านับ event เดียวเป็นการไถ
- การปัดหนึ่งครั้งยิงหลาย event (ปัด 3 ครั้งได้ 30 event) ให้นับเวลา ไม่ใช่จำนวน event
- Reels ที่ดูคลิปยาวอาจเว้น scroll เกิน 20 วินาที ให้เช็กตอนจูน
- การใช้ Compose ในหน้าต่าง overlay จาก service ต้องผูก lifecycle และ saved state owner เอง
- `lifecycle-viewmodel-compose`, `navigation-compose` และ `coroutines-test` ยังไม่ได้ใส่ เพิ่มเมื่อใช้จริง

ทดสอบบน emulator (AVD `Pixel_API36` จอ **320×640** พิกัดปัดต้องอยู่ในจอ):

```
adb shell settings put secure enabled_accessibility_services com.ouroboros.app/com.ouroboros.app.ScrollWatcherService
adb shell settings put secure accessibility_enabled 1
adb shell input swipe 160 500 160 150 200
adb logcat -s ScrollWatcher:D
```

- emulator ไม่มีแอปฟีดจริง แต่ลงแอปจำลอง "FakeFeed" (`com.reddit.frontpage`) ค้างไว้ ต้องถอนก่อนถ้าจะลง Reddit จริง ซอร์สไม่ได้อยู่ใน repo
- อย่าใช้ `uiautomator dump` ระหว่างทดสอบ service เพราะมันพัก accessibility service ตัวอื่นชั่วคราว ใช้ screenshot แทน
