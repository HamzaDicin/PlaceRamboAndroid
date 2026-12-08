# Status of version 1 (2026-12-08)

## Done
All 5 phases are done and CI is green. The app has:

- Home, search (filters, sort, 20 ads per page), the ad page (photos, call, WhatsApp, share, report, similar ads)
- Sign up, sign in, forgot password, email links (confirm, reset, email change), guest posting and guest upgrade
- My ads: status, moderation and its reason, edit, sold, pause and resume, delete; favorites; edit profile
- Posting in 4 steps: up to 8 photos from the gallery or the camera, resized to 1400 px as JPEG 0.82, upload
  progress and resume, the guest limit and ban messages
- 4 languages (French, English, Arabic right to left, Somali), an offline banner, large-text and screen-reader checks
- Release build with R8: about 3.6 MB APK; signed AAB and APK from a `v*` tag

## Where the app differs from the website (on purpose)
- Views are counted once per ad per session, as on the website. Search loads 20 ads at a time (the website loads 60).
- Edit, pause and resume, choosing the main photo, the camera, the ban message and the city in the profile are app-only.
- Deleting an ad also deletes its photos (needs migration 005, applied).
- Profile → "Delete my account" removes the account, its ads, their photos and its saved ads (migration 006).
- After an edit, the app says "sent for review" when the ad is now waiting for approval (migration 004).
- Guest upgrade: the app sends a confirmation email first, then asks for a password.
- After posting, the app opens the new ad with a "published" or "under review" message, as the website does.
  There is no separate result screen.

## Database changes (004, 005 and 006 applied on 2026-12-08, with your approval)
Each file in `docs/migrations-proposed/` explains why it is needed, what it changes, and how to roll it back.

| File | Why | Status |
|---|---|---|
| `004_owner_edit_rereview.sql` | An owner edit keeps the "approved" status, so approved ads can be changed without review | applied 2026-12-08 |
| `005_storage_select_own_images.sql` | Photos can't be deleted by anyone, because storage has no SELECT policy (found by the live test) | applied 2026-12-08 |
| `006_delete_my_account.sql` | Google Play requires account deletion. The app needs this function before it can offer the button | applied 2026-12-08 |

## Manual steps for you
1. Supabase: anonymous sign-ins are already ON (the live test used them). Add the redirect URL
   `placerambo://auth-callback`. This is optional; see the README.
2. Delete the 4 leftover test photos listed in `TESTING.md` (Storage, dashboard only).
3. Signing: create the upload keystore and add the 4 GitHub Secrets (README, "Release build").
4. Publish a privacy policy (draft in `PRIVACY_POLICY.md`), then set the `PRIVACY_POLICY_URL` repository variable.
5. Google Play Console:
   - Data safety form, content rating, target audience, category Shopping.
   - Store listing in French and English, screenshots, 512 px icon, 1024×500 feature graphic.
   - Account deletion: the in-app button exists (Profile → Delete my account). Play also asks for a web link or e-mail.
6. Optional: serve `/.well-known/assetlinks.json` on the website, so email links open the app.

## Not done in v1
- Admin dashboard, chat, push notifications and payments (out of scope).
- In-app account deletion (waits for 006).
- Instrumented tests on a real device or emulator. This build machine has no emulator, so every UI test runs
  with Robolectric. Check the release APK on a real phone before you publish: sign-in, posting with the camera,
  and an email link.
- Baseline profile generation (needs a device).

## Open questions
- Apply 004, 005 and 006?
- The repository is public (creating the private `PlaceRambo-Android` failed with 403). Do you want it private?
- Should the website get `assetlinks.json` and a privacy page? I need your OK to touch that repository.
- The contact e-mail for the privacy policy and for the store listing.

## Ideas for next versions
- Push notifications when an ad is approved or rejected, and saved searches with alerts
- Chat between buyer and seller, with the phone number kept private
- Featured-ad payments (D-Money / Waafi)
- Report reasons as a list; block a user
- A home-screen widget for the latest ads; share ads as images to WhatsApp
