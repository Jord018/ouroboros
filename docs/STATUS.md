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

Coil อยู่ใน dependencies แล้ว แต่ยังไม่มีโค้ดที่เรียกใช้

ผลทดสอบ 25 ธ.ค.:
- `testDebugUnitTest` ผ่าน 4/4, `assembleDebug` ผ่าน, `lintDebug` 0 errors (4 warnings เรื่องเวอร์ชันใหม่กว่า)
- Emulator Android 16: การไถถูก log และแอปนอกรายชื่อไม่ถูก log ทดสอบด้วยแอปจำลองที่ใช้ package `com.reddit.frontpage`

## ยังไม่ได้ตรวจ (ต้องใช้มือถือจริง `FeedClassifier` ตอนนี้ยังเป็นการเดาจากชื่อ)

- [ ] IG, FB, X, Reddit ตัวจริงบนมือถือเดโม: ส่ง scroll event ตอนไถ Reels ไหม ถี่แค่ไหน และ class/viewId ของหน้าฟีดกับหน้าแชตต่างกันอย่างไร
- [ ] เปิดสิทธิ์ผ่านหน้าตั้งค่าจริง (ที่ผ่านมาเปิดผ่าน adb) รวมถึง Allow restricted settings บน Android 13+

ผลจากมือถือเดโม (Realme RMX3521, Android 14) 25 ธ.ค.:
- IG และ FB ส่ง scroll event ครบ IG Reels คือ `clips_viewer_view_pager` ปัดละ 1 event และเว้นได้ถึง 28 วินาทีตอนดูคลิป
- FB ลบชื่อ viewId (ขึ้นเป็น `(name removed)`) และชื่อ class ถูกย่อ จึงแยกหน้าจาก FB ด้วยชื่อไม่ได้
- IG DM (ทั้งรายชื่อและห้องแชต) คือ `android.view.View` ที่ไม่มี viewId ใช้เป็นกฎใน `FeedClassifier.kt` แล้ว
- ยังไม่รู้: X และ Reddit ยังไม่ได้ทดสอบ (เจ้าของเครื่องไม่ได้ใช้)

## ต้องทำต่อ (วันเสาร์ 26 ธ.ค.)

### 1. FeedClassifier + SessionTracker + Room (เสร็จ 25 ธ.ค. เหลือจูนบนเครื่องจริง)
- [x] นับเวลาไถต่อเนื่อง เว้นไม่เกิน 45 วินาที (`SCROLL_GAP_MS`) ไม่นับหน้าแชต: `SessionTracker.kt`, `FeedClassifier.kt`
- [x] เขียนลง Room ตาราง `scroll_minute` ทุก 60 วินาทีและเมื่อหยุดไถเกิน 45 วินาที: `ScrollDatabase.kt`
- [x] เกณฑ์เวลาใน DataStore: `Settings.kt` (ยังไม่มีใครเรียกใช้ รอข้อ 2 และ 3)
- [ ] จูนคำใน `CHAT_WORDS` และ `SCROLL_GAP_MS` จาก log ของแอปจริง
- สำรอง: ถ้าแยกแชตไม่แม่น ให้นับ "อยู่ในแอปฟีด + scroll ต่อเนื่อง"

ผลทดสอบ 25 ธ.ค.: unit test 12/12 (13/13 หลังจูน), `lintDebug` 0 errors, บน emulator ไถ 79 วินาทีแล้ว Room บันทึก 79 (ทดสอบโดยเพิ่ม `com.android.settings` ในรายชื่อชั่วคราว) ยังไม่ได้ให้ `code-reviewer` ตรวจ

