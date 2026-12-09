-- Model configuration only; no fabricated forest or observation records.
BEGIN;
INSERT INTO phytoncide_models (model_version,source_url,configuration,status) VALUES
  ('research-2021-v1','https://doi.org/10.5668/JEHS.2021.47.6.548','{"conifer": {"temperature": 31.669, "intercept": 11.027, "humidity": 4.387, "si": [0.4575, 0.6325, 0.2815, 0.504, 1.0135, 1.015, 0.9745, 0.82, 0.835, 1.1475, 0.7255, 1.011]}, "broadleaf": {"temperature": 9.587, "intercept": 19.804, "humidity": 1.3734, "si": [0.6885, 0.9995, 0.493, 0.9385, 0.9165, 0.854, 0.752, 0.798, 0.7875, 0.856, 0.6805, 0.8925]}, "referenceNgSm3": 1500, "lowTemperatureC": -4, "experimental": true, "validatedTemperatureRange": null}'::jsonb,'DRAFT');
COMMIT;
