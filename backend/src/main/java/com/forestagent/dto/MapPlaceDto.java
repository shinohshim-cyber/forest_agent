package com.forestagent.dto;

public record MapPlaceDto(String placeId, String name, String address, double latitude,
        double longitude, String sourceUrl) {
}
