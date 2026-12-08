# PlaceRambo Android: plan (v1)

Source of truth: website repo `ThegreatHamza/Place-Rampo` (read-only clone). Everything below was checked in
`supabase/schema.sql`, `migrations/002`, `migrations/003`, `js/data.js`, `js/i18n.js`, `js/app.js`, `js/confirm.js`
and the email templates.

## 1. Screens (Navigation Compose, one activity)

Bottom bar, same as the web: Accueil · Chercher · Publier · Favoris · Compte.

| Route | Screen | Web equivalent |
|---|---|---|
| `home` | Search bar, popular searches (`PR_POPULAR`), 12 category tiles with counts, Featured ("À la une"), Latest ("Annonces récentes"), Property row, Vehicles row, "How it works" and safety tips. Pull to refresh. | `viewHome` |
| `search?q&category&city` | Search field, category chips, filter sheet (category, city, deal type, condition, price min/max), sort, paged grid, count, empty/error states | `viewBrowse` |
| `listing/{id}` | Gallery (pager) → full-screen zoom, badges, price, meta, details table, description, seller card, Call / WhatsApp / Favorite / Share / Report, similar ads. | `viewListing` |
| `post` | Guest-or-account choice, then 4 steps: Catégorie · Détails · Photos et prix · Contact (with preview card), result screen. | `viewPost` |
| `post/edit/{id}` | Same wizard prefilled (new feature) | none |
| `account` | Sign in / sign up / forgot password; when signed in: My ads, Favorites, Profile, change password, guest upgrade, sign out | `viewAccount`, `authModal` |
| `auth/confirm` | Handles email links (see section 5) | `confirm.html` |
| `settings` | Language, about, terms, privacy, app version | footer |

## 2. Data models (kotlinx.serialization)

- `Listing`: every `listings` column the web reads (id, user_id, category, deal_type, title, description, price: Long?,
  price_unit, negotiable, city, district, condition, attributes: JsonObject, images: List<String>, contact_phone,
  whatsapp, status, featured, views, created_at, updated_at, moderation, moderation_note, by_guest) + `seller: Seller?`.
- `Seller(full_name, created_at, is_verified)` from the embedded `profiles!listings_user_id_fkey`.
- `MyProfile` from `get_my_profile()` (id, full_name, phone, city, is_verified, is_banned, created_at).
- `PlatformSettings(require_approval, guest_requires_approval)`.
- `NewListing` / `ListingPatch` (insert/update payloads, never sending featured/views/moderation).
- Static catalogue in Kotlin (no text): `Categories` (slug, icon, allowed deals, attribute keys, uses condition, default unit)
  copied from `PR_CATEGORIES`; `Cities` from `PR_CITIES`; option lists for fuel, gearbox, propertyType, furnished,
  document, gender, jobType, condition. Names come from string resources.

## 3. Repository methods ↔ `js/data.js`