### 2. SnakeOverlay (โค้ดเสร็จ 25 ธ.ค. เหลือลองบน Reels จริง) สำคัญที่สุดสำหรับเดโม
- [x] ไถต่อเนื่องถึงเกณฑ์แล้วงูเดินเข้ากลางจอ ม้วนกินหาง หายไปใน 8 วินาที (ปรับช้าลงจาก 5 ตามที่ลองบนเครื่องจริง) แตะปิดได้: `SnakeOverlay.kt`
- [x] หน้าต่าง `TYPE_ACCESSIBILITY_OVERLAY` พักก่อนโผล่ซ้ำ 5 นาที (โหมดเดโม 1 นาที)
- [x] สวิตช์โหมดเดโมบนหน้า "งูพร้อมแล้ว"
- [x] ลองบนมือถือเดโมแล้ว: งูขึ้น วิ่ง และขดเป็นวง ความเร็ว 8 วินาทีพอดี แจ้งเตือนยังเข้าปกติ แตะแล้วปิดทันที
- [ ] เปลี่ยนภาพวาดชั่วคราว (วงกลมใน `SnakeView.onDraw`) เป็นไฟล์งูจากปั๊ม
- สำรอง: `SYSTEM_ALERT_WINDOW` ถ้าไม่ขึ้นทับวิดีโอ
- **ถ้า 16:00 วันเสาร์ยังไม่ขึ้นบน Reels ให้ตัดกราฟแล้วทุ่มให้ overlay**

ผลทดสอบบน emulator: ออกหลังไถ 61 วินาที (โหมดเดโม), แตะแล้วปิด, ไถต่อแล้วกลับมาหลังพัก 1 นาที

### 3. หน้าแรก (เสร็จ 25 ธ.ค.)
- [x] งูตาม Doom Level 0–4 จากนาทีไถรวมวันนี้เทียบเกณฑ์ ที่ 25/50/100/150%: `Doom.kt`, `HomeScreen.kt`
- [x] กราฟแท่ง 7 วันล่าสุดจาก Room
- [x] เลือกเกณฑ์ 30/60/90/120 นาที และโหมดเดโม (อยู่บนหน้าแรก ไม่แยกหน้าตั้งค่า)

ผลทดสอบ: unit test 19/19, lint 0 errors, ตรวจหน้าจอบน emulator ด้วยข้อมูลตัวอย่าง

UI รีวิวและปรับ 25 ธ.ค.: ธีมเขียว (`Theme.kt`), หน้าแรกเป็นการ์ด 3 ส่วน, แท่ง "วันนี้" เด่น, "น." เป็น "นาที", ปิดปุ่มเกณฑ์ตอนโหมดเดโม, overlay บอก "แตะเพื่อปิด", หน้าขอสิทธิ์มีงูและวิธีแก้ restricted settings

ภาษา: อังกฤษเป็นค่าหลัก (`values/`) ไทยอยู่ใน `values-th/` เลือกได้ที่ ตั้งค่า > แอป > Ouroboros > ภาษา (Android 13+)

มือถือเดโม: ยกเว้น battery optimization ให้แล้วผ่าน adb (เครื่องที่สองต้องตั้งเอง)

### AI แยกแจ้งเตือนงาน/เล่น
- โค้ดอยู่ใน `app/src/main/java/notifai/` โมเดล `assets/notif_model.bin` (33 KB) สคริปต์ฝึกอยู่ใน notif-ai.zip ยังไม่ได้ใส่ใน repo
- นับเป็นเล่นเฉพาะผล FUN ส่วนกฎเดิม (แอปงาน + คำสำคัญ) ใช้ตอน AI ไม่มั่นใจ: `countsAsWork()`
- นับทุกข้อความใหม่แม้แชตใช้แจ้งเตือนอันเดิม และไม่นับซ้ำเมื่อโพสต์ข้อความเดิม (`SeenMessages`) ยังไม่ได้ลองกับ LINE จริง
- นับเฉพาะแอปแชต โซเชียล และแอปงาน (`isCountedApp()`)
- วัดได้ 90.5% กับข้อความที่แต่งขึ้นเท่านั้น ยังไม่ได้วัดกับแจ้งเตือนจริง

### 4. ทดสอบและ freeze (19:00–22:00)
- [ ] ซ้อมสคริปต์เดโมเต็มรอบบนมือถือจริง รวมถึงแจ้งเตือน DM ที่ต้องเข้าตามปกติ
- [ ] วันอาทิตย์: อัดวิดีโอสำรอง และติดตั้ง APK บนเครื่องที่สอง

