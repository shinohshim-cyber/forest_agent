package com.forestagent.controller;

import com.forestagent.dto.ForestDetailDto;
import com.forestagent.dto.ForestDto;
import com.forestagent.dto.PageDto;
import com.forestagent.service.AirQualityService;
import com.forestagent.service.ForestService;
import com.forestagent.service.WeatherService;
import com.forestagent.service.ModelService;
import com.forestagent.dto.ModelDto;
import java.time.OffsetDateTime;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

@RestController
@Profile("db")
@RequestMapping("/internal")
public class InternalReadController {
    private final ForestService forests;
    private final WeatherService weather;
    private final AirQualityService air;
    private final ModelService models;

    public InternalReadController(ForestService forests, WeatherService weather, AirQualityService air, ModelService models) {
        this.forests = forests;
        this.weather = weather;
        this.air = air;
        this.models = models;
    }

    @GetMapping("/forests")
    public PageDto<ForestDto> list(@RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int size,
            @RequestParam boolean isSample) {
        return forests.list(q, page, size, isSample, true);
    }

    @GetMapping("/phytoncide-models/{version}")
    public ModelDto model(@PathVariable String version) { return models.get(version); }

    @GetMapping("/forests/{id}")
    public ForestDetailDto detail(@PathVariable String id, @RequestParam boolean isSample) {
        return forests.detail(id, isSample);
    }

    @GetMapping("/weather")
    public Object weather(@RequestParam String forestId, @RequestParam OffsetDateTime from,
            @RequestParam OffsetDateTime to, @RequestParam boolean isSample) {
        return weather.get(forestId, from, to, isSample);
    }

    @GetMapping("/air-quality")
    public Object air(@RequestParam String forestId, @RequestParam boolean isSample) {
        return air.get(forestId, isSample);
    }
}
