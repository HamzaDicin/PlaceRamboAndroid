-- =====================================================================
-- PROPOSAL ONLY. NOT APPLIED. Needs the owner's approval before it is run.
-- Target: the website's Supabase project (same database as placerambo.vercel.app).
--
-- Why: deleting files through the Storage API needs a SELECT policy as well as a
-- DELETE policy on storage.objects (Storage deletes "returning" the rows it can see).
-- The bucket has "users delete own images" and "admins delete listing images", but no
-- SELECT policy, so every delete call answers 200 and removes nothing.
-- Found by the app's live test (2026-12-08): ads were deleted, their photos stayed.
-- Effect today: photos of deleted ads, and photos removed while editing, stay stored
-- forever (website and app alike), and admins cannot remove photos either.
--
-- What changes: two SELECT policies, limited to the same rows the DELETE policies allow.
-- The bucket is already public (anyone with a URL can see a photo), so this exposes
-- nothing new; it only lets an owner list/see the metadata of files in their own folder.
-- Not changed: data, other tables, the INSERT/DELETE policies.
-- Rollback: drop the two policies.
-- =====================================================================

drop policy if exists "users read own images" on storage.objects;
create policy "users read own images" on storage.objects
  for select to authenticated
  using (bucket_id = 'listing-images' and (storage.foldername(name))[1] = (select auth.uid())::text);

drop policy if exists "admins read listing images" on storage.objects;
create policy "admins read listing images" on storage.objects
  for select to authenticated
  using (bucket_id = 'listing-images' and (select public.is_admin()));
