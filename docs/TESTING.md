# Testing

## What runs in CI (every push)

`./gradlew lint testDebugUnitTest assembleDebug`. There are about 100 tests, all on the JVM with Robolectric, so no emulator is needed:

- **Rules and formatting**: prices, dates, filters, validation, the post draft (`PostDraftTest`), photo sizes.
- **Repositories**: every Supabase request is checked against a fake backend (`FakeSupabase`): query strings,
  request bodies, storage paths, and the mapping of error messages to the website's texts.
- **View models**: home, search (paging), ad page, sign-in, email links, my ads, posting and editing
  (guest posting, ban, guest limit with resume, edit with photo removal).
- **Screens (Compose UI tests)**: home, ad page, sign-in, account, favorites and the post wizard.
  They use the French texts from resources and check the screen-reader descriptions.

## Live test against the real backend (by hand only)

`app/src/test/java/com/placerambo/app/live/LiveBackendTest.kt` uses the app's own repositories against the
**real** Supabase project. It is skipped unless `PR_LIVE=1`:

```bash
PR_LIVE=1 ./gradlew testDebugUnitTest --tests '*LiveBackendTest*' --rerun
```

The test does this:
1. Signs in as a guest.
2. Uploads 2 resized photos and posts a `[TEST]` ad.
3. Checks that the ad is pending, marked as a guest ad, and hidden from the public while guest approval is on.
4. Pauses and resumes the ad, edits it (clearing the price and removing a photo), and adds and removes a favorite.
5. Checks the 3-ads-a-day guest limit.
6. Deletes every ad it made.

It never touches other users' data.

### Last run: 2026-12-08

Every step passed after migrations 004, 005 and 006 were applied: the removed photo is gone from storage, and at the end
the test deletes its ads, its photos and its own guest user (`delete_my_account()`). A read-only SQL check afterwards
found no test user, ad or photo left.

The two earlier runs (before 005 and 006) left the following in the project. Remove them by hand in the Supabase dashboard:

- Storage → `listing-images`, the folders `195ecd01-7fc4-4101-a966-d6fae6535ab5/` and `55728867-865d-4695-b900-5d5d71f856bf/`
  (4 test photos).
- Authentication → Users: the 2 anonymous users with those same ids. Deleting them also deletes their profile rows.

Each future run leaves one anonymous user, and two photos until migration 005 is applied.
