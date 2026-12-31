# Contributing

Thanks for your interest in improving Medicare. This is an offline, privacy-first health
tool, so a few ground rules keep it that way.

## Before you start

- **Open an issue first** for anything larger than a typo. The app has a deliberate design
  (see `ARCHITECTURE.md` and `branding/DESIGN_SYSTEM.md`) and it is worth agreeing on the
  approach before writing code.
- **Never add a network permission or dependency.** "No internet" is a feature, not an
  oversight. If a change would require it, it is out of scope.
- **Never log health data.** No medication names, doses, notes or identifiers in `Logcat`,
  crash reports or analytics. There is no analytics here and there should not be.

## Setting up

```bash
git clone https://github.com/Aminiow/Android-Medicine-Care.git
cd Android-Medicine-Care
```

Requirements: **JDK 17**, Android SDK with **platform 36** and **build-tools 37.0.0**,
Gradle 8.13 (the wrapper downloads/uses it), Android Gradle Plugin 8.13.2.

Create `local.properties` with your SDK location:

```
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
```

Then build:

```bash
./gradlew assembleDebug        # debug APK
./gradlew testDebugUnitTest    # pure-logic unit tests
./gradlew connectedDebugAndroidTest   # requires a device/emulator
```

### Release signing

`keystore/` is git-ignored and not published. To build a signed release locally:

```bash
keytool -genkeypair -v -keystore keystore/medicare-release.keystore \
  -alias medicare -keyalg RSA -keysize 2048 -validity 10000
```

Or delete the `signingConfigs` block in `app/build.gradle` for an unsigned release.

## Code conventions

- **Java + XML layouts**, Material 3 components. No Compose, no Kotlin (keeps the codebase
  uniform — discuss in an issue before proposing a change to this).
- Layers, top to bottom: `ui/` → `domain/` → `data/` → `model/`. UI never touches
  `SQLite` directly; it goes through a repository. Business rules live in `domain/`, not in
  an Activity.
- All database writes that represent a real-world action go through the repositories so the
  inventory ledger and the audit log stay consistent. Do not write a dose row by hand.
- Time is handled with `java.time` (`ZonedDateTime`, `LocalTime`). Never use
  `System.currentTimeMillis()` arithmetic for scheduling — timezone and DST correctness
  depends on it.
- Every user-visible string goes in `res/values/strings.xml`. Keep literals ASCII-safe;
  AAPT rejects raw curly quotes and em-dashes in XML string values.
- **Non-ASCII files (Persian strings) must be edited with an editor that preserves UTF-8.**
  Round-tripping them through a shell pipeline corrupts them irreversibly.

## Tests

Add or update tests with any change to `domain/` or `data/`:

- Pure logic (state machine, password hashing, schedule math) → **unit test** under
  `src/test/java`. These must run without a device.
- Anything touching SQLite or `Context` → **instrumentation test** under
  `src/androidTest/java`.

Run both before opening a PR and report the results.

## Pull requests

- One focused change per PR.
- Describe *what* and *why*; link the issue.
- Include a screenshot or short recording for any UI change — both light and dark theme.
- Update `CHANGELOG.md` under an "Unreleased" heading.
- Match the existing visual system. If your change needs a new color, radius or type style,
  add it as a documented token in `branding/DESIGN_SYSTEM.md`, don't hard-code it.

## Medical safety

Anything that could change how a dose, interval or daily maximum is enforced needs extra
scrutiny in review. When in doubt, the app should **warn and require deliberate confirmation**
rather than silently allow or silently block.

## License note

By contributing you agree that your contribution is licensed under the
**GNU General Public License v3.0** like the rest of this project.
