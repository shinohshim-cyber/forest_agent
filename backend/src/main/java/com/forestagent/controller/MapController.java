package com.forestagent.controller;

import com.forestagent.dto.MapSearchDto;
import com.forestagent.service.MapService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/map")
public class MapController {
    private final MapService service;
    public MapController(MapService service) { this.service = service; }

    @GetMapping("/search")
    public MapSearchDto search(@RequestParam String query) { return service.search(query); }
}
