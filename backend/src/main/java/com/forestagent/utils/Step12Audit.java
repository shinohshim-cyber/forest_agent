package com.forestagent.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/** Explicit manual read-only audit; never reads message contents, credentials or raw provider payloads. */
public final class Step12Audit {
    private Step12Audit() {}

    public static void main(String[] args) throws Exception {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("checkedAt", Instant.now().toString());
        report.put("mutationsAttempted", false);
        int exit = 0;
        try {
            if (args.length != 0 || !"svc.sel3.cloudtype.app".equals(System.getenv("DB_HOST"))
                    || !"31579".equals(System.getenv("DB_PORT")) || !"forest_agent".equals(System.getenv("DB_NAME")))
                throw new IllegalArgumentException("TARGET_REJECTED");
            String ssl = System.getenv().getOrDefault("DB_SSL_MODE", "require");
            if (!Set.of("require", "verify-ca", "verify-full", "disable").contains(ssl))
                throw new IllegalArgumentException("SSL_MODE_REJECTED");
            Properties config = new Properties();
            config.setProperty("user", Objects.requireNonNull(System.getenv("DB_USERNAME")));
            config.setProperty("password", Objects.requireNonNull(System.getenv("DB_PASSWORD")));
            config.setProperty("sslmode", ssl);
            config.setProperty("connectTimeout", "5");
            config.setProperty("socketTimeout", "5");
            String certificate = System.getenv("DB_SSL_ROOT_CERT");
            if (certificate != null && !certificate.isBlank()) config.setProperty("sslrootcert", certificate);
            try (Connection connection = DriverManager.getConnection("jdbc:postgresql://svc.sel3.cloudtype.app:31579/forest_agent", config)) {
                connection.setReadOnly(true);
                connection.setAutoCommit(false);
                report.put("target", rows(connection, "SELECT current_database() AS database, current_setting('transaction_read_only') AS read_only"));
                report.put("phytoncide", rows(connection, """
                        SELECT status,model_version,is_sample,count(*) AS row_count,count(score) AS scored_rows,
                        count(concentration_ng_sm3) AS concentration_rows FROM public.phytoncide_indices GROUP BY status,model_version,is_sample
                        """));
                report.put("visitScores", rows(connection, """
                        SELECT status,model_version,is_sample,count(*) AS row_count,count(score) AS scored_rows
                        FROM public.visit_scores GROUP BY status,model_version,is_sample
                        """));
                report.put("sampleCalculations", rows(connection, """
                        SELECT id::text AS id,forest_id::text AS forest_id,weather_id::text AS weather_id,
                        valid_at::text AS valid_at,status,concentration_ng_sm3::text AS concentration_ng_sm3,
                        score::text AS score,species_version,model_version,
                        inputs->'calculation'->>'rawConcentrationNgSm3' AS raw_concentration_ng_sm3
                        FROM public.phytoncide_indices WHERE is_sample ORDER BY valid_at,id
                        """));
                report.put("visitProfiles", rows(connection, """
                        SELECT inputs->>'profile' AS profile,is_sample,status,count(*) AS row_count,count(score) AS scored_rows
                        FROM public.visit_scores GROUP BY inputs->>'profile',is_sample,status ORDER BY is_sample,profile
                        """));
                report.put("sessions", rows(connection, "SELECT is_sample,count(*) AS row_count FROM public.chat_sessions GROUP BY is_sample"));
                report.put("evaluations", rows(connection, """
                        SELECT id::text AS id,plan_id::text AS plan_id,status,tool_summary->>'planVersion' AS plan_version,
                        tool_summary->>'policyVersion' AS policy_version,tool_summary->>'status' AS evaluation_status,
                        tool_summary->>'environmentVersion' AS environment_version FROM public.agent_execution_logs
                        WHERE execution_type='EVALUATE' ORDER BY id
                        """));
                report.put("evaluationChecks", rows(connection, """
                        SELECT count(*) AS invalid_summary_count FROM public.agent_execution_logs l
                        LEFT JOIN public.visit_plans p ON p.id=l.plan_id LEFT JOIN public.forests f ON f.id=p.forest_id
                        WHERE l.execution_type='EVALUATE' AND (p.id IS NULL OR l.provider IS NOT NULL OR l.model_name IS NOT NULL
                        OR jsonb_typeof(l.tool_summary) IS DISTINCT FROM 'object'
                        OR coalesce(l.tool_summary->>'policyVersion','') NOT IN ('monitor-observe-v1','monitor-auto-observe-v1')
                        OR (l.tool_summary->>'policyVersion'='monitor-auto-observe-v1'
                          AND (f.is_sample OR l.tool_summary->>'trigger' IS DISTINCT FROM 'AUTOMATIC'))
                        OR (l.tool_summary->>'policyVersion'='monitor-observe-v1' AND jsonb_exists(l.tool_summary,'trigger'))
                        OR l.tool_summary->>'planId' IS DISTINCT FROM p.id::text
                        OR l.tool_summary->>'isSample' IS DISTINCT FROM f.is_sample::text
                        OR (l.status='SUCCESS' AND (l.tool_summary->>'status' IS DISTINCT FROM 'UNKNOWN'
                          OR l.tool_summary->>'requiresReplan' IS DISTINCT FROM 'false'))
                        OR EXISTS (SELECT 1 FROM jsonb_object_keys(CASE WHEN jsonb_typeof(l.tool_summary)='object' THEN l.tool_summary ELSE '{}'::jsonb END) k
                          WHERE k NOT IN ('planId','planVersion','isSample','policyVersion','trigger','status','reason','requiresReplan','environmentVersion','evidence','completeWeatherCoverage')))
                        """));
                report.put("demoProposals", rows(connection, """
                        SELECT r.id::text AS id,r.plan_id::text AS plan_id,r.base_plan_version::text AS base_plan_version,
                        r.status,r.start_at,r.end_at,r.expires_at,r.decided_at,n.id::text AS notification_id,n.read_at,
                        l.tool_summary->>'scenarioId' AS scenario_id,l.tool_summary->>'proposalPolicyVersion' AS policy_version
                        FROM public.plan_recommendations r
                        LEFT JOIN public.notifications n ON n.recommendation_id=r.id
                        LEFT JOIN public.agent_execution_logs l ON l.execution_type='REPLAN' AND l.tool_summary->>'proposalId'=r.id::text
                        ORDER BY r.id
                        """));
                report.put("demoChecks", rows(connection, """
                        SELECT count(*) AS invalid_count FROM public.plan_recommendations r
                        JOIN public.visit_plans p ON p.id=r.plan_id JOIN public.forests f ON f.id=r.forest_id
                        WHERE NOT f.is_sample OR r.old_score_id IS NOT NULL OR r.new_score_id IS NOT NULL
                        OR r.forest_id<>900001 OR r.start_at<>'2027-07-10T11:00:00+09:00'::timestamptz
                        OR r.end_at<>'2027-07-10T12:00:00+09:00'::timestamptz
                        OR (SELECT count(*) FROM public.notifications n WHERE n.recommendation_id=r.id)<>1
                        OR (SELECT count(*) FROM public.agent_execution_logs l WHERE l.execution_type='REPLAN'
                          AND l.status='SUCCESS' AND l.plan_id=r.plan_id AND l.provider IS NULL AND l.model_name IS NULL
                          AND l.tool_summary->>'proposalId'=r.id::text AND l.tool_summary->>'planId'=r.plan_id::text
                          AND l.tool_summary->>'basePlanVersion'=r.base_plan_version::text
                          AND l.tool_summary->>'environmentVersion'=r.environment_version
                          AND l.tool_summary->>'evidenceKind'='SYNTHETIC_SCENARIO'
                          AND l.tool_summary->>'scenarioId'='sample-closure-20270710-v1'
                          AND l.tool_summary->>'proposalPolicyVersion'='replan-sample-demo-v1')<>1
                        """));
                report.put("plans", rows(connection, """
                        SELECT p.id::text AS id,p.forest_id::text AS forest_id,p.session_id::text AS session_id,
                        p.version::text AS version,p.status,f.is_sample,p.preferences->>'policyVersion' AS storage_policy,
                        p.visit_score_id::text AS visit_score_id,p.last_evaluated_at::text AS last_evaluated_at
                        FROM public.visit_plans p JOIN public.forests f ON f.id=p.forest_id ORDER BY p.id
                        """));
                report.put("planChecks", rows(connection, """
                        SELECT
                        (SELECT count(*) FROM public.visit_plans p JOIN public.forests f ON f.id=p.forest_id
                          LEFT JOIN public.chat_sessions s ON s.id=p.session_id LEFT JOIN public.visit_scores v ON v.id=p.visit_score_id
                          WHERE (s.id IS NOT NULL AND s.is_sample<>f.is_sample) OR (v.id IS NOT NULL AND
                            (v.forest_id<>p.forest_id OR v.is_sample<>f.is_sample OR v.valid_at<>p.start_at OR v.status<>'AVAILABLE')))
                          AS invalid_links,
                        (SELECT count(*) FROM public.visit_plans p JOIN public.forests f ON f.id=p.forest_id
                          WHERE f.is_sample AND (p.visit_score_id IS NOT NULL OR p.last_evaluated_at IS NOT NULL)) AS sample_baseline_or_evaluation,
                        0::bigint AS unsupported_preferences,
                        (SELECT coalesce(sum(n-1),0) FROM (SELECT count(*) n FROM public.visit_plans WHERE status='SCHEDULED'
                          GROUP BY forest_id,start_at,end_at,session_id,preferences HAVING count(*)>1) d) AS active_duplicates,
                        (SELECT count(*) FROM public.plan_recommendations r JOIN public.visit_plans p ON p.id=r.plan_id
                          WHERE r.status='PENDING' AND p.status<>'SCHEDULED') AS pending_on_inactive
                        """));
                var policyCounts = policyChecks(connection);
                @SuppressWarnings("unchecked")
                var checkedPlans = (List<Map<String, Object>>) report.get("planChecks");
                checkedPlans.getFirst().putAll(policyCounts);
                report.put("messages", rows(connection, "SELECT role,count(*) AS row_count FROM public.chat_messages GROUP BY role"));
                report.put("executionLogs", rows(connection, """
                        SELECT status,provider,model_name,error_code,count(*) AS row_count
                        FROM public.agent_execution_logs GROUP BY status,provider,model_name,error_code ORDER BY status,error_code
                        """));
                report.put("invalidLinks", rows(connection, """
                        SELECT 'phytoncide' AS kind,count(*) AS invalid_count
                        FROM public.phytoncide_indices p JOIN public.forests f ON f.id=p.forest_id
                        LEFT JOIN public.weather_forecasts w ON w.id=p.weather_id
                        WHERE p.is_sample<>f.is_sample OR (w.id IS NOT NULL AND
                          (w.forest_id<>p.forest_id OR w.is_sample<>p.is_sample OR w.valid_at<>p.valid_at))
                        UNION ALL
                        SELECT 'visit' AS kind,count(*) AS invalid_count
                        FROM public.visit_scores v JOIN public.forests f ON f.id=v.forest_id
                        LEFT JOIN public.phytoncide_indices p ON p.id=v.phytoncide_id
                        LEFT JOIN public.weather_forecasts w ON w.id=v.weather_id
                        LEFT JOIN public.air_quality a ON a.id=v.air_quality_id
                        WHERE v.is_sample<>f.is_sample OR (p.id IS NOT NULL AND
                          (p.forest_id<>v.forest_id OR p.is_sample<>v.is_sample OR p.valid_at<>v.valid_at))
                        OR (w.id IS NOT NULL AND (w.forest_id<>v.forest_id OR w.is_sample<>v.is_sample OR w.valid_at<>v.valid_at))
                        OR (a.id IS NOT NULL AND (a.forest_id<>v.forest_id OR a.is_sample<>v.is_sample))
                        """));
                report.put("metadataChecks", rows(connection, """
                        SELECT
                        (SELECT count(*) FROM public.chat_messages WHERE jsonb_extract_path(metadata,'hiddenReasoning') IS NOT NULL
                          OR jsonb_extract_path(metadata,'reasoning_content') IS NOT NULL
                          OR jsonb_extract_path(metadata,'chainOfThought') IS NOT NULL) AS forbidden_top_level_keys,
                        (SELECT count(*) FROM public.agent_execution_logs WHERE status='RUNNING') AS running_logs
                        """));
                connection.rollback();
                report.put("status", "INSPECTED_READ_ONLY");
            }
        } catch (SQLException error) {
            report.put("status", "STOPPED"); report.put("code", "READ_INSPECTION_FAILED");
            report.put("sqlState", error.getSQLState()); exit = 1;
        } catch (RuntimeException error) {
            report.put("status", "STOPPED"); report.put("code", "CONFIGURATION_OR_TARGET_REJECTED"); exit = 1;
        }
        System.out.println(new ObjectMapper().writeValueAsString(report));
        if (exit != 0) System.exit(exit);
    }

