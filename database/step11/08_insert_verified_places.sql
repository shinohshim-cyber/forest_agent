-- PROPOSED ONLY. Requires explicit approval of these two representative points and this SQL/hash.
-- Initial target remains five places; the other three are not registered by this file.
-- Dedicated forest_agent only. No role/permission/schema/model/environment changes.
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
  IF EXISTS (SELECT 1 FROM public.forests) THEN
    RAISE EXCEPTION 'Expected empty forests; do not rerun or overwrite existing places';
  END IF;
END $$;
-- Source dates have day precision only; do not invent a source update timestamp.
-- NULL operating_info means unknown; neither place is verified open/safe.
INSERT INTO public.forests
  (name, address, latitude, longitude, operating_info, source_url, source_updated_at, is_sample)
VALUES
  ('광교산 산림욕장', '경기도 수원시 장안구 조원동 산32',
   37.3014583000, 127.0236043000, NULL,
   'https://data.gg.go.kr/portal/data/service/selectServicePage.do?infId=AEK78MSKB8I21H1AUJDP15191069&infSeq=3',
   NULL, false),
  ('노적봉공원', '경기도 안산시 상록구 성포동 산33번지',
   37.3203400252, 126.8524196293, NULL,
   'https://data.gg.go.kr/portal/data/service/selectServicePage.do?infId=4QS969262YM8X8SU2HT912679931&infSeq=1',
   NULL, false)
RETURNING id, name, latitude, longitude, is_sample;
COMMIT;
