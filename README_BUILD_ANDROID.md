# راهنمای ساخت نسخه بومی اندروید — گوی‌شکن

این پروژه یک بازی کاملاً بومی اندروید با **Kotlin + Jetpack Compose + OpenGL ES 2.0** و موتور فیزیک دو‌بعدی بدون تخصیص حافظه (`FloatArray` SoA) است. هیچ WebView، HTML، JavaScript، Godot یا وابستگی اینترنتی در این پروژه وجود ندارد.

## ویژگی‌های کلیدی معماری
- **۱۰۰ مرحله قطعی و تولید‌شده با PRNG در ۱۰ پرده** (`LevelGenerator.kt`)
- **موتور فیزیک گام‌ثابت ۱/۲۴۰ ثانیه با CCD جاروبی و Spatial Hash Grid** (`PhysicsWorld.kt`)
- **رندرر OpenGL ES 2.0 با شیدرهای اختصاصی GLSL و VBO/FloatBuffer از پیش تخصیص‌یافته** (`GlesRenderer.kt`)
- **صدای رویه‌ای PCM با AudioTrack** بدون نیاز به فایل صوتی خارجی (`AudioEngine.kt`)
- **ذخیره‌سازی آفلاین پیشرفت با SharedPreferences + JSON** (`SaveManager.kt`)
- **رابط کاربری کاملاً فارسی (RTL) با فونت محلی Vazirmatn**

## دستورات ساخت

### ساخت نسخه آزمایشی (Debug APK)
```bash
./gradlew assembleDebug
```
خروجی: `app/build/outputs/apk/debug/app-debug.apk`

### ساخت نسخه نهایی (Release APK)
```bash
./gradlew assembleRelease
```
خروجی: `app/build/outputs/apk/release/app-release.apk`

### ساخت بسته انتشار گوگل‌پلی (Release AAB)
```bash
./gradlew bundleRelease
```
خروجی: `app/build/outputs/bundle/release/app-release.aab`

## امضای نسخه انتشار (Signing Config)
تنظیمات `signingConfigs` در `app/build.gradle.kts` از متغیرهای محیطی زیر می‌خواند:
- `KEYSTORE_PATH`: مسیر فایل `.jks`
- `STORE_PASSWORD`: گذرواژه Keystore
- `KEY_PASSWORD`: گذرواژه کلید با alias `upload`

برای اجرای آفلاین با امضای توسعه می‌توانید از `debugConfig` داخلی استفاده کنید.

## اجرای تست‌های واحد (JVM)
```bash
./gradlew :app:testDebugUnitTest
```
