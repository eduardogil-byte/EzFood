package com.example.ezfood.service;

import com.example.ezfood.config.ParametrosRota;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.time.Duration;
import java.util.List;

/**
 * Calcula distância, tempo e trajeto entre dois pontos.
 *
 * Primeiro consulta o OSRM (roteador gratuito sobre os mapas do OpenStreetMap), que devolve a
 * rota real pelas ruas. Se o serviço estiver desligado, lento ou fora do ar, usa a distância em
 * linha reta (fórmula de Haversine) multiplicada por um fator de trajeto. Assim o cadastro de
 * entregas nunca depende da disponibilidade de um serviço externo.
 */
@Service
public class RotaService {

    private static final Logger log = LoggerFactory.getLogger(RotaService.class);
    private static final double RAIO_TERRA_KM = 6371.0088;

    private final ParametrosRota parametros;
    private final RestClient osrm;

    public RotaService(ParametrosRota parametros) {
        this.parametros = parametros;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(parametros.timeoutSegundos()));
        fabrica.setReadTimeout(Duration.ofSeconds(parametros.timeoutSegundos()));
        this.osrm = RestClient.builder()
                .requestFactory(fabrica)
                .defaultHeader(HttpHeaders.USER_AGENT, "EzFood/1.0 (trabalho academico)")
                .build();
    }

    /**
     * @param distanciaKm   distância percorrida, com duas casas decimais
     * @param minutos       tempo estimado de deslocamento, arredondado para cima (mínimo 1)
     * @param trajeto       pontos [latitude, longitude] da rota
     * @param rotaReal      true se veio do OSRM; false se é estimativa em linha reta
     */
    public record Rota(double distanciaKm, int minutos, List<List<Double>> trajeto, boolean rotaReal) {}

    public Rota calcular(double latOrigem, double lngOrigem, double latDestino, double lngDestino) {
        if (parametros.osrmHabilitado()) {
            try {
                Rota rota = consultarOsrm(latOrigem, lngOrigem, latDestino, lngDestino);
                if (rota != null) return rota;
                log.warn("OSRM não encontrou rota; usando estimativa em linha reta.");
            } catch (RuntimeException ex) {
                log.warn("OSRM indisponível ({}); usando estimativa em linha reta.", ex.getMessage());
            }
        }
        return estimarEmLinhaReta(latOrigem, lngOrigem, latDestino, lngDestino);
    }

    Rota estimarEmLinhaReta(double latOrigem, double lngOrigem, double latDestino, double lngDestino) {
        double distancia = distanciaLinhaRetaKm(latOrigem, lngOrigem, latDestino, lngDestino)
                * parametros.fatorTrajeto();
        double minutos = distancia / parametros.velocidadeMediaKmh() * 60;
        List<List<Double>> trajeto = List.of(List.of(latOrigem, lngOrigem), List.of(latDestino, lngDestino));
        return new Rota(arredondar(distancia), minutosInteiros(minutos), trajeto, false);
    }

    /** Fórmula de Haversine: menor distância entre dois pontos na superfície da Terra. */
    public static double distanciaLinhaRetaKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * RAIO_TERRA_KM * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    private Rota consultarOsrm(double latOrigem, double lngOrigem, double latDestino, double lngDestino) {
        // O OSRM recebe longitude,latitude e devolve a geometria no mesmo formato.
        String base = parametros.osrmUrl().replaceAll("/+$", "");
        String pontos = coordenada(lngOrigem) + "," + coordenada(latOrigem) + ";"
                + coordenada(lngDestino) + "," + coordenada(latDestino);
        URI uri = URI.create(base + "/route/v1/driving/" + pontos + "?overview=simplified&geometries=geojson");

        RespostaOsrm resposta = osrm.get().uri(uri).retrieve().body(RespostaOsrm.class);
        if (resposta == null || !"Ok".equals(resposta.code())
                || resposta.routes() == null || resposta.routes().isEmpty()) {
            return null;
        }
        RotaOsrm rota = resposta.routes().get(0);
        List<List<Double>> trajeto = rota.geometry() == null || rota.geometry().coordinates() == null
                ? List.of(List.of(latOrigem, lngOrigem), List.of(latDestino, lngDestino))
                : rota.geometry().coordinates().stream().map(p -> List.of(p.get(1), p.get(0))).toList();
        return new Rota(arredondar(rota.distance() / 1000), minutosInteiros(rota.duration() / 60), trajeto, true);
    }

    private static String coordenada(double valor) {
        // Ponto como separador decimal, independente do idioma do sistema operacional.
        return BigDecimal.valueOf(valor).setScale(6, RoundingMode.HALF_UP).toPlainString();
    }

    private static double arredondar(double km) {
        return BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static int minutosInteiros(double minutos) {
        return (int) Math.max(1, Math.ceil(minutos));
    }

    // Formato da resposta do OSRM: https://project-osrm.org/docs/v5.24.0/api/#route-service
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RespostaOsrm(String code, List<RotaOsrm> routes) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RotaOsrm(double distance, double duration, GeometriaOsrm geometry) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GeometriaOsrm(List<List<Double>> coordinates) {}
}
