-- PROPOSED ONLY. Not executed. Requires separate approval of this file/hash and sample mapping.
-- Seven fictional sample rows only. Never rerun, replace real records, or approve the research model.
BEGIN;
SET LOCAL lock_timeout = '5s';
SET LOCAL statement_timeout = '30s';
DO $$
BEGIN
  IF current_database() <> 'forest_agent' THEN
    RAISE EXCEPTION 'Expected dedicated forest_agent database';
  END IF;
  IF to_regclass('public.forests') IS NULL OR to_regclass('public.forest_species') IS NULL
     OR to_regclass('public.weather_forecasts') IS NULL OR to_regclass('public.air_quality') IS NULL THEN
    RAISE EXCEPTION 'Expected existing STEP11 schema';
  END IF;
END $$;
LOCK TABLE public.forests, public.forest_species, public.weather_forecasts, public.air_quality
  IN SHARE ROW EXCLUSIVE MODE;
DO $$
BEGIN
  IF (SELECT count(*) FROM public.forests WHERE NOT is_sample) <> 2
     OR (SELECT count(*) FROM public.forests WHERE id IN (1,2) AND NOT is_sample) <> 2 THEN
    RAISE EXCEPTION 'Expected the two registered real forests; review changed state before proceeding';
  END IF;
  IF EXISTS (SELECT 1 FROM public.forests WHERE is_sample)
     OR EXISTS (SELECT 1 FROM public.weather_forecasts WHERE is_sample)
     OR EXISTS (SELECT 1 FROM public.air_quality WHERE is_sample) THEN
    RAISE EXCEPTION 'Expected no existing sample source data; do not rerun or merge';
  END IF;
  IF EXISTS (SELECT 1 FROM public.forests WHERE id=900001)
     OR EXISTS (SELECT 1 FROM public.forest_species WHERE id IN (900301,900302))
     OR EXISTS (SELECT 1 FROM public.weather_forecasts WHERE id IN (900101,900102,900103))
     OR EXISTS (SELECT 1 FROM public.air_quality WHERE id=900201) THEN
    RAISE EXCEPTION 'Proposed sample identifiers already occupied';
  END IF;
  IF (SELECT count(*) FROM public.phytoncide_models) <> 1 THEN
    RAISE EXCEPTION 'Expected the single registered research model';
  END IF;
  PERFORM 1 FROM public.phytoncide_models
    WHERE model_version='research-2021-v1' AND status='DRAFT' FOR SHARE;
  IF NOT FOUND THEN
    RAISE EXCEPTION 'Expected research-2021-v1 to remain DRAFT';
  END IF;
END $$;

-- The point, forest, area composition and sensor inputs below are fictional manual-demo data.
-- The source URL identifies this project as the fixture author, not an official observation provider.
INSERT INTO public.forests
  (id,name,address,latitude,longitude,operating_info,source_url,source_updated_at,is_sample)
VALUES (900001,'[샘플] 연구 엔진 시연 산림','가상 위치 / 실제 방문 대상 아님',
  37.000000,127.000000,NULL,'https://github.com/shinohshim-cyber/forest_agent',NULL,true);

INSERT INTO public.forest_species
  (id,forest_id,species_name,forest_type,area_ratio,analysis_radius_m,source_url,dataset_version)
VALUES
  (900301,900001,'SAMPLE_CONIFER_AREA','CONIFER',0.700000,500,
   'https://github.com/shinohshim-cyber/forest_agent','step12-sample-v1'),
  (900302,900001,'SAMPLE_BROADLEAF_AREA','BROADLEAF',0.300000,500,
   'https://github.com/shinohshim-cyber/forest_agent','step12-sample-v1');

INSERT INTO public.weather_forecasts
  (id,forest_id,issued_at,valid_at,fetched_at,temperature_c,humidity_pct,wind_mps,rain_mm,
   rain_probability_pct,source,location_code,raw_data,is_sample)
VALUES
  (900101,900001,'2027-07-10T02:00:00+09:00','2027-07-10T10:00:00+09:00','2027-07-10T02:10:00+09:00',
   25,65,1,0,10,'SAMPLE_MANUAL_FIXTURE','SAMPLE_NOT_PROVIDER_GRID',
   '{"synthetic":true,"fixtureVersion":"step12-sample-v1","notProviderData":true}'::jsonb,true),
  (900102,900001,'2027-07-10T02:00:00+09:00','2027-07-10T11:00:00+09:00','2027-07-10T02:10:00+09:00',
   26,65,1,0,20,'SAMPLE_MANUAL_FIXTURE','SAMPLE_NOT_PROVIDER_GRID',
   '{"synthetic":true,"fixtureVersion":"step12-sample-v1","notProviderData":true}'::jsonb,true),
  (900103,900001,'2027-07-10T02:00:00+09:00','2027-07-10T12:00:00+09:00','2027-07-10T02:10:00+09:00',
   27,65,1,0,30,'SAMPLE_MANUAL_FIXTURE','SAMPLE_NOT_PROVIDER_GRID',
   '{"synthetic":true,"fixtureVersion":"step12-sample-v1","notProviderData":true}'::jsonb,true);

INSERT INTO public.air_quality
  (id,forest_id,station_name,observed_at,fetched_at,pm10,pm25,source,is_sample)
VALUES (900201,900001,'SAMPLE_NOT_A_REAL_STATION','2027-07-10T09:00:00+09:00',
  '2027-07-10T09:05:00+09:00',20,10,'SAMPLE_MANUAL_FIXTURE',true);

DO $$
BEGIN
  IF (SELECT count(*) FROM public.forests WHERE id=900001 AND is_sample) <> 1
     OR (SELECT count(*) FROM public.forest_species WHERE forest_id=900001 AND dataset_version='step12-sample-v1') <> 2
     OR (SELECT count(*) FROM public.weather_forecasts WHERE forest_id=900001 AND is_sample) <> 3
     OR (SELECT count(*) FROM public.air_quality WHERE forest_id=900001 AND is_sample) <> 1 THEN
    RAISE EXCEPTION 'Unexpected sample fixture counts; rollback';
  END IF;
END $$;
COMMIT;
