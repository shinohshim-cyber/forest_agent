BEGIN;
CREATE INDEX idx_weather_lookup ON weather_forecasts(forest_id,valid_at,issued_at DESC);
CREATE INDEX idx_air_lookup ON air_quality(forest_id,observed_at DESC);
CREATE INDEX idx_phytoncide_lookup ON phytoncide_indices(forest_id,valid_at,calculated_at DESC);
CREATE INDEX idx_visit_score_lookup ON visit_scores(forest_id,valid_at,calculated_at DESC);
CREATE INDEX idx_plans_monitor ON visit_plans(start_at,last_evaluated_at) WHERE status='SCHEDULED';
CREATE INDEX idx_recommendations_plan ON plan_recommendations(plan_id,created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications(created_at DESC) WHERE read_at IS NULL;
CREATE INDEX idx_chat_messages_session ON chat_messages(session_id,created_at,id);
CREATE INDEX idx_agent_logs_plan ON agent_execution_logs(plan_id,started_at DESC);
CREATE UNIQUE INDEX uq_phytoncide_available_input ON phytoncide_indices
  (forest_id,weather_id,valid_at,species_version,model_version,is_sample)
  WHERE status='AVAILABLE';
COMMIT;
