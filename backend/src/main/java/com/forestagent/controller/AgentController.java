package com.forestagent.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.forestagent.dto.ChatRequestDto;
import com.forestagent.dto.PageDto;
import com.forestagent.service.AgentService;
import com.forestagent.service.ChatStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
@RequestMapping("/api/ai")
public class AgentController {
    private final AgentService service;
    private final ChatStore store;

    public AgentController(AgentService service, ChatStore store) { this.service = service; this.store = store; }

    @PostMapping("/chat")
    public JsonNode chat(@RequestBody ChatRequestDto value, HttpServletRequest request) {
        return service.chat(value, (String) request.getAttribute("requestId"), false);
    }

    @PostMapping("/recommend")
    public JsonNode recommend(@RequestBody ChatRequestDto value, HttpServletRequest request) {
        return service.chat(value, (String) request.getAttribute("requestId"), true);
    }

    @GetMapping("/sessions")
    public PageDto<JsonNode> sessions(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return store.sessions(page, size);
    }

    @GetMapping("/sessions/{id}/messages")
    public PageDto<JsonNode> messages(@PathVariable String id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) { return store.messages(id, page, size); }
}
