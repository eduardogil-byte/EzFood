package com.example.ezfood.dto;

import jakarta.validation.constraints.*;

public record RestauranteRequestDTO(
        @NotBlank(message = "é obrigatório")
        @Size(max = 255, message = "deve ter no máximo {max} caracteres")
        String nome,

        @NotBlank(message = "é obrigatório")
        @Pattern(regexp = "[0-9]{14}", message = "deve conter 14 dígitos")
        String cnpj,

        @NotBlank(message = "é obrigatório")
        @Size(max = 255, message = "deve ter no máximo {max} caracteres")
        String categoria,

        @NotBlank(message = "é obrigatório")
        @Size(max = 500, message = "deve ter no máximo {max} caracteres")
        String enderecoRetirada,

        @NotNull(message = "é obrigatória; selecione o endereço no mapa")
        @DecimalMin(value = "-90.0", message = "deve estar entre -90 e 90")
        @DecimalMax(value = "90.0", message = "deve estar entre -90 e 90")
        Double latitude,

        @NotNull(message = "é obrigatória; selecione o endereço no mapa")
        @DecimalMin(value = "-180.0", message = "deve estar entre -180 e 180")
        @DecimalMax(value = "180.0", message = "deve estar entre -180 e 180")
        Double longitude,

        @NotNull(message = "é obrigatório")
        Boolean ativo
) {
    public RestauranteRequestDTO {
        nome = nome == null ? null : nome.strip();
        cnpj = cnpj == null ? null : cnpj.strip().replace(".", "").replace("/", "").replace("-", "");
        categoria = categoria == null ? null : categoria.strip();
        enderecoRetirada = enderecoRetirada == null ? null : enderecoRetirada.strip();
    }
}
