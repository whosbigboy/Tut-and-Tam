-- Автозапрос отзыва: сервер сам приглашает группу оставить отзыв после окончания тура.
alter table tours add column if not exists feedback_requested_at timestamp with time zone;

create index if not exists idx_tours_finish on tours (finish_date);
