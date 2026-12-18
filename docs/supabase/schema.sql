-- 拾光 · 云同步（Supabase / Postgres）
--
-- 用法：在 Supabase 控制台 → SQL Editor 里整段粘贴执行一次。
-- 可以重复执行（建表用 if not exists，策略与触发器都先 drop 再建）。
--
-- 设计要点：
-- 1. 一张 records 表存全部记录，doc 是客户端 CloudCodec 生成的 JSON（与备份文件、
--    与 Room 列都不共用，各自单独演进）。
-- 2. rev 是服务端自增序号，客户端用它做同步游标。不能用客户端时间做游标：
--    设备时钟可以随便改，改慢了会漏拉别人的记录。
-- 3. 删除靠 doc.deletedAt（墓碑）表达，不真的删行——否则离线设备下次同步会把
--    旧副本重新传上来，删掉的记录就复活了。
-- 4. 冲突：doc.updatedAt 大的赢。时间完全相同时按 doc 的文本序裁决（见 sync_push），
--    两台设备因此会收敛到同一份，不会来回互推。

-- ---------------------------------------------------------------- 记录

create sequence if not exists public.records_rev_seq;

create table if not exists public.records (
    user_id    uuid   not null default auth.uid() references auth.users (id) on delete cascade,
    id         text   not null,
    doc        jsonb  not null,
    updated_at bigint not null,
    deleted_at bigint,
    rev        bigint not null default nextval('public.records_rev_seq'),
    primary key (user_id, id)
);

create index if not exists records_user_rev_idx on public.records (user_id, rev);

-- 每次 update 都推进 rev，拉取端才能靠游标看到「后来改过的那几条」
create or replace function public.records_touch_rev() returns trigger
language plpgsql as $$
begin
    new.rev := nextval('public.records_rev_seq');
    return new;
end;
$$;

drop trigger if exists records_touch_rev on public.records;
create trigger records_touch_rev
    before update on public.records
    for each row execute function public.records_touch_rev();

-- ---------------------------------------------------------------- 推送

-- 一次推送一批，逐条判定，返回 { accepted: [id], rejected: [{ id, doc }] }。
-- 云端更新时把云端那一份放进 rejected：客户端据此采用云端版本，不会覆盖掉别人更晚的修改。
create or replace function public.sync_push(items jsonb) returns jsonb
language plpgsql security invoker set search_path = public as $$
declare
    me              uuid := auth.uid();
    item            jsonb;
    current_row     public.records;
    accepted        jsonb := '[]'::jsonb;
    rejected        jsonb := '[]'::jsonb;
    incoming_doc    jsonb;
    incoming_updated bigint;
    incoming_deleted bigint;
begin
    if me is null then
        raise exception 'not signed in' using errcode = '28000';
    end if;

    for item in select * from jsonb_array_elements(items) loop
        incoming_doc     := item -> 'doc';
        incoming_updated := coalesce((incoming_doc ->> 'updatedAt')::bigint, 0);
        incoming_deleted := (incoming_doc ->> 'deletedAt')::bigint;

        current_row := null;
        select * into current_row
        from public.records r
        where r.user_id = me and r.id = item ->> 'id'
        for update;

        if current_row.id is null then
            insert into public.records (user_id, id, doc, updated_at, deleted_at)
            values (me, item ->> 'id', incoming_doc, incoming_updated, incoming_deleted);
            accepted := accepted || to_jsonb(item ->> 'id');

        elsif current_row.updated_at < incoming_updated then
            -- 本机这一份更晚：采用它
            update public.records
            set doc = incoming_doc, updated_at = incoming_updated, deleted_at = incoming_deleted
            where user_id = me and id = item ->> 'id';
            accepted := accepted || to_jsonb(item ->> 'id');

        elsif current_row.updated_at > incoming_updated then
            -- 云端这一份更晚：拒绝，并把云端版本带回去
            rejected := rejected || jsonb_build_object('id', item ->> 'id', 'doc', current_row.doc);

        elsif current_row.doc = incoming_doc then
            -- 完全一样（例如重发同一批）：当成成功，不重复写
            accepted := accepted || to_jsonb(item ->> 'id');

        elsif (incoming_doc)::text < (current_row.doc)::text then
            -- 时间完全相同时按内容文本序裁决：两边算出的赢家一致，不会来回互推
            update public.records
            set doc = incoming_doc, updated_at = incoming_updated, deleted_at = incoming_deleted
            where user_id = me and id = item ->> 'id';
            accepted := accepted || to_jsonb(item ->> 'id');

        else
            rejected := rejected || jsonb_build_object('id', item ->> 'id', 'doc', current_row.doc);
        end if;
    end loop;

    return jsonb_build_object('accepted', accepted, 'rejected', rejected);
