ALTER TABLE public.trend_keyword
    ADD COLUMN started_at timestamp(6);

ALTER TABLE public.trend_keyword
    ALTER COLUMN keyword TYPE varchar(255);
