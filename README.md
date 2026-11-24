# JARVIS - Android AI Assistant (Creator: Nikhil Kumar Shukla)
Mobile-only workflow: Termux (code) -> GitHub -> GitHub Actions (cloud APK build) -> install on phone.
Stack: Kotlin native app, Claude API (brain + web research), Picovoice Porcupine (wake word),
Android SpeechRecognizer/TextToSpeech (voice), SQLite (memory), Foreground Service, NotificationListener, AccessibilityService, Telecom/SMS APIs.

## Folder structure
```
jarvis/
  settings.gradle.kts, build.gradle.kts, gradle.properties
  .github/workflows/build.yml        <- cloud APK build
  scripts/setup_termux.sh, push.sh
  app/build.gradle.kts
  app/src/main/AndroidManifest.xml   <- permissions + services
  app/src/main/assets/hey-jarvis.ppn <- YOU add this (custom wake word)
  app/src/main/res/values/strings.xml, res/xml/accessibility_config.xml
  app/src/main/java/com/nikhil/jarvis/
    Identity.kt  fixed creator identity + exact answer
    Prefs.kt     encrypted settings / API keys
    Memory.kt    SQLite: facts, chat log, usage stats
    Brain.kt     Claude API (chat, analysis, web research with sources)
    Speech.kt    STT + TTS (Hindi/English/Hinglish)
    WakeWord.kt  Porcupine "Hey Jarvis"
    JarvisService.kt  foreground mic service, wake->listen->reply loop
    Router.kt    command engine (apps, flashlight, calls, SMS, nav, memory...)
    JarvisNotificationListener.kt + NotifStore.kt  notifications, OTP/bank alerts, reply
    JarvisAccessibilityService.kt  back/home/scroll/tap/type
    CallReceiver.kt  caller ID announcement
    BootReceiver.kt  restart reminder notification
    MainActivity.kt  setup screen
```

## A) Termux setup (phone par)
1. F-Droid se Termux install karo (Play Store wala nahi).
2. Project zip Downloads mein rakho, phir Termux mein:
```
termux-setup-storage
cd ~ && cp ~/storage/downloads/jarvis-project.zip . && unzip -o jarvis-project.zip && cd jarvis
bash scripts/setup_termux.sh
```
3. github.com par free account banao, naya PUBLIC repo `jarvis` banao (public = free Actions minutes).
4. GitHub > Settings > Developer settings > Personal access tokens (classic) > scope `repo` + `workflow` wala token banao.
5. Termux mein (apna USER aur TOKEN daalo):
```
git init
git remote add origin https://TOKEN@github.com/USER/jarvis.git
bash scripts/push.sh "first commit"
```
6. GitHub repo > Actions tab > "Build JARVIS APK" green hone ka wait (5-10 min). Fail ho to log ka screenshot ChatGPT/Claude ko do.
7. Green run kholo > neeche Artifacts > jarvis-debug-apk download > zip extract > app-debug.apk install (Install unknown apps allow).

## B) API keys
- Claude: console.anthropic.com > API Keys > Create key (billing chahiye). Model change karna ho to code mein Prefs "model" ya Brain.DEFAULT_MODEL.
- Picovoice: console.picovoice.ai > free AccessKey copy.
- "Hey Jarvis" exact phrase: Picovoice Console > Porcupine > Train custom wake word "Hey Jarvis", language English, platform Android > download .ppn > rename `hey-jarvis.ppn` > Termux se `cp ~/storage/downloads/hey-jarvis.ppn app/src/main/assets/` > `bash scripts/push.sh "add wake word"` > naya APK. Bina .ppn ke built-in "Jarvis" chalega.
- Keys sirf app ke andar (EncryptedSharedPreferences) save hoti hain; GitHub par kabhi nahi jaati.

## C) Permissions (app ke buttons se)
1. Basic permissions allow (mic, call, contacts, SMS, call log, notifications).
2. Notification access on. 3. Accessibility > JARVIS Screen Control on.
   Android 13+ par sideloaded app ke liye greyed ho to: Settings > Apps > JARVIS > top-right 3 dots > "Allow restricted settings", phir dobara try.
