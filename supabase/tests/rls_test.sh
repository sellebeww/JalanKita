#!/usr/bin/env bash
# Copyright (c) 2026 Vassel Goleyu
# SPDX-License-Identifier: MIT
#
# Menguji schema.sql pada Postgres sekali pakai di Docker, tanpa menyentuh proyek Supabase.
# Skema auth/storage di bawah adalah tiruan minimal: yang diuji policy SQL, bukan Storage API.
set -euo pipefail
cd "$(dirname "$0")/.."

name="jalankita-rls-$$"
trap 'docker rm -f "$name" >/dev/null 2>&1 || true' EXIT
docker run -d --rm --name "$name" -e POSTGRES_PASSWORD=local-test postgres:16-alpine >/dev/null
# Lewat TCP: server sementara saat inisialisasi image hanya mendengarkan di socket.
for _ in $(seq 60); do
    docker exec "$name" pg_isready -q -h 127.0.0.1 -U postgres && break
    sleep 1
done
run_sql() { docker exec -i -e PGPASSWORD=local-test "$name" psql -qX -v ON_ERROR_STOP=1 -h 127.0.0.1 -U postgres; }

run_sql <<'SQL'
create role anon;
create role authenticated;
create schema auth;
create schema storage;
create table auth.users (id uuid primary key, email text, raw_user_meta_data jsonb);
create function auth.uid() returns uuid language sql stable
    as $$ select nullif(current_setting('request.jwt.claim.sub', true), '')::uuid $$;
create table storage.buckets (
    id text primary key, name text, public boolean, file_size_limit bigint, allowed_mime_types text[]);
create table storage.objects (
    id uuid primary key default gen_random_uuid(), bucket_id text, name text, unique (bucket_id, name));
alter table storage.objects enable row level security;
create function storage.foldername(name text) returns text[] language sql immutable
    as $$ select (string_to_array(name, '/'))[1:array_length(string_to_array(name, '/'), 1) - 1] $$;
grant usage on schema auth, storage, public to anon, authenticated;
grant all on storage.objects to anon, authenticated;
alter default privileges in schema public grant all on tables to anon, authenticated;
SQL

# Dua kali: skema dinyatakan idempoten.
run_sql < schema.sql 2>/dev/null
run_sql < schema.sql 2>/dev/null

run_sql <<'SQL'
\set a '''aaaaaaaa-0000-0000-0000-000000000001'''
\set b '''bbbbbbbb-0000-0000-0000-000000000002'''
insert into auth.users (id, email) values (:a, 'a@example.com'), (:b, 'b@example.com');

-- Gagal bila perintah justru diizinkan.
create function public.expect_denied(statement text) returns void language plpgsql as $$
begin
    begin
        execute statement;
    exception when insufficient_privilege then return;
    end;
    raise exception 'Seharusnya ditolak: %', statement;
end $$;
create function public.expect_rows(statement text, expected bigint) returns void language plpgsql as $$
declare actual bigint;
begin
    execute statement;
    get diagnostics actual = row_count;
    if actual <> expected then
        raise exception 'Harusnya % baris, dapat %: %', expected, actual, statement;
    end if;
end $$;

-- Warga A membuat laporan dan mengunggah foto ke foldernya sendiri.
set role authenticated;
select set_config('request.jwt.claim.sub', :a, false) \g /dev/null
insert into public.reports (id, user_id, category, latitude, longitude)
    values ('11111111-0000-0000-0000-000000000001', :a, 'POTHOLE', -6.2, 106.8);
insert into storage.objects (bucket_id, name) values ('report-images', :a || '/foto.jpg');
\o /dev/null
select expect_rows('select 1 from public.reports', 1);
select expect_rows('select 1 from public.profiles', 1);
select expect_rows('select 1 from storage.objects', 1);
select expect_rows('update storage.objects set name = name', 1);
select expect_rows($$update public.reports set description = 'lubang'$$, 1);
select expect_denied($$update public.reports set report_status = 'COMPLETED'$$);
select expect_denied('update public.reports set latitude = 0');
select expect_denied($$insert into public.reports (id, user_id, category, latitude, longitude, report_status)
    values (gen_random_uuid(), auth.uid(), 'CRACK', 0, 0, 'VERIFIED')$$);
select expect_denied($$insert into public.notifications (user_id, title, message) values (auth.uid(), 'x', 'x')$$);

-- Warga B tidak melihat atau mengubah apa pun milik A.
select set_config('request.jwt.claim.sub', :b, false);
select expect_rows('select 1 from public.reports', 0);
select expect_rows('select 1 from public.profiles', 1);
select expect_rows('select 1 from storage.objects', 0);
select expect_rows($$update public.reports set description = 'x'$$, 0);
select expect_rows('delete from storage.objects', 0);
select expect_denied($$insert into storage.objects (bucket_id, name)
    values ('report-images', 'aaaaaaaa-0000-0000-0000-000000000001/x.jpg')$$);
select expect_denied($$insert into public.reports (id, user_id, category, latitude, longitude)
    values (gen_random_uuid(), 'aaaaaaaa-0000-0000-0000-000000000001', 'CRACK', 0, 0)$$);

-- Tanpa login: tabel ditolak, daftar foto kosong.
reset role;
set role anon;
select set_config('request.jwt.claim.sub', '', false);
select expect_denied('select 1 from public.reports');
select expect_denied('select 1 from public.profiles');
select expect_denied('select 1 from public.notifications');
select expect_rows('select 1 from storage.objects', 0);

-- Perubahan status oleh pengelola memberi tahu A saja.
reset role;
update public.reports set report_status = 'VERIFIED';
set role authenticated;
select set_config('request.jwt.claim.sub', :a, false);
select expect_rows('select 1 from public.notifications', 1);
select set_config('request.jwt.claim.sub', :b, false);
select expect_rows('select 1 from public.notifications', 0);

reset role;
select expect_rows($$select 1 from storage.buckets where id = 'report-images' and not public
    and file_size_limit = 5242880 and allowed_mime_types = array['image/jpeg']$$, 1);
SQL
echo "RLS dan storage: semua pemeriksaan lulus."
