-- NOT EXECUTED. Separate user approval required.
-- A fixed-target JDBC runner must own the transaction and bind a process-only
-- DB_APP_PASSWORD into set_config('forest_agent.app_password', ?, true).
-- Never echo the setting, interpolated SQL, credential, or original exception.
SET LOCAL password_encryption = 'scram-sha-256';
DO $$
DECLARE
  app_password text := current_setting('forest_agent.app_password', true);
BEGIN
  IF current_database() <> 'forest_agent'
     OR current_setting('server_encoding') <> 'UTF8'
     OR current_setting('TimeZone') <> 'Asia/Seoul'
     OR NOT EXISTS (SELECT 1 FROM pg_database WHERE datname=current_database()
                    AND pg_get_userbyid(datdba)=current_user) THEN
    RAISE EXCEPTION 'Unexpected database or execution role';
  END IF;
  IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname='forest_agent_app') THEN
    RAISE EXCEPTION 'Existing app role requires separate review';
  END IF;
  IF app_password IS NULL OR length(app_password) < 24 THEN
    RAISE EXCEPTION 'Process-only app password of at least 24 characters required';
  END IF;
  IF (SELECT count(*) FROM pg_tables WHERE schemaname='public') <> 13 THEN
    RAISE EXCEPTION 'Review schema before provisioning';
  END IF;
  EXECUTE format('CREATE ROLE forest_agent_app LOGIN NOSUPERUSER NOCREATEDB '
                 'NOCREATEROLE NOINHERIT NOREPLICATION NOBYPASSRLS PASSWORD %L', app_password);
END $$;

-- Only this dedicated DB/schema is changed; never revoke grants on other DBs.
REVOKE ALL ON DATABASE forest_agent FROM PUBLIC;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT CONNECT ON DATABASE forest_agent TO forest_agent_app;
GRANT USAGE ON SCHEMA public TO forest_agent_app;
GRANT SELECT ON TABLE public.forests, public.forest_species, public.weather_forecasts,
  public.air_quality, public.phytoncide_models, public.phytoncide_indices, public.visit_scores,
  public.chat_sessions, public.chat_messages, public.visit_plans, public.plan_recommendations,
  public.notifications, public.agent_execution_logs TO forest_agent_app;
GRANT INSERT ON TABLE public.weather_forecasts, public.air_quality TO forest_agent_app;
GRANT USAGE, SELECT ON SEQUENCE public.weather_forecasts_id_seq,
  public.air_quality_id_seq TO forest_agent_app;