| App method | Supabase call (identical to the web) |
|---|---|
| `ListingRepository.page(filter, from, to)` | `from("listings").select(SELECT)` + `status = active` (or `in (active,sold)` for search, as the web's `includeSold`), `eq` category/city/deal_type/condition, `gte/lte price`, `in category` for Property/Vehicles rows, `eq featured`, per-word `or(title.ilike.%w%,description.ilike.%w%,district.ilike.%w%)` (max 5 words, `,()%*\` stripped), order `created_at desc` or `price asc/desc nullsLast`, `.range(from, to)` (Paging 3, 20 per page) |
| `countByCategory()` | web selects `category` of up to 5000 rows; app does the same query once (one request, cached) |
| `get(id)` | `select(SELECT).eq(id).maybeSingle()` |
| `incrementViews(id)` | `rpc("increment_views", {listing})`, once per screen opening |
| `similar(listing)` | `category = x, id <> x, status = active, limit 8` |
| `create(data, photos)` | upload each photo to `listing-images/{uid}/{epochMs}-{rand6}.jpg` (`image/jpeg`, no upsert), public URL, then `insert(...).select().single()` |
| `update(id, patch)` / `setStatus` | `update(patch).eq(id)` |
| `delete(id)` | `delete().eq(id)` then remove the ad's own photos from storage (new: the web leaves them) |
| `mine()` | `user_id = me`, all statuses, newest first |
| `AuthRepository` | `signInWith(Email)`, `signUpWith(Email){data: full_name, phone}`, `signInAnonymously(data: full_name, phone)`, `resetPasswordForEmail`, `updateUser(password)`, `signOut`, `verifyEmailOtp(token_hash, type)`, guest upgrade `updateUser(email, password)` |
| `ProfileRepository` | `rpc("get_my_profile")`, `rpc("is_admin")` (only to know; no admin UI), `rpc("current_user_banned")`, `from("profiles").update(name, phone, city)` |
| `FavoriteRepository` | `favorites.select(listing_id).eq(user_id).order(created_at desc)`, insert / delete |
| `ReportRepository` | `reports.insert(listing_id, reason ≤500, reporter_id = me or null)` |
| `SettingsRepository` | `platform_settings.select(require_approval, guest_requires_approval).maybeSingle()` |

Errors: `P0001 guest_limit` → "guestLimit" text; message containing "anonymous" → "guestDisabled"; network → friendly error + retry.
"Waiting for review" logic copied from the web: `moderation == pending && (require_approval || (by_guest && guest_requires_approval))`.

## 4. Stack

Kotlin, Compose + Material 3, Navigation Compose, Hilt, coroutines/Flow, kotlinx.serialization, supabase-kt
(auth, postgrest, storage) + Ktor OkHttp/Android engine, Coil 3 (disk cache, small thumbnails via size-limited requests),
Paging 3, DataStore, Photo Picker + camera (TakePicture into FileProvider). No Room in v1 (Coil + HTTP cache cover the
feed; can be added in phase 5 if offline home is wanted). Versions are looked up at build time in a version catalog.
minSdk 24, targetSdk 35 (current Google Play requirement for new apps; I will re-check it at build time).

## 5. Things that differ from the brief (need your decision or awareness)

1. **Email links do not use a redirect URL.** The Supabase email templates hard-code
   `https://placerampo.vercel.app/confirm.html?token_hash=…&type=…` (note: **placerampo**, with a p; your brief and
   `docs/EMAIL_SETUP.md` say placerambo). So `placerambo://auth-callback` would never be used by the emails.
   Proposal:
   - v1 default (no changes anywhere): confirmation and password reset finish on the website page, then the user signs in
     in the app. The app says so clearly.
   - Better (needs your OK, website change only, no DB change): add `/.well-known/assetlinks.json` to the website so
     Android opens `…/confirm.html?token_hash=…` links in the app. The app then calls `verifyOtp(token_hash, type)`
     exactly like `confirm.js`, and shows the "new password" form for `type=recovery`. No Supabase redirect URL needed.
   - I will still register `placerambo://auth-callback` in the app so it works if you ever switch templates to
     `{{ .ConfirmationURL }}`; then you would add that URL to Redirect URLs.
2. **Currency label**: the web shows `FDJ` in French, `DJF` in English, `فرنك` in Arabic. I'll follow the web:
   `5 900 000 FDJ` in French.
3. **Category names**: the web UI uses `PR_CAT_NAMES` from i18n.js, which differ slightly from the `categories` table
   (e.g. "Mode & vêtements" vs "Mode & Vêtements", Somali "Baabuur" vs "Baabuurta"). I'll use the i18n.js names so the
   app matches what users see on the site.
4. **Home "featured ads"**: the web has no featured section (it shows featured ads first in the hero). I'll add a
   "À la une" row (`featured = true`) as you asked, plus the web's Latest, Property and Vehicles rows.
5. **New features the web does not have** (allowed by RLS, no backend change): pause/resume, edit ad, profile city,
   guest upgrade, deleting photos with the ad, banned-user check before posting. They need new strings (listed for
   review when I add them).
6. **Guest upgrade**: `updateUser(email, password)` on the anonymous user sends a confirmation email through the
   "change email" template, which also lands on the web page (`type=email_change`, already handled by `confirm.js`).
   Existing guest ads keep `by_guest = true` (the trigger makes it permanent), so they keep following the
   guest-approval rule. That is a database rule, I won't change it.
7. **Repository**: this session is attached to `ThegreatHamza/PlaceRamboAndroid`, which already exists, is
   **public** and empty. You asked for a new private `ThegreatHamza/PlaceRambo-Android`.
8. **Network**: done. This session now runs on a personal "PlaceRambo" environment that allows the Supabase project,
   both website domains and `dl.google.com` (Android SDK).
9. **The Supabase project is paused** (status `INACTIVE` on 8 Dec 2026). The live website cannot load ads either, and I
   cannot check the schema or test against it. It has to be restored (Dashboard → project → "Restore project").
   Restoring changes no data, but it is your call: I won't do it unless you tell me to.

## 6. Phases

1. Gradle project + version catalog, theme (red/black, Readex Pro bundled), adaptive icon + splash from `img/icon.png`,
   navigation skeleton with the 5 tabs, all strings in fr/en/ar/so + RTL, per-app language (AppCompat locales +
   `locales_config.xml`), Supabase client from BuildConfig/local.properties, CI workflow (lint, unit tests, debug APK artifact).
2. Home, search + filters + Paging, ad page, similar ads, share, call/WhatsApp, report. Works signed out.
3. Auth (sign up/in/out, forgot password, email link handling), guest sign-in, guest upgrade, my ads (status, moderation,
   reason, sold/pause/resume/delete with photos), favorites, profile.
4. Post wizard (category → details → photos & price → contact), photo resize 1400 px / JPEG 0.82, per-photo progress and
   retry, reorder, guest flow, limits, result screen; edit ad.
5. Polish: states everywhere, offline banner, accessibility pass, baseline profile/R8, release workflow (signed AAB + APK
   from tag), README and docs.

Each phase ends with `./gradlew lint testDebugUnitTest assembleDebug` passing and a push. Real-backend tests use a throwaway
account and ads titled `[TEST] …`, deleted (with photos) at the end.
