package com.example.ezfood.dto;

import jakarta.validation.constraints.*;

public record AceitarEntregaRequestDTO(
        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser positivo")
        Long motoboyId
) {}
