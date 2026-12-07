-- HackBitsKannada Phase 2: Secure Admin Role & RLS Migration
-- Run this migration in your Supabase SQL Editor before using Admin Dashboard writes.

-- 1. Add a server-controlled role column on public.profiles
alter table public.profiles
  add column if not exists role text not null default 'learner';

alter table public.profiles
  drop constraint if exists profiles_role_check;

alter table public.profiles
  add constraint profiles_role_check check (role in ('learner', 'admin'));

-- 2. Security-definer helper for RLS checks (avoids recursive profile queries)
create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = public
as $$
  select exists (
    select 1
    from public.profiles
    where id = auth.uid()
      and role = 'admin'
  );
$$;

revoke all on function public.is_admin() from public;
grant execute on function public.is_admin() to anon, authenticated;

-- 3. Prevent regular authenticated users from elevating their own role
create or replace function public.prevent_non_admin_role_change()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is not null and not public.is_admin() then
    if tg_op = 'INSERT' then
      new.role := 'learner';
    elsif tg_op = 'UPDATE' and new.role is distinct from old.role then
      raise exception 'Only administrators can change user roles';
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_profiles_protect_role on public.profiles;
create trigger trg_profiles_protect_role
  before insert or update on public.profiles
  for each row
  execute function public.prevent_non_admin_role_change();

-- 4. Keep RLS enabled on public.resources and restrict drafts/writes to admins
alter table public.resources enable row level security;

drop policy if exists "Public can read published resources" on public.resources;
drop policy if exists "Admins can read all resources" on public.resources;
drop policy if exists "Admins can insert resources" on public.resources;
drop policy if exists "Admins can update resources" on public.resources;
drop policy if exists "Admins can delete resources" on public.resources;

create policy "Public can read published resources"
  on public.resources for select
  using (is_published = true);

create policy "Admins can read all resources"
  on public.resources for select
  to authenticated
  using (public.is_admin());

create policy "Admins can insert resources"
  on public.resources for insert
  to authenticated
  with check (public.is_admin());

create policy "Admins can update resources"
  on public.resources for update
  to authenticated
  using (public.is_admin())
  with check (public.is_admin());

create policy "Admins can delete resources"
  on public.resources for delete
  to authenticated
  using (public.is_admin());

-- 5. Keep RLS enabled on public.categories and allow admins to view all categories
alter table public.categories enable row level security;

drop policy if exists "Public can read published categories" on public.categories;
drop policy if exists "Admins can read all categories" on public.categories;

create policy "Public can read published categories"
  on public.categories for select
  using (is_published = true);

create policy "Admins can read all categories"
  on public.categories for select
  to authenticated
  using (public.is_admin());

-- 6. Promote an existing registered user to admin (replace with your admin email):
-- update public.profiles
-- set role = 'admin'
-- where email = 'admin@hackbitskannada.in';
