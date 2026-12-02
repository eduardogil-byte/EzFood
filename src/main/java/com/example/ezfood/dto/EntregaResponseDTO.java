package com.example.ezfood.dto;

import com.example.ezfood.entity.StatusEntrega;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EntregaResponseDTO(
        Long id,
        Long restauranteId,
        String restauranteNome,
        Long motoboyId,
        String motoboyNome,
        String descricaoConteudo,
        String nomeDestinatario,
        String enderecoRetirada,
        Double latitudeRetirada,
        Double longitudeRetirada,
        String enderecoEntrega,
        Double latitudeEntrega,
        Double longitudeEntrega,
        String referenciaEntrega,
        String observacoes,
        Double distanciaKm,
        Integer tempoEstimadoMinutos,
        BigDecimal valorFrete,
        LocalDateTime dataCriacao,
        LocalDateTime dataAceitacao,
        LocalDateTime prazoEntrega,
        LocalDateTime dataConclusao,
        Boolean atrasada,
        StatusEntrega status
) {}