end;
$$;

-- ---------------------------------------------------------------- 设置

-- 外观、字号、每日提醒这类「换台手机也希望一样」的设置，一人一行。
create table if not exists public.settings (
    user_id    uuid   primary key default auth.uid() references auth.users (id) on delete cascade,
    doc        jsonb  not null,
    updated_at bigint not null
);

-- ---------------------------------------------------------------- 行级安全

alter table public.records  enable row level security;
alter table public.settings enable row level security;

drop policy if exists records_owner_select on public.records;
drop policy if exists records_owner_insert on public.records;
drop policy if exists records_owner_update on public.records;
drop policy if exists records_owner_delete on public.records;

create policy records_owner_select on public.records
    for select to authenticated using (user_id = auth.uid());
create policy records_owner_insert on public.records
    for insert to authenticated with check (user_id = auth.uid());
create policy records_owner_update on public.records
    for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy records_owner_delete on public.records
    for delete to authenticated using (user_id = auth.uid());

drop policy if exists settings_owner_select on public.settings;
drop policy if exists settings_owner_insert on public.settings;
drop policy if exists settings_owner_update on public.settings;
drop policy if exists settings_owner_delete on public.settings;

create policy settings_owner_select on public.settings
    for select to authenticated using (user_id = auth.uid());
create policy settings_owner_insert on public.settings
    for insert to authenticated with check (user_id = auth.uid());
create policy settings_owner_update on public.settings
    for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
create policy settings_owner_delete on public.settings
    for delete to authenticated using (user_id = auth.uid());

-- ---------------------------------------------------------------- 权限

revoke all on public.records, public.settings from anon;
revoke execute on function public.sync_push(jsonb) from public, anon;
grant usage on sequence public.records_rev_seq to authenticated;
grant select, insert, update, delete on public.records to authenticated;
grant select, insert, update on public.settings to authenticated;
grant execute on function public.sync_push(jsonb) to authenticated;

-- ---------------------------------------------------------------- 附件

-- 私有桶；路径固定为 {uid}/{文件名}，只有本人能读写。
insert into storage.buckets (id, name, public, file_size_limit)
values ('attachments', 'attachments', false, 20971520)
on conflict (id) do nothing;

drop policy if exists attachments_owner_select on storage.objects;
drop policy if exists attachments_owner_insert on storage.objects;
drop policy if exists attachments_owner_update on storage.objects;
drop policy if exists attachments_owner_delete on storage.objects;

create policy attachments_owner_select on storage.objects
    for select to authenticated
    using (bucket_id = 'attachments' and (storage.foldername(name))[1] = auth.uid()::text);

create policy attachments_owner_insert on storage.objects
    for insert to authenticated
    with check (bucket_id = 'attachments' and (storage.foldername(name))[1] = auth.uid()::text);

create policy attachments_owner_update on storage.objects
    for update to authenticated
    using (bucket_id = 'attachments' and (storage.foldername(name))[1] = auth.uid()::text)
    with check (bucket_id = 'attachments' and (storage.foldername(name))[1] = auth.uid()::text);

create policy attachments_owner_delete on storage.objects
    for delete to authenticated
    using (bucket_id = 'attachments' and (storage.foldername(name))[1] = auth.uid()::text);
