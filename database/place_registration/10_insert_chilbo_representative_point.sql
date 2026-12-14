-- REVIEW DRAFT ONLY. Design point adopted; SQL execution is NOT approved.
-- Dedicated forest_agent database only. Preserve the existing real/sample rows.
-- Map representative point: Chilbo summit signpost, not a route destination.
-- Do not add this file to an automatic schema/seed runner.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';
DO $$
BEGIN
  IF current_database() <> 'forest_agent' THEN
    RAISE EXCEPTION 'Expected dedicated forest_agent database';
  END IF;
  IF to_regclass('public.forests') IS NULL THEN
    RAISE EXCEPTION 'Expected existing public.forests';
  END IF;
END $$;
LOCK TABLE public.forests IN SHARE ROW EXCLUSIVE MODE;
DO $$
BEGIN
  -- Last verified baseline, not a claim that the current DB was inspected.
  -- Stop on any difference; do not delete rows or weaken these conditions.
  IF (SELECT count(*) FROM public.forests WHERE is_sample = false) <> 2 THEN
    RAISE EXCEPTION 'Expected exactly two existing real places; review current state';
  END IF;
  IF NOT EXISTS (
    SELECT 1 FROM public.forests
    WHERE id = 1 AND name = '광교산 산림욕장' AND is_sample = false
      AND latitude = 37.3014583000::double precision
      AND longitude = 127.0236043000::double precision
  ) OR NOT EXISTS (
    SELECT 1 FROM public.forests
    WHERE id = 2 AND name = '노적봉공원' AND is_sample = false
      AND latitude = 37.3203400252::double precision
      AND longitude = 126.8524196293::double precision
  ) THEN
    RAISE EXCEPTION 'Existing real place identity or coordinates differ; review before insert';
  END IF;
  IF EXISTS (
    SELECT 1 FROM public.forests
    WHERE is_sample = false AND (
      name ILIKE '%칠보%'
      OR source_url = 'https://www.google.com/maps/d/viewer?mid=1JMjjwovscyIrdd_oKKLZ9YQMtgJA254&usp=sharing'
      OR (latitude = 37.260598::double precision AND longitude = 126.932081::double precision)
    )
  ) THEN
    RAISE EXCEPTION 'Possible existing Chilbo record; inspect instead of retrying';
  END IF;
END $$;
-- Let the existing identity/default assign id and created_at.
-- Address, operating information and source update time remain unknown.
INSERT INTO public.forests
  (name, address, latitude, longitude, operating_info, source_url, source_updated_at, is_sample)
VALUES
  ('칠보산', NULL, 37.260598, 126.932081, NULL,
   'https://www.google.com/maps/d/viewer?mid=1JMjjwovscyIrdd_oKKLZ9YQMtgJA254&usp=sharing',
   NULL, false);
DO $$
BEGIN
  IF (SELECT count(*) FROM public.forests WHERE is_sample = false) <> 3
    OR (SELECT count(*) FROM public.forests
        WHERE name = '칠보산' AND is_sample = false
          AND latitude = 37.260598::double precision
          AND longitude = 126.932081::double precision
          AND address IS NULL AND operating_info IS NULL AND source_updated_at IS NULL
          AND source_url = 'https://www.google.com/maps/d/viewer?mid=1JMjjwovscyIrdd_oKKLZ9YQMtgJA254&usp=sharing') <> 1 THEN
    RAISE EXCEPTION 'Unexpected Chilbo insert result; rollback and inspect';
  END IF;
END $$;
-- This result is provisional until COMMIT succeeds and a new connection reads it.
SELECT id, name, address, latitude, longitude, operating_info, source_url, source_updated_at, is_sample, created_at
FROM public.forests
WHERE name = '칠보산' AND is_sample = false;
COMMIT;
