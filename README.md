# Ouroboros

**A snake that shows up when you scroll too long.**

[![Ouroboros: Scrolling too long? Meet the snake](docs/images/cover.jpg)](https://www.youtube.com/watch?v=3VkUqEwM-j8)

[Watch the video](https://www.youtube.com/watch?v=3VkUqEwM-j8) · [Website](https://ouroboros-snake.vercel.app) · [Download the APK (105 MB)](https://ouroboros-snake.vercel.app/ouroboros.apk) · [Devfolio](https://devfolio.co/projects/ouroboros-c23d)

Ouroboros is an Android app. When you scroll a feed for too long, a snake comes onto your screen, curls into a circle and bites its own tail. It does not block the app, and your messages still arrive.

Built for the Longevity track of the ETHChiangmai & Longevity Hackathon 2026.

## What it does

- **Times non-stop scrolling** in Instagram, Facebook and TikTok, even when you watch a clip without swiping. Instagram direct messages do not count.
- **Shows the snake at your limit:** 30, 60, 90 or 120 minutes. You can then leave the app, play a 30-second focus game or keep scrolling.
- **Shows your day and week:** the snake on the home screen looks more tired as your scrolling time grows, and charts show the last 7 days of scrolling and focus scores.
- **Sorts notifications** into work, play or unsure with a 33 KB model that runs on the phone. It can hide the ones it is very sure are play. Both are optional, and hiding is off by default.

![Three screens: your day, your week, and work or play notifications](docs/images/screens-day.jpg)

## Your data stays on your phone

- The app has no `INTERNET` permission and no server. [`PrivacyTest`](app/src/test/java/com/ouroboros/app/PrivacyTest.kt) fails if the app or any library adds that permission, or if backup is turned on.
- It does not store or log the text on your screen or in your notifications.
- You can share only the facts you pick, export everything as CSV, or delete it.

![Three screens: pick a snake, keep your data, share what you pick](docs/images/screens-data.jpg)

## Try it

You need Android 8.0 or newer.

1. Install the [APK](https://ouroboros-snake.vercel.app/ouroboros.apk).
2. Open Ouroboros and follow the button to turn on its Accessibility service. This is how it notices scrolling.
3. If Android 13 or newer blocks the switch, go to Settings > Apps > Ouroboros > ⋮ > **Allow restricted settings**, then try again.
4. To see the snake quickly, turn on **Demo mode** in the app's Settings. It then appears after 30 seconds of scrolling.

On Xiaomi, Oppo, Realme and vivo phones, also turn off battery optimization for the app. Some banking apps warn about any app that uses Accessibility; the pause button on the home screen turns the service off.

## How it works

| Step | Code |
|---|---|
| Receive scroll events from the supported feed apps | [`ScrollWatcherService.kt`](app/src/main/java/com/ouroboros/app/ScrollWatcherService.kt) |
| Leave out chat screens | [`FeedClassifier.kt`](app/src/main/java/com/ouroboros/app/FeedClassifier.kt) |
| Count continuous time, not the number of events | [`SessionTracker.kt`](app/src/main/java/com/ouroboros/app/SessionTracker.kt) |
| Draw the snake over the feed | [`SnakeOverlay.kt`](app/src/main/java/com/ouroboros/app/SnakeOverlay.kt) |
| Save minutes on the phone (Room) | [`ScrollDatabase.kt`](app/src/main/java/com/ouroboros/app/ScrollDatabase.kt) |
| Sort notifications | [`notifai/`](app/src/main/java/notifai) |

The snake appears because of scrolling time. The AI only sorts notifications.

Built with Kotlin, Jetpack Compose, Room and DataStore.

## Build

You need JDK 21 or newer and Android SDK 37.1.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## What we have not proved yet

- This is a working prototype, not a medical product. We have not tested whether it helps people scroll less.
- The notification model was trained on AI-written messages. On 1,000 other AI-written messages it was right 85.3% of the time, unsure 9.0% and wrong 5.7%. We have tried it on only 20 real messages (17 right, 3 unsure).
- X and Reddit are in the code, but we have not tested them in the real apps.
- We have not measured battery use.

Development notes are in [docs/STATUS.md](docs/STATUS.md) (Thai).
