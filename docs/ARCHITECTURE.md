# Architecture

## Layers

```
ui/        Compose screens + ViewModels (one per screen), navigation, theme, shared components
domain/    plain Kotlin: catalogue (categories, cities, options), formatting, validation, filters
data/      repositories (the only code that talks to Supabase), serializable models, paging sources
di/        Hilt modules: one OkHttp client, the Supabase client, Coil's image loader
core/      configuration (BuildConfig), language selection
```

MVVM: a screen observes `StateFlow<UiState>` from its ViewModel; the ViewModel calls repositories; repositories
call supabase-kt. Nothing above `data/` knows about Supabase, so features such as chat or push notifications can
be added as new repositories and screens without touching the existing ones.

## Same behaviour as the website

The website's `js/data.js` is the reference. Every repository method copies one function there: same tables,
same filters, same select (`*, seller:profiles!listings_user_id_fkey(full_name, created_at, is_verified)`),
same RPCs (`get_my_profile`, `is_admin`, `increment_views`, `current_user_banned`), same storage path
(`listing-images/{user_id}/{timestamp}-{random}.jpg`). The mapping table is in [PLAN.md](PLAN.md#3-repository-methods--jsdatajs).

The categories, their deal types and attribute fields, the 7 cities and the option values are copied from
`js/i18n.js` into `domain/Catalog.kt`; their names come from string resources generated from the same file.

## Languages and right-to-left

- `values/` is French (the website's default), plus `values-en`, `values-ar`, `values-so`.
- `strings_web.xml` is generated from the website by `tools/i18n-to-android.mjs`; `strings_app.xml` holds the few
  texts the website does not have.
- The language is switched inside the app with the per-app language API (AppCompat), stored by the system on
  Android 13+ and by AppCompat on older versions. Without a choice the app follows the phone's language and falls
  back to French, like the website.
- Arabic is fully right to left: Compose mirrors layouts, and direction icons use the `AutoMirrored` set.

## Email links

The Supabase email templates link to `https://placerampo.vercel.app/confirm.html?token_hash=…&type=…`.
The app declares an App Link for `/confirm.html` on both website domains. When the website serves
`/.well-known/assetlinks.json` with the app's signing certificate fingerprint, Android opens these links in the
app, which verifies the token like `js/confirm.js`. Until then, links open the website, which already handles
them. (Email confirmation is currently turned off in the project, so sign-up does not depend on it.)

## Slow networks and small phones

- One OkHttp client with an HTTP cache; Coil image disk cache (150 MB) and memory cache.
- Lists use Paging 3 with Supabase range queries (20 ads a page); nothing loads every ad at once.
- Photos are resized to 1400 px and JPEG 0.82 before upload, like the website.
- Release builds are shrunk with R8 (code and resources) and contain only the four app languages.