    private static Map<String, Object> policyChecks(Connection connection) throws SQLException {
        long invalid = 0, active = 0, duplicate = 0;
        Set<String> references = new HashSet<>();
        try (var statement = connection.prepareStatement(com.forestagent.repository.PlanReadMapper.SELECT)) {
            statement.setQueryTimeout(5);
            try (var result = statement.executeQuery()) {
                while (result.next()) {
                    try {
                        var plan = com.forestagent.repository.PlanReadMapper.read(result, 0);
                        if (com.forestagent.service.ObservationTrialPolicy.isTrial(plan)) {
                            if ("SCHEDULED".equals(plan.status())) active++;
                            if (!references.add(plan.preferences().path("trialReference").asText())) duplicate++;
                        }
                    } catch (RuntimeException error) { invalid++; }
                }
            }
        }
        long links;
        try (var statement = connection.prepareStatement("""
                SELECT count(*) FROM plan_recommendations r JOIN visit_plans p ON p.id=r.plan_id
                WHERE p.preferences->>'policyVersion'=? OR p.preferences->>'purpose'=? OR jsonb_exists(p.preferences,'trialReference')
                """)) {
            statement.setQueryTimeout(5);
            statement.setString(1, com.forestagent.service.ObservationTrialPolicy.VERSION);
            statement.setString(2, com.forestagent.service.ObservationTrialPolicy.PURPOSE);
            try (var result = statement.executeQuery()) { result.next(); links = result.getLong(1); }
        }
        return Map.of("unsupported_preferences", invalid, "excess_active_trials", Math.max(0, active - 1),
                "duplicate_trial_references", duplicate, "trial_proposal_links", links);
    }

    private static List<Map<String, Object>> rows(Connection connection, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(5);
            try (ResultSet result = statement.executeQuery()) {
                List<Map<String, Object>> rows = new ArrayList<>();
                ResultSetMetaData fields = result.getMetaData();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= fields.getColumnCount(); i++) row.put(fields.getColumnLabel(i), result.getObject(i));
                    rows.add(row);
                }
                return rows;
            }
        }
    }
}
