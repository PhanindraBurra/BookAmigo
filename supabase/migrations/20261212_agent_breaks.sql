-- Additive professional schedule breaks. Apply only after owner review.
create table if not exists public."AgentBreak" (
  "id" text primary key,
  "agentId" text not null references public."AgentProfile"("id") on delete cascade,
  "dayOfWeek" integer not null check ("dayOfWeek" between 0 and 6),
  "startTime" text not null check ("startTime" ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
  "endTime" text not null check ("endTime" ~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'),
  "createdAt" timestamptz not null default now(),
  "updatedAt" timestamptz not null default now()
);
alter table public."AgentBreak" add constraint "AgentBreak_time_order" check ("endTime" > "startTime");
create index if not exists "AgentBreak_agent_day_idx" on public."AgentBreak" ("agentId", "dayOfWeek");
revoke all on table public."AgentBreak" from anon, authenticated;
