package com.example.ezfood.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Rota entre a retirada e a entrega.
 *
 * @param rotaReal true quando a distância veio do roteador de ruas (OSRM); false quando
 *                 o serviço estava indisponível e foi usada a estimativa em linha reta
 * @param trajeto  pontos [latitude, longitude] para desenhar a rota no mapa
 */
public record RotaResponseDTO(
        Double distanciaKm,
        Integer tempoEstimadoMinutos,
        BigDecimal valorFrete,
        Double raioMaximoKm,
        boolean dentroDoRaio,
        boolean rotaReal,
        List<List<Double>> trajeto
) {}
