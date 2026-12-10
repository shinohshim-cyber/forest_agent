package com.forestagent.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record ModelDto(String modelVersion, String status, JsonNode configuration, String sourceUrl) {}
