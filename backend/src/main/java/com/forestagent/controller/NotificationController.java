package com.forestagent.controller;

import com.forestagent.dto.*;
import com.forestagent.service.NotificationService;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service = service; }
    @GetMapping("/api/notifications")
    public PageDto<NotificationDto> list(@RequestParam(defaultValue = "false") boolean isSample,
            @RequestParam(defaultValue = "false") boolean unreadOnly, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) { return service.list(isSample, unreadOnly, page, size); }
    @GetMapping("/api/plans/{id}/recommendations")
    public List<ProposalDto> proposals(@PathVariable String id, @RequestParam(defaultValue = "false") boolean isSample) { return service.proposals(id, isSample); }
}
