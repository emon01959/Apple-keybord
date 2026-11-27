# Apple Style Keyboard for Android

Personal Android IME starter project for Android 16 devices.

## Features in this starter
- Native Android InputMethodService
- English QWERTY and a basic Bengali character layout toggle
- Key press preview popup
- Basic haptic feedback and key tone
- Emoji insertion shortcut
- Android SpeechRecognizer voice input hook (provider/network dependent)
- Adaptive nearest-key hit testing prototype

## Known limitations
This is an initial prototype, not a finished Apple-equivalent keyboard. Bengali layout is a basic character grid, not phonetic transliteration. Voice recognition language switching is manual, and depends on the installed speech provider. GIF/stickers, full emoji browser, swipe typing, dictionary-based autocorrect, word prediction, clipboard manager, theme settings, and production-grade adaptive hitbox tuning still need implementation and device testing. No typed text is sent to this app's server (there is no app server); voice recognition is delegated to the Android speech provider.

## Build
GitHub Actions builds a debug APK on pushes to main or manual dispatch. Download it under Actions > workflow run > Artifacts.
