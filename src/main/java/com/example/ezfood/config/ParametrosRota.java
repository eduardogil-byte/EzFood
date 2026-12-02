package com.example.ezfood.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuração do cálculo de rotas (prefixo ezfood.rotas no application.properties).
 *
 * @param osrmHabilitado    consulta o roteador OSRM para obter a rota real pelas ruas
 * @param osrmUrl           endereço do servidor OSRM
 * @param timeoutSegundos   tempo máximo de espera pela resposta do OSRM
 * @param fatorTrajeto      multiplicador da linha reta usado quando o OSRM não responde
 * @param velocidadeMediaKmh velocidade média de moto em área urbana, usada na estimativa sem OSRM
 */
@ConfigurationProperties(prefix = "ezfood.rotas")
public record ParametrosRota(
        @DefaultValue("true") boolean osrmHabilitado,
        @DefaultValue("https://router.project-osrm.org") String osrmUrl,
        @DefaultValue("4") int timeoutSegundos,
        @DefaultValue("1.3") double fatorTrajeto,
        @DefaultValue("25") double velocidadeMediaKmh
) {}
