package com.example.ezfood.dto;

import jakarta.validation.constraints.*;

/** Parâmetros de GET /entregas/estimativa (preenchidos pela query string). */
public record EstimativaEntregaRequestDTO(
        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser positivo")
        Long restauranteId,

        @NotNull(message = "é obrigatória")
        @DecimalMin(value = "-90.0", message = "deve estar entre -90 e 90")
        @DecimalMax(value = "90.0", message = "deve estar entre -90 e 90")
        Double latitude,

        @NotNull(message = "é obrigatória")
        @DecimalMin(value = "-180.0", message = "deve estar entre -180 e 180")
        @DecimalMax(value = "180.0", message = "deve estar entre -180 e 180")
        Double longitude
) {}
