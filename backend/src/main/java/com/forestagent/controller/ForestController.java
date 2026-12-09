package com.forestagent.controller;

import com.forestagent.dto.ForestDetailDto;
import com.forestagent.dto.ForestDto;
import com.forestagent.dto.PageDto;
import com.forestagent.service.AirQualityService;
import com.forestagent.service.ForestService;
import com.forestagent.service.WeatherService;
import java.time.OffsetDateTime;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
@RequestMapping("/api/forests")
public class ForestController {
    private final ForestService forests;
    private final WeatherService weather;
    private final AirQualityService air;

    public ForestController(ForestService forests, WeatherService weather, AirQualityService air) {
        this.forests = forests;
        this.weather = weather;
        this.air = air;
    }

    @GetMapping
    public PageDto<ForestDto> list(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "false") boolean isSample) {
        return forests.list(q, page, size, isSample, false);
    }

    @GetMapping("/{id}")
    public ForestDetailDto detail(@PathVariable String id, @RequestParam(defaultValue = "false") boolean isSample) {
        return forests.detail(id, isSample);
    }

    @GetMapping("/{id}/weather")
    public Object weather(@PathVariable String id, @RequestParam OffsetDateTime from,
            @RequestParam OffsetDateTime to, @RequestParam(defaultValue = "false") boolean isSample) {
        return weather.get(id, from, to, isSample);
    }

    @GetMapping("/{id}/air-quality")
    public Object air(@PathVariable String id, @RequestParam(defaultValue = "false") boolean isSample) {
        return air.get(id, isSample);
    }
}
