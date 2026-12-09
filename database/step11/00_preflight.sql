-- Read-only, maintenance database. Never print credentials or connection URLs.
\set ON_ERROR_STOP on
\set ECHO none
SELECT json_build_object(
  'serverVersion', current_setting('server_version'),
  'maintenanceDatabase', current_database(),
  'canCreateDatabase', COALESCE((SELECT rolcreatedb OR rolsuper FROM pg_roles WHERE rolname = current_user), false),
  'targetExists', EXISTS (SELECT 1 FROM pg_database WHERE datname = 'forest_agent'),
  'ssl', COALESCE((SELECT ssl FROM pg_stat_ssl WHERE pid = pg_backend_pid()), false)
)::text;
