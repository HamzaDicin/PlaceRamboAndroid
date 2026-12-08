# PlaceRambo for Android

Native Android app for [PlaceRambo](https://placerambo.vercel.app), the classifieds marketplace for Djibouti:
cars, motorcycles, bajaj, electronics, phones, homes for rent and for sale, land, fashion, home and furniture,
jobs and services.

The app uses the **same Supabase backend as the website**: accounts, ads, photos and favorites are shared.
It is available in French (default), English, Arabic (right to left) and Somali, with the same wording as the website.

- Kotlin, Jetpack Compose, Material 3, Navigation Compose (one activity)
- supabase-kt (Auth, Postgrest, Storage) on Ktor/OkHttp, Hilt, coroutines and Flow, kotlinx.serialization
- Coil 3 (disk cache), Paging 3, DataStore
- minSdk 24 (Android 7.0), targetSdk 36 (Google Play's requirement for new apps), compileSdk 37.2

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for how the code is organised and how it maps to the website,
[docs/STATUS.md](docs/STATUS.md) for what is done, the manual steps and the open questions,
[docs/TESTING.md](docs/TESTING.md) for the tests (including the live backend test), and
[docs/migrations-proposed/](docs/migrations-proposed) for database changes waiting for approval (none applied).

## Install a test build on your phone (no Android Studio needed)

1. Open the repository on GitHub → **Actions** → the latest green **CI** run.
2. Under **Artifacts**, download `placerambo-debug-N` (a zip) on your phone and open the `.apk` inside.
3. Android asks to allow installs from this source the first time: allow it, then install.

The debug build is called "PlaceRambo" with the id `com.placerambo.app.debug`, so it can sit next to the
future Play Store version.

## Build it yourself

Requirements: JDK 21 and the Android SDK (Android Studio installs both).

```bash
cp local.properties.example local.properties   # then set sdk.dir
./gradlew lint testDebugUnitTest assembleDebug # what CI runs
./gradlew installDebug                         # with a phone connected over USB (USB debugging on)
```

`local.properties` holds the Supabase URL and the **publishable** key. That key is public by design (the website
ships it too); Row Level Security in the database protects the data. Never put the service-role or secret key in
this repository or in the app. CI uses the same public values, or the repository variables `SUPABASE_URL` and
`SUPABASE_PUBLISHABLE_KEY` if you set them.

Website texts are copied, not retyped: after changing `js/i18n.js` on the website, run

```bash
node tools/i18n-to-android.mjs /path/to/Place-Rampo
```

Text that only the app needs is in `app/src/main/res/values*/strings_app.xml` (see [docs/NEW_STRINGS.md](docs/NEW_STRINGS.md)).

## Release build (signed AAB and APK)

The **Release** workflow runs when you push a tag such as `v1.0.0`. It builds a signed `.aab` for Google Play and a
signed `.apk`, attaches both to a GitHub release, and keeps the R8 mapping file.

### Create the upload keystore (once)

```bash
keytool -genkeypair -v -keystore placerambo-release.jks -alias placerambo \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 placerambo-release.jks > keystore.b64        # macOS: base64 -i placerambo-release.jks > keystore.b64
```

Keep `placerambo-release.jks` and its passwords somewhere safe (a password manager and an offline copy).
If you lose it, you cannot publish updates unless Play App Signing resets the upload key.

### GitHub Secrets (Settings → Secrets and variables → Actions → New repository secret)

| Secret | Value |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | contents of `keystore.b64` |
| `SIGNING_STORE_PASSWORD` | keystore password |
| `SIGNING_KEY_ALIAS` | `placerambo` |
| `SIGNING_KEY_PASSWORD` | key password |

Then: `git tag v1.0.0 && git push origin v1.0.0`.

To sign locally instead, create a git-ignored `keystore.properties` with `storeFile`, `storePassword`, `keyAlias`,
`keyPassword`, and run `./gradlew bundleRelease`.

## Supabase settings to change by hand

The app does not change the database. In the Supabase dashboard (project PlaceRambo):

1. **Authentication → Sign In / Providers → Anonymous sign-ins: ON** (already on: checked 2026-12-08).
   Needed for "Post without an account", exactly as on the website.
2. **Authentication → URL Configuration → Redirect URLs: add `placerambo://auth-callback`.**
   Today's email templates link to the website's `confirm.html` and ignore redirect URLs, so this only matters
   if you switch the templates to `{{ .ConfirmationURL }}` later. Adding it now does no harm.
3. Optional, website change: serve `/.well-known/assetlinks.json` (see docs/ARCHITECTURE.md, "Email links")
   so email links open the app instead of the browser.

## Google Play checklist

- Privacy policy URL (required: the app collects personal data). The website has no privacy page yet: a draft is in
  [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md). Once published, set the repository variable `PRIVACY_POLICY_URL`
  (or `privacy.url` in `local.properties`) and the app shows the link in Settings.
- Data safety form: the app collects **email address, name, phone number and photos** (provided by the user,
  linked to their account, for app functionality; ads and photos are public). Data is sent over HTTPS. Users can
  delete their ads; account deletion currently goes through support (no delete-account button in v1).
- Account deletion: Google Play requires a way to request account deletion (in-app or a web link). The in-app
  button needs `docs/migrations-proposed/006_delete_my_account.sql`; until then, a web page or support e-mail.
- Content rating questionnaire, target audience, app category (Shopping), store listing in French and English,
  screenshots, 512×512 icon and 1024×500 feature graphic.
