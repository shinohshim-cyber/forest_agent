package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.dto.PlanCommand;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.RequestValues;
import java.time.*;
import java.util.Set;
import org.springframework.http.HttpStatus;

public final class PlanPolicy {
    public static final String VERSION = "plan-storage-v1";
    public static final ZoneOffset KST = ZoneOffset.ofHours(9);
    private static final Set<String> CONDITIONS = Set.of("departureArea", "startDate", "endDate", "transportType",
            "maxTravelMinutes", "preferredTime", "avoidRain", "profile");
    private PlanPolicy() {}

    public static PlanCommand command(JsonNode body, boolean update) {
        keys(body, update ? Set.of("forestId", "startAt", "endAt", "preferences", "isSample", "acknowledgeSample", "expectedVersion")
                : Set.of("forestId", "startAt", "endAt", "preferences", "isSample", "acknowledgeSample", "sessionId", "recommendationMessageId", "recommendationRank"));
        long forest = RequestValues.id(text(body, "forestId", false));
        OffsetDateTime from = instant(text(body, "startAt", false));
        OffsetDateTime to = instant(text(body, "endAt", false));
        RequestValues.period(from, to);
        if (from.getMinute() != 0 || from.getSecond() != 0 || from.getNano() != 0
                || to.getMinute() != 0 || to.getSecond() != 0 || to.getNano() != 0) throw ApiFailure.badRequest();
        if (!body.path("isSample").isBoolean() || !body.path("acknowledgeSample").isBoolean()) throw ApiFailure.badRequest();
        JsonNode prefs = preferences(body.path("preferences"), true);
        LocalDate start = from.atZoneSameInstant(KST).toLocalDate();
        LocalDate end = to.minusNanos(1).atZoneSameInstant(KST).toLocalDate();
        if (!start.toString().equals(prefs.path("startDate").asText())
                || !(prefs.path("endDate").isNull() ? start.equals(end) : end.toString().equals(prefs.path("endDate").asText()))) throw ApiFailure.badRequest();
        Long session = optionalId(body, "sessionId");
        Long message = optionalId(body, "recommendationMessageId");
        Integer rank = null;
        if (body.hasNonNull("recommendationRank")) {
            if (!body.path("recommendationRank").isIntegralNumber() || !body.path("recommendationRank").canConvertToInt()) throw ApiFailure.badRequest();
            rank = body.path("recommendationRank").intValue();
            if (rank < 1 || rank > 3) throw ApiFailure.badRequest();
        }
        if ((message == null) != (rank == null) || (message != null && session == null)) throw ApiFailure.badRequest();
        Long version = update ? version(text(body, "expectedVersion", false)) : null;
        return new PlanCommand(forest, from, to, prefs, body.path("isSample").booleanValue(),
                body.path("acknowledgeSample").booleanValue(), session, message, rank, version);
    }

    public static JsonNode preferences(JsonNode input, boolean requireVersion) {
        Set<String> allowed = new java.util.HashSet<>(CONDITIONS);
        if (requireVersion) allowed.add("policyVersion");
        keys(input, allowed);
        if (requireVersion && !VERSION.equals(text(input, "policyVersion", false))) throw failure("PLAN_POLICY_VERSION_CONFLICT", "일정 저장 정책 버전을 확인해주세요.");
        ObjectNode result = input.deepCopy();
        for (String key : CONDITIONS) if (!result.has(key)) result.putNull(key);
        for (String key : Set.of("departureArea", "preferredTime")) {
            String value = text(result, key, true);
            if (value != null) {
                value = value.strip();
                if (value.isEmpty() || value.length() > 100) throw ApiFailure.badRequest();
                result.put(key, value);
            }
        }
        String transport = text(result, "transportType", true);
        if (transport != null && !Set.of("CAR", "PUBLIC_TRANSPORT", "WALK").contains(transport)) throw ApiFailure.badRequest();
        for (String key : Set.of("startDate", "endDate")) {
            String value = text(result, key, true);
            if (value != null) {
                try { if (!LocalDate.parse(value).toString().equals(value)) throw ApiFailure.badRequest(); }
                catch (DateTimeException error) { throw ApiFailure.badRequest(); }
            }
        }
        var travel = result.path("maxTravelMinutes");
        if (!travel.isNull() && (!travel.isIntegralNumber() || !travel.canConvertToInt() || travel.intValue() < 1 || travel.intValue() > 1440)) throw ApiFailure.badRequest();
        if (!result.path("avoidRain").isNull() && !result.path("avoidRain").isBoolean()) throw ApiFailure.badRequest();
        AnalysisService.validateProfile(text(result, "profile", false));
        result.put("policyVersion", VERSION);
        return result;
    }

    public static void writable(PlanCommand command) {
        if (!command.startAt().toInstant().isAfter(Instant.now())) throw failure("PLAN_TIME_PASSED", "지난 시각의 일정을 저장하거나 수정할 수 없습니다.");
        if (!command.isSample()) throw failure("PLAN_SAFETY_UNCONFIRMED", "실제 장소의 안전·운영·필수조건이 확인되지 않아 저장할 수 없습니다.");
        if (!command.acknowledgeSample()) throw failure("SAMPLE_ACKNOWLEDGEMENT_REQUIRED", "가상 샘플 일정과 안전 미확인 안내에 명시적으로 동의해주세요.");
        if (command.preferences().path("avoidRain").asBoolean() || command.preferences().hasNonNull("maxTravelMinutes")
                || command.preferences().hasNonNull("preferredTime")) throw failure("PLAN_CONDITIONS_UNVERIFIED", "강수 회피·이동 제한·선호 시간 조건의 충족 여부가 확인되지 않았습니다.");
    }

    public static long version(String value) {
        if (value == null || !value.matches("0|[1-9][0-9]{0,18}")) throw ApiFailure.badRequest();
        try { return Long.parseLong(value); } catch (NumberFormatException error) { throw ApiFailure.badRequest(); }
    }

    public static long ifMatch(String header) {
        if (header == null || !header.matches("\"(0|[1-9][0-9]{0,18})\"")) throw ApiFailure.badRequest();
        return version(header.substring(1, header.length() - 1));
    }

    public static ApiFailure failure(String code, String message) { return new ApiFailure(HttpStatus.CONFLICT, code, message); }
    public static ApiFailure missing() { return new ApiFailure(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "해당 모드의 일정이 없습니다."); }
    private static OffsetDateTime instant(String value) {
        try { return OffsetDateTime.parse(value); } catch (DateTimeException error) { throw ApiFailure.badRequest(); }
    }
    private static Long optionalId(JsonNode body, String key) { return body.hasNonNull(key) ? RequestValues.id(text(body, key, false)) : null; }
    private static String text(JsonNode body, String key, boolean nullable) {
        JsonNode value = body.path(key);
        if (nullable && (value.isNull() || value.isMissingNode())) return null;
        if (!value.isTextual()) throw ApiFailure.badRequest();
        return value.textValue();
    }
    private static void keys(JsonNode value, Set<String> keys) {
        if (value == null || !value.isObject()) throw ApiFailure.badRequest();
        value.fieldNames().forEachRemaining(k -> { if (!keys.contains(k)) throw ApiFailure.badRequest(); });
    }
}
