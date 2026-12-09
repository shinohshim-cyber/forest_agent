-- NOT EXECUTED. Approved STEP 11 policy changes for a newly created database.
BEGIN;
DO $$
BEGIN
  IF current_database() <> 'forest_agent' THEN
    RAISE EXCEPTION 'Unexpected database';
  END IF;
  IF EXISTS (SELECT 1 FROM public.chat_sessions) THEN
    RAISE EXCEPTION 'Existing sessions require a separate data review';
  END IF;
END $$;
ALTER TABLE public.visit_scores
  ADD CONSTRAINT ck_visit_scores_unsafe_null CHECK (status <> 'UNSAFE' OR score IS NULL);
ALTER TABLE public.chat_sessions
  ADD COLUMN is_sample boolean NOT NULL DEFAULT false;
COMMIT;
