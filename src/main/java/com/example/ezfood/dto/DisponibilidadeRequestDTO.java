package com.example.ezfood.dto;

import jakarta.validation.constraints.NotNull;

public record DisponibilidadeRequestDTO(
        @NotNull(message = "é obrigatório")
        Boolean disponivel
) {}
