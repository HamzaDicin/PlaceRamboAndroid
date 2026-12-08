-- =====================================================================
-- PROPOSAL ONLY. NOT APPLIED. Needs the owner's approval before it is run.
-- Target: the website's Supabase project (same database as placerambo.vercel.app).
--
-- Why: owners can edit their own ads (RLS "owners update listings"), and
-- protect_listing_fields() keeps the moderation state on every owner update.
-- So an ad approved once stays approved after its title, photos or price change.
-- The website gives owners no edit button, but the API allows it today; the
-- Android app now has an edit screen, which makes this path easy to use.
--
-- What changes: the same function as in 003_guest_posting.sql, plus one block.
-- When an owner changes content, moderation goes back to 'pending'.
-- Effect when approval is OFF (require_approval = false and the ad is not a
-- guest ad with guest_requires_approval = true): nothing visible, the ad stays
-- public, because "visible listings are public" shows pending ads in that case.
-- Effect when approval is ON: the edited ad is hidden until an admin approves it again.
--
-- Not changed: RLS policies, grants, any data. Rollback = re-run the function
-- from 003_guest_posting.sql.
-- =====================================================================

create or replace function public.protect_listing_fields()
returns trigger language plpgsql set search_path = '' as $$
declare
  api_user boolean := current_user in ('authenticated', 'anon');
  admin    boolean := api_user and public.is_admin();
  guest    boolean := coalesce((auth.jwt() ->> 'is_anonymous')::boolean, false);
begin
  if tg_op = 'INSERT' then
    if api_user and not admin then
      new.featured := false; new.views := 0;
      new.moderation := 'pending'; new.moderation_note := null;
      new.moderated_at := null; new.moderated_by := null;
      new.by_guest := guest;
      if guest and (select count(*) from public.listings l
                     where l.user_id = new.user_id and l.created_at > now() - interval '1 day') >= 3 then
        raise exception 'guest_limit' using errcode = 'P0001',
          hint = 'Guests can post up to 3 ads a day. Create an account to post more.';
      end if;
    end if;
    return new;
  end if;
  new.by_guest := old.by_guest;
  if api_user and not admin then
    new.featured := old.featured; new.views := old.views; new.user_id := old.user_id;
    new.moderation := old.moderation; new.moderation_note := old.moderation_note;
    new.moderated_at := old.moderated_at; new.moderated_by := old.moderated_by;
    -- NEW: an owner who changes what buyers see sends the ad back to review.
    -- Status changes (sold / paused / active) and view counts do not.
    if (new.title, new.description, new.price, new.price_unit, new.category, new.deal_type,
        new.city, new.district, new.condition, new.attributes, new.images, new.contact_phone)
       is distinct from
       (old.title, old.description, old.price, old.price_unit, old.category, old.deal_type,
        old.city, old.district, old.condition, old.attributes, old.images, old.contact_phone) then
      new.moderation := 'pending'; new.moderation_note := null;
      new.moderated_at := null; new.moderated_by := null;
    end if;
  elsif admin then
    new.user_id := old.user_id; new.views := old.views;
    if new.moderation is distinct from old.moderation then
      new.moderated_at := now(); new.moderated_by := (select auth.uid());
      if new.moderation <> 'rejected' then new.moderation_note := null; end if;
    end if;
  end if;
  new.updated_at := now();
  return new;
end $$;
