package com.example.ezfood.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import java.math.BigDecimal;

/**
 * Valores usados pelas regras de negócio de entrega (prefixo ezfood.entregas no
 * application.properties). Ficam configuráveis para facilitar a demonstração da RN4.
 *
 * @param taxaBase                frete mínimo cobrado por entrega (R$)
 * @param valorPorKm              valor somado ao frete por quilômetro rodado (R$)
 * @param raioMaximoKm            distância máxima atendida a partir do restaurante (RN2)
 * @param minutosRetirada         margem para o motoboy chegar ao restaurante e retirar o pedido
 * @param toleranciaAtrasoMinutos atraso tolerado após o prazo antes de aplicar a penalidade (RN4)
 * @param horasBloqueio           duração do bloqueio do motoboy após um atraso (RN4)
 */
@ConfigurationProperties(prefix = "ezfood.entregas")
public record ParametrosEntrega(
        @DefaultValue("5.00") BigDecimal taxaBase,
        @DefaultValue("1.50") BigDecimal valorPorKm,
        @DefaultValue("15") double raioMaximoKm,
        @DefaultValue("15") int minutosRetirada,
        @DefaultValue("10") int toleranciaAtrasoMinutos,
        @DefaultValue("2") int horasBloqueio
) {}