### ฟีเจอร์ "ถ้ามีเวลา" (ทำ 25 ธ.ค.)
- [x] มินิเกมโฟกัส 30 วินาที ชวนเล่นหลังงูม้วนเสร็จ (การ์ดหายเองใน 6 วินาที) และเก็บคะแนนสูงสุดรายวัน: `GameActivity.kt`
- [x] นับแจ้งเตือนงาน/อื่นๆ ต้องอนุญาตเอง: `NotificationCounter.kt` อ่านอย่างเดียว ไม่เก็บหรือ log ข้อความ ไม่แตะแจ้งเตือน
- [x] ส่งออก CSV ผ่านตัวเลือกไฟล์ของระบบ (ไม่ขอสิทธิ์ storage)
- [ ] Lottie/Rive: รอไฟล์อนิเมชันจากฝั่งมาสคอต
- บน emulator ตรวจแล้วทั้ง 3 อย่าง ยังไม่ได้ตรวจบนมือถือเดโม

## ยังไม่ได้ตัดสินใจ (แผนไม่ได้ระบุ)

- ไฟล์งูจากฝั่งมาสคอต (ปั๊ม) จะเป็น PNG เฟรมหรือ animated WebP/GIF

## ข้อควรรู้ตอนพัฒนา

- เปิดงูกลับโดยไม่เข้าเมนู: ใช้ทางลัดการเข้าถึงของ Android (ยังไม่ได้ลองบนมือถือเดโม) ตัดสินใจไม่ใช้ `WRITE_SECURE_SETTINGS` เพราะผู้ใช้ทั่วไปมอบให้ไม่ได้ และขัดกับจุดขายเรื่องความเป็นส่วนตัว
- แอปธนาคารขึ้นว่า "ตรวจพบแอปที่ไม่ปลอดภัย" เมื่อบริการการเข้าถึงของเราเปิดอยู่ (เจอบนมือถือเดโม) แก้ด้วยปุ่มหยุดพักบนหน้าแรก (`ScrollWatcherService.pause()`) ยืนยันบนมือถือแล้วว่ากดแล้วเข้าแอปธนาคารได้ ห้ามตั้ง `isAccessibilityTool` เพื่อหลบการตรวจ
- `TYPE_VIEW_SCROLLED` ยิงตอนเปิดหน้าได้เองแม้ผู้ใช้ไม่ได้ปัด อย่านับ event เดียวเป็นการไถ
- การปัดหนึ่งครั้งยิงหลาย event (ปัด 3 ครั้งได้ 30 event) ให้นับเวลา ไม่ใช่จำนวน event
- Reels ที่ดูคลิปยาวอาจเว้น scroll เกิน 20 วินาที ให้เช็กตอนจูน
- การใช้ Compose ในหน้าต่าง overlay จาก service ต้องผูก lifecycle และ saved state owner เอง
- `lifecycle-viewmodel-compose`, `navigation-compose` และ `coroutines-test` ยังไม่ได้ใส่ เพิ่มเมื่อใช้จริง

เครื่อง dev (`ken98`) ต้องแก้ environment ก่อนรัน Gradle: `ANDROID_HOME` ชี้สูงไปหนึ่งชั้น และ `PATH` มี `"` เกินที่ Tailscale ทำให้ test JVM ไม่ขึ้น

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"; $env:PATH = $env:PATH.Replace('"','')
```

เครื่องนี้มี AVD `Pixel7_x86_64` (1440×3120, ไม่มี FakeFeed) ส่วนข้อมูลข้างล่างมาจากเครื่องที่ใช้ตอน set up

ทดสอบบน emulator (AVD `Pixel_API36` จอ **320×640** พิกัดปัดต้องอยู่ในจอ):

```
adb shell settings put secure enabled_accessibility_services com.ouroboros.app/com.ouroboros.app.ScrollWatcherService
adb shell settings put secure accessibility_enabled 1
adb shell input swipe 160 500 160 150 200
adb logcat -s ScrollWatcher:D
```

- emulator ไม่มีแอปฟีดจริง แต่ลงแอปจำลอง "FakeFeed" (`com.reddit.frontpage`) ค้างไว้ ต้องถอนก่อนถ้าจะลง Reddit จริง ซอร์สไม่ได้อยู่ใน repo
- อย่าใช้ `uiautomator dump` ระหว่างทดสอบ service เพราะมันพัก accessibility service ตัวอื่นชั่วคราว ใช้ screenshot แทน
