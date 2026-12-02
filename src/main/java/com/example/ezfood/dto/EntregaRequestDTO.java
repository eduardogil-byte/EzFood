package com.example.ezfood.dto;

import jakarta.validation.constraints.*;

/**
 * Dados enviados pelo restaurante. Distância, tempo, frete, datas, status e motoboy
 * não fazem parte da entrada: são definidos pelo backend.
 */
public record EntregaRequestDTO(
        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser positivo")
        Long restauranteId,

        @NotBlank(message = "é obrigatória")
        @Size(max = 500, message = "deve ter no máximo {max} caracteres")
        String descricaoConteudo,

        @NotBlank(message = "é obrigatório")
        @Size(max = 255, message = "deve ter no máximo {max} caracteres")
        String nomeDestinatario,

        @NotBlank(message = "é obrigatório")
        @Size(max = 500, message = "deve ter no máximo {max} caracteres")
        String enderecoEntrega,

        @NotNull(message = "é obrigatória; selecione o endereço no mapa")
        @DecimalMin(value = "-90.0", message = "deve estar entre -90 e 90")
        @DecimalMax(value = "90.0", message = "deve estar entre -90 e 90")
        Double latitudeEntrega,

        @NotNull(message = "é obrigatória; selecione o endereço no mapa")
        @DecimalMin(value = "-180.0", message = "deve estar entre -180 e 180")
        @DecimalMax(value = "180.0", message = "deve estar entre -180 e 180")
        Double longitudeEntrega,

        @Size(max = 500, message = "deve ter no máximo {max} caracteres")
        String referenciaEntrega,

        @Size(max = 1000, message = "deve ter no máximo {max} caracteres")
        String observacoes
) {}
