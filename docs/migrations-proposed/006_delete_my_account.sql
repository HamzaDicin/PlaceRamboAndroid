-- =====================================================================
-- PROPOSAL ONLY. NOT APPLIED. Needs the owner's approval before it is run.
-- Target: the website's Supabase project (same database as placerambo.vercel.app).
--
-- Why: Google Play requires apps that create accounts to let users delete their
-- account (in the app or through a web page). A user cannot delete their own row in
-- auth.users with the publishable key, so a small SECURITY DEFINER function is needed.
--
-- What it does: deletes the CALLER's own auth user, nobody else's. Existing foreign keys
-- already cascade: auth.users -> profiles -> listings -> favorites / reports on them.
-- Photos in storage are not removed by SQL; the app deletes them first through the
-- Storage API (which works once 005 is applied).
-- Admin accounts are refused, so an admin cannot lock the platform out by mistake.
-- Not changed: RLS policies, other tables. Rollback: drop the function.
-- =====================================================================

create or replace function public.delete_my_account()
returns void language plpgsql security definer set search_path = '' as $$
declare
  me uuid := (select auth.uid());
begin
  if me is null then raise exception 'not_signed_in' using errcode = '42501'; end if;
  if public.is_admin() then raise exception 'admin_account' using errcode = '42501'; end if;
  delete from auth.users where id = me;
end $$;

revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;
