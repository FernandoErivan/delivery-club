package com.clubedelivery.dto;

import com.clubedelivery.model.Establishment;

public record EstablishmentResponse(
        Long id,
        String name,
        String description,
        String category,
        String imageUrl
) {
    public static EstablishmentResponse from(Establishment e) {
        return new EstablishmentResponse(
                e.getId(), e.getName(), e.getDescription(), e.getCategory(), e.getImageUrl());
    }
}
