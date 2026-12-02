package com.example.ezfood.service;

import com.example.ezfood.config.ParametrosEntrega;
import com.example.ezfood.config.ParametrosRota;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Clock;

import static org.assertj.core.api.Assertions.*;

/** Testes unitários dos cálculos (sem Spring e sem internet). */
class CalculosDeEntregaTests {

    @Test
    void haversineEntreSaoPauloERio() {
        // Praça da Sé (SP) até o centro do Rio de Janeiro: ~361 km em linha reta.
        double km = RotaService.distanciaLinhaRetaKm(-23.5505, -46.6333, -22.9068, -43.1729);
        assertThat(km).isCloseTo(360.75, within(0.1));
        assertThat(RotaService.distanciaLinhaRetaKm(-23.5, -46.6, -23.5, -46.6)).isZero();
    }

    @Test
    void estimativaSemOsrmUsaFatorDeTrajetoEVelocidadeMedia() {
        RotaService rotas = new RotaService(new ParametrosRota(false, "http://localhost", 1, 1.3, 25));
        RotaService.Rota rota = rotas.calcular(-23.5614, -46.6558, -23.5514, -46.6558);
        assertThat(rota.distanciaKm()).isEqualTo(1.45);
        assertThat(rota.minutos()).isEqualTo(4);
        assertThat(rota.rotaReal()).isFalse();
        assertThat(rota.trajeto()).hasSize(2);
    }

    @Test
    void osrmForaDoArNaoImpedeOCalculo() {
        // Porta sem servidor: a conexão falha e o serviço usa a estimativa em linha reta.
        RotaService rotas = new RotaService(new ParametrosRota(true, "http://127.0.0.1:9", 1, 1.3, 25));
        RotaService.Rota rota = rotas.calcular(-23.5614, -46.6558, -23.5514, -46.6558);
        assertThat(rota.rotaReal()).isFalse();
        assertThat(rota.distanciaKm()).isEqualTo(1.45);
    }

    @Test
    void tempoMinimoDeUmMinuto() {
        RotaService rotas = new RotaService(new ParametrosRota(false, "http://localhost", 1, 1.3, 25));
        assertThat(rotas.calcular(-23.5614, -46.6558, -23.5614, -46.6558).minutos()).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"0.0,5.00", "1.45,7.18", "10.0,20.00", "3.33,10.00"})
    void freteEhTaxaBaseMaisValorPorKm(double km, String esperado) {
        EntregaService service = new EntregaService(null, null, null, null,
                new ParametrosEntrega(new BigDecimal("5.00"), new BigDecimal("1.50"), 15, 15, 10, 2),
                Clock.systemUTC());
        assertThat(service.calcularFrete(km)).isEqualByComparingTo(esperado);
    }
}