4. Display over other apps allow (background se app kholne ke liye zaroori).
5. Battery optimization hatao (+ Xiaomi/Oppo/Vivo/Samsung par Autostart / "Unrestricted battery" bhi on karo).
6. Keys save karke Start JARVIS.

## D) Test (pehle text box se, phir voice se)
flashlight on | open whatsapp | youtube pe arijit singh chalao | volume badhao | wifi on karo |
yaad rakho ki mera birthday 5 may hai | tumhe kya yaad hai | who created you | rahul ko call karo |
reply that I will come in 20 minutes | read my latest message | latest news about AI | back / home / scroll down |
stop listening. Phir screen off karke "Hey Jarvis" bolo.

## E) Feature status (sachchai)
IMPLEMENTED (code likha hai; device par aapko test karna hai):
- Fixed creator identity (local rule, LLM par depend nahi) | Claude chat + friend personality + analysis (prompt-based)
- Persistent memory (SQLite facts/log/stats), remember/forget/delete-all, memory UI button
- Flashlight, volume, open any installed app, settings screens, Wi-Fi/Bluetooth panels
- Foreground service, notification with Stop button, mic stop, encrypted keys
- Confirmation (haan/nahi) before call, SMS, notification reply, memory wipe
- Notification monitoring, OTP/bank/UPI/VIP-keyword alerts (content sirf "alert padho" par bolta hai; sensitive text Claude ko nahi jaata)
- Read latest message aloud, summarize messages, reply to WhatsApp/SMS via notification reply action
- Internet research with source names (Claude web search tool)
PARTIAL (kaam karta hai par limits ke saath):
- Wake word: asli on-device, par Picovoice key chahiye; exact "Hey Jarvis" ke liye custom .ppn (free plan ke custom models ki validity limited ho sakti hai)
- Screen-off: foreground mic service + wake lock se; OEM (Xiaomi/Oppo/Vivo etc.) kabhi kill karte hain
- Hinglish: ek time par ek STT language (hi-IN ya en-IN); button se badlo. Hindi TTS awaaz phone ke installed voices par nirbhar
- Call answer/end: ANSWER_PHONE_CALLS permission se, kai phones par kaam; kuch par nahi
- Caller ID bolna: READ_CALL_LOG + READ_CONTACTS ke saath
- YouTube autoplay: search khulta hai, pehla video tap best-effort
- Accessibility navigation: back/home/scroll/tap-by-text/type
- "Learning": facts + usage stats + chat log context. Ye model retraining nahi hai.
LIMITED BY ANDROID (workaround diya, feature roadmap mein):
- Wi-Fi on/off: Android 10+ app se seedha nahi; panel khulta hai
- Boot ke baad auto mic-start: Android 14 allow nahi karta; notification aata hai, tap karo
- Service kill hone ke baad background se mic service restart Android 12+ mein bloqued; app ek baar kholna padta hai
- Interruption/barge-in: TTS ke dauran mic band rehta hai (echo se bachne ke liye)
NAHI BANA (is version mein):
- Email/Gmail (Google OAuth setup chahiye) | reminders/task list/proactive suggestions | default-dialer call screening
- Roman-script contact names vs Devanagari mismatch ho sakta hai

## F) Troubleshooting
- Actions build fail "Could not find ai.picovoice:porcupine-android:3.0.2": Maven Central par latest version dekho, app/build.gradle.kts mein badlo.
- Wake word error "AccessKey invalid": Picovoice key dobara paste karo (copy mein space na ho).
- Wake word trigger nahi: sensitivity 0.7 -> 0.85 (WakeWord.kt), mic permission, battery unrestricted.
- Awaaz samajh nahi aa rahi: Google app update, Settings > Google > Voice mein Hindi/English offline pack.
- App nahi khul raha voice se: Display over other apps on karo.
- Accessibility/Notification access greyed: "Allow restricted settings" (upar C-3).
- git push "Authentication failed": token mein repo+workflow scope, remote URL mein TOKEN sahi.
- API error 401: Claude key galat; 400/404 model: Brain.kt DEFAULT_MODEL ko apne account ke valid model par badlo.
