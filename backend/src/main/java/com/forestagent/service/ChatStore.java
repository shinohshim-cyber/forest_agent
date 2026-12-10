package com.forestagent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.forestagent.dto.PageDto;
import com.forestagent.exception.ApiFailure;
import com.forestagent.utils.RequestValues;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("db")
public class ChatStore {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;

    public ChatStore(JdbcTemplate jdbc, ObjectMapper mapper) { this.jdbc = jdbc; this.mapper = mapper; }

    @Transactional
    public long session(String id, boolean sample) {
        if (id == null) return jdbc.queryForObject("INSERT INTO chat_sessions(title,is_sample) VALUES(?,?) RETURNING id", Long.class, "Forest Agent", sample);
        long parsed = RequestValues.id(id);
        var rows = jdbc.queryForList("SELECT id,is_sample FROM chat_sessions WHERE id=?", parsed);
        if (rows.isEmpty()) throw new ApiFailure(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "대화 세션이 없습니다.");
        if (!Objects.equals(rows.getFirst().get("is_sample"), sample)) throw new ApiFailure(HttpStatus.CONFLICT,
                "SESSION_MODE_CONFLICT", "세션의 실제·샘플 모드를 변경할 수 없습니다.");
        return parsed;
    }

    @Transactional
    public ObjectNode begin(long session, String message, boolean sample, String requestId) {
        var input = mapper.createObjectNode();
        var historyRows = jdbc.queryForList("SELECT role,content,metadata::text AS metadata FROM chat_messages WHERE session_id=? ORDER BY id DESC LIMIT 10", session);
        var history = mapper.createArrayNode();
        for (var row : historyRows.reversed()) history.addObject().put("role", row.get("role").toString()).put("content", row.get("content").toString());
        input.set("history", history);
        JsonNode conditions = mapper.createObjectNode();
        // Last validated conditions are independent of the ten-message display/history window.
        var previous = jdbc.queryForList("SELECT metadata::text AS metadata FROM chat_messages WHERE session_id=? AND role='ASSISTANT' AND metadata IS NOT NULL ORDER BY id DESC LIMIT 1", session);
        if (!previous.isEmpty()) {
            try { conditions = mapper.readTree(previous.getFirst().get("metadata").toString()).path("conditions"); }
            catch (Exception error) { throw new IllegalStateException("Stored conditions invalid"); }
        }
        input.set("conditions", conditions);
        input.put("message", message); input.put("sessionId", Long.toString(session));
        input.put("now", Instant.now().atOffset(java.time.ZoneOffset.ofHours(9)).toString()); input.put("isSample", sample);
        jdbc.update("INSERT INTO chat_messages(session_id,role,content) VALUES(?,'USER',?)", session, message);
        jdbc.update("UPDATE chat_sessions SET updated_at=now() WHERE id=?", session);
        jdbc.update("INSERT INTO agent_execution_logs(request_id,session_id,execution_type,status) VALUES(?,?,'CHAT','RUNNING')", UUID.fromString(requestId), session);
        return input;
    }

    @Transactional
    public ObjectNode finish(long session, JsonNode draft, String requestId) {
        ObjectNode metadata = ((ObjectNode) draft).deepCopy();
        metadata.remove(List.of("answer", "toolSummary", "provider", "model"));
        Long id = jdbc.queryForObject("INSERT INTO chat_messages(session_id,role,content,metadata) VALUES(?,'ASSISTANT',?,CAST(? AS jsonb)) RETURNING id", Long.class,
                session, draft.path("answer").asText(), metadata.toString());
        jdbc.update("UPDATE chat_sessions SET updated_at=now() WHERE id=?", session);
        jdbc.update("UPDATE agent_execution_logs SET status='SUCCESS',finished_at=now(),tool_summary=CAST(? AS jsonb),provider=?,model_name=? WHERE request_id=? AND status='RUNNING'",
                draft.path("toolSummary").toString(), draft.path("provider").asText(null), draft.path("model").asText(null), UUID.fromString(requestId));
        ObjectNode output = ((ObjectNode) draft).deepCopy();
        output.put("sessionId", Long.toString(session)); output.put("messageId", id.toString()); output.put("requestId", requestId);
        output.remove(List.of("toolSummary", "provider", "model"));
        return output;
    }

    @Transactional
    public void fail(String requestId, String code) {
        jdbc.update("UPDATE agent_execution_logs SET status='FAILED',finished_at=now(),error_code=? WHERE request_id=? AND status='RUNNING'", code, UUID.fromString(requestId));
    }

    @Transactional(readOnly = true)
    public PageDto<JsonNode> sessions(int page, int size) {
        RequestValues.page(page, size);
        var rows = jdbc.queryForList("SELECT id,title,is_sample,created_at,updated_at FROM chat_sessions ORDER BY updated_at DESC,id DESC LIMIT ? OFFSET ?", size, (long) page * size);
        return new PageDto<>(rows.stream().map(this::sessionDto).toList(), page, size,
                jdbc.queryForObject("SELECT count(*) FROM chat_sessions", Long.class));
    }

    @Transactional(readOnly = true)
    public PageDto<JsonNode> messages(String sessionId, int page, int size) {
        RequestValues.page(page, size);
        long session = RequestValues.id(sessionId);
        if (jdbc.queryForObject("SELECT count(*) FROM chat_sessions WHERE id=?", Integer.class, session) != 1)
            throw new ApiFailure(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "대화 세션이 없습니다.");
        var rows = jdbc.queryForList("SELECT id,role,content,metadata::text AS metadata,created_at FROM chat_messages WHERE session_id=? ORDER BY id ASC LIMIT ? OFFSET ?", session, size, (long) page * size);
        List<JsonNode> items = rows.stream().map(row -> {
            ObjectNode node = mapper.createObjectNode();
            node.put("id", row.get("id").toString()); node.put("role", row.get("role").toString());
            node.put("content", row.get("content").toString()); node.put("createdAt", ((Timestamp) row.get("created_at")).toInstant().toString());
            try { node.set("metadata", row.get("metadata") == null ? mapper.nullNode() : mapper.readTree(row.get("metadata").toString())); }
            catch (Exception error) { throw new IllegalStateException("Stored metadata invalid"); }
            return (JsonNode) node;
        }).toList();
        return new PageDto<>(items, page, size, jdbc.queryForObject("SELECT count(*) FROM chat_messages WHERE session_id=?", Long.class, session));
    }

    private JsonNode sessionDto(Map<String, Object> row) {
        var node = mapper.createObjectNode();
        node.put("id", row.get("id").toString()); node.put("title", Objects.toString(row.get("title"), ""));
        node.put("isSample", (Boolean) row.get("is_sample"));
        node.put("createdAt", ((Timestamp) row.get("created_at")).toInstant().toString());
        node.put("updatedAt", ((Timestamp) row.get("updated_at")).toInstant().toString());
        return node;
    }
}
