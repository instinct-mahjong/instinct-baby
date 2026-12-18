# تهدئة البيبي — Baby calming app

Android app for calming a newborn (1 to 6 months): generated calm sounds and slow high-contrast motion, for a phone standing in a dark room next to the baby.

- Package: com.instinct.baby
- Signed with the same key as the camera app (certificate SHA-256 1391cfd7a300b9546e52814f0d67ac9b4badd898d5f2bd1c92198551d5352a40)
- minSdk 24, targetSdk 34, no permissions at all, no internet, no analytics

## What it does
- Three tiles: دوشة بيضا (soft white noise), نبض قلب (heartbeat), همس (breathing shush). All audio is synthesised at runtime; the app ships no audio files.
- Sound ceiling is set in code at about a fifth of full scale, because the phone sits next to a baby's head.
- Visuals: black screen, one big white disc drifting over 26 seconds, a thin ring counter-drifting over 34 seconds, a small red dot and a small white dot at slower periods. No flashes or sudden changes.
- Screen stays awake, immersive fullscreen, back button ignored; leaving needs a two-second hold in the top corner with a visible progress bar.
- Timer 5 / 10 / 15 / 30 minutes or بدون; sound fades out over the last 15 seconds.

## Build (no Gradle)
    aapt2 compile --dir res -o build/compiled/res.zip
    aapt2 link -o build/base.apk -I android.jar --manifest AndroidManifest.xml \
        build/compiled/res.zip --java build/gen --min-sdk-version 24 --target-sdk-version 34
    javac -encoding UTF-8 -source 8 -target 8 -classpath android.jar \
        -d build/classes src/com/instinct/baby/*.java build/gen/com/instinct/baby/R.java
    d8 --lib android.jar --min-api 24 --output build/dex $(find build/classes -name "*.class")
    cp build/base.apk build/app.apk && (cd build/dex && zip -q ../app.apk classes.dex)
    zipalign -f 4 build/app.apk build/app-aligned.apk
    apksigner sign --ks camera-apk-signing.keystore --ks-key-alias camera ...
