package com.example.ezfood;

import com.example.ezfood.dto.*;
import com.example.ezfood.entity.StatusEntrega;
import com.example.ezfood.repository.*;
import com.example.ezfood.service.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ezfood-tests;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "spring.jpa.open-in-view=false",
        // Testes sem internet: a rota usa a estimativa em linha reta, que é determinística.
        "ezfood.rotas.osrm-habilitado=false"
})
@Import(EzFoodApiTests.Tempo.class)
class EzFoodApiTests {

    static final Instant INICIO = Instant.parse("2026-11-17T15:00:00Z");

    // Restaurante no MASP (Av. Paulista) e destino 0,01° ao norte:
    // 1,112 km em linha reta × 1,3 = 1,45 km; 1,45 km a 25 km/h = 4 min; frete 5,00 + 1,50 × 1,45 = 7,18
    static final double LAT_RESTAURANTE = -23.5614, LNG_RESTAURANTE = -46.6558;
    static final double LAT_DESTINO = -23.5514, LNG_DESTINO = -46.6558;
    static final double LAT_LONGE = -23.3614; // ~28,9 km: fora do raio de 15 km

    /** Relógio controlado pelo teste, para simular a passagem do tempo (RN4). */
    static class RelogioDeTeste extends Clock {
        private final AtomicReference<Instant> agora = new AtomicReference<>(INICIO);
        void reiniciar() { agora.set(INICIO); }
        void avancar(Duration tempo) { agora.updateAndGet(instante -> instante.plus(tempo)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return Clock.fixed(agora.get(), zona); }
        @Override public Instant instant() { return agora.get(); }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Tempo {
        @Bean @Primary
        RelogioDeTeste testClock() {
            return new RelogioDeTeste();
        }
    }

    @Autowired WebApplicationContext context;
    @Autowired EntregaRepository entregaRepository;
    @Autowired MotoboyRepository motoboys;
    @Autowired RestauranteRepository restaurantes;
    @Autowired RestauranteService restauranteService;
    @Autowired MotoboyService motoboyService;
    @Autowired EntregaService entregas;
    @Autowired RelogioDeTeste relogio;

    MockMvc mvc;
    Long restauranteId;
    Long motoboyId;

    @BeforeEach
    void preparar() {
        relogio.reiniciar();
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        entregaRepository.deleteAll();
        motoboys.deleteAll();
        restaurantes.deleteAll();
        restauranteId = restauranteService.cadastrar(restaurante(true, "Rua A, 10")).id();
        motoboyId = cadastrarMotoboy("ana@example.com", true, true);
    }

    RestauranteRequestDTO restaurante(boolean ativo, String endereco) {
        return new RestauranteRequestDTO("Burgers", "12345678000190", "Hamburgueria", endereco,
                LAT_RESTAURANTE, LNG_RESTAURANTE, ativo);
    }

    Long cadastrarMotoboy(String email, boolean ativo, boolean disponivel) {
        return motoboyService.cadastrar(new MotoboyRequestDTO(
                "Ana", "11999999999", email, ativo, disponivel)).id();
    }

    EntregaResponseDTO criarEntrega() {
        return entregas.cadastrar(new EntregaRequestDTO(restauranteId, "Duas marmitas", "João",
                "Rua B, 20", LAT_DESTINO, LNG_DESTINO, null, "Portaria"));
    }

    String jsonEntrega(double latitude) {
        return """
                {"restauranteId":%d,"descricaoConteudo":"Marmitas","nomeDestinatario":"João",
                 "enderecoEntrega":"Rua B, 20","latitudeEntrega":%s,"longitudeEntrega":%s}
                """.formatted(restauranteId, latitude, LNG_DESTINO);
    }

    ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions patchJson(String url, String json) throws Exception {
        return mvc.perform(patch(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    ResultActions aceitar(Long entrega, Long motoboy) throws Exception {
        return patchJson("/entregas/" + entrega + "/aceitar", "{\"motoboyId\":" + motoboy + "}");
    }

    ResultActions alterarStatus(Long id, StatusEntrega novo) throws Exception {
        return patchJson("/entregas/" + id + "/status", "{\"status\":\"" + novo + "\"}");
    }

    ResultActions concluir(Long id) throws Exception {
        alterarStatus(id, StatusEntrega.RETIRADA).andExpect(status().isOk());
        alterarStatus(id, StatusEntrega.EM_ROTA).andExpect(status().isOk());
        return alterarStatus(id, StatusEntrega.ENTREGUE).andExpect(status().isOk());
    }

    // ---------- Cadastros das entidades base ----------

    @Test
    void cadastrarRestauranteComCoordenadas() throws Exception {
        postJson("/restaurantes", """
                {"nome":"Pizza","cnpj":"98.765.432/0001-10","categoria":"Pizzaria",
                 "enderecoRetirada":"Rua C, 30","latitude":-23.55,"longitude":-46.63,"ativo":true}
                """).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.cnpj").value("98765432000110"))
                .andExpect(jsonPath("$.enderecoRetirada").value("Rua C, 30"))
                .andExpect(jsonPath("$.latitude").value(-23.55))
                .andExpect(jsonPath("$.longitude").value(-46.63));
    }

    @Test
    void cadastrarMotoboy() throws Exception {
        postJson("/motoboys", """
                {"nome":"Beto","telefone":"11988888888","email":" BETO@example.com ",
                 "ativo":true,"disponivel":true}
                """).andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("beto@example.com"))
                .andExpect(jsonPath("$.dataCadastro").value("2026-11-17T15:00:00"))
                .andExpect(jsonPath("$.bloqueadoAte").isEmpty());
    }

    @Test
    void buscasPorNome() throws Exception {
        mvc.perform(get("/restaurantes/busca").param("nome", "burg"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/motoboys/busca").param("nome", "AN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(motoboyId));
        mvc.perform(get("/motoboys/busca").param("nome", "zzz")).andExpect(content().json("[]"));
    }

    // ---------- RN3: cálculos automáticos ----------

    @Test
    void criarEntregaCalculaDistanciaTempoEFrete() throws Exception {
        postJson("/entregas", """
                {"restauranteId":%d,"descricaoConteudo":"Marmitas","nomeDestinatario":"João",
                 "enderecoEntrega":"Rua B, 20","latitudeEntrega":%s,"longitudeEntrega":%s,
                 "status":"ENTREGUE","motoboyId":%d,"distanciaKm":0.1,"valorFrete":0.01,
                 "dataCriacao":"2000-01-01T00:00:00","dataAceitacao":"2000-01-01T00:00:00",
                 "dataConclusao":"2000-01-01T00:00:00"}
                """.formatted(restauranteId, LAT_DESTINO, LNG_DESTINO, motoboyId))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DISPONIVEL"))
                .andExpect(jsonPath("$.enderecoRetirada").value("Rua A, 10"))
                .andExpect(jsonPath("$.latitudeRetirada").value(LAT_RESTAURANTE))
                .andExpect(jsonPath("$.latitudeEntrega").value(LAT_DESTINO))
                .andExpect(jsonPath("$.distanciaKm").value(1.45))
                .andExpect(jsonPath("$.tempoEstimadoMinutos").value(4))
                .andExpect(jsonPath("$.valorFrete").value(7.18))
                .andExpect(jsonPath("$.motoboyId").isEmpty())
                .andExpect(jsonPath("$.dataAceitacao").isEmpty())
                .andExpect(jsonPath("$.prazoEntrega").isEmpty())
                .andExpect(jsonPath("$.dataConclusao").isEmpty())
                .andExpect(jsonPath("$.atrasada").isEmpty())
                .andExpect(jsonPath("$.dataCriacao").value("2026-11-17T15:00:00"));
    }

    @Test
    void aceitacaoCalculaPrazoDeEntrega() throws Exception {
        Long id = criarEntrega().id();
        // 15:00 + 15 min de retirada + 4 min de rota
        aceitar(id, motoboyId).andExpect(status().isOk())
                .andExpect(jsonPath("$.prazoEntrega").value("2026-11-17T15:19:00"));
    }

    @Test
    void estimativaAntesDeCriarAEntrega() throws Exception {
        mvc.perform(get("/entregas/estimativa").param("restauranteId", restauranteId.toString())
                        .param("latitude", String.valueOf(LAT_DESTINO)).param("longitude", String.valueOf(LNG_DESTINO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distanciaKm").value(1.45))
                .andExpect(jsonPath("$.tempoEstimadoMinutos").value(4))
                .andExpect(jsonPath("$.valorFrete").value(7.18))
                .andExpect(jsonPath("$.raioMaximoKm").value(15.0))
                .andExpect(jsonPath("$.dentroDoRaio").value(true))
                .andExpect(jsonPath("$.rotaReal").value(false))
                .andExpect(jsonPath("$.trajeto.length()").value(2))
                .andExpect(jsonPath("$.trajeto[0][0]").value(LAT_RESTAURANTE))
                .andExpect(jsonPath("$.trajeto[1][0]").value(LAT_DESTINO));
        mvc.perform(get("/entregas/estimativa").param("restauranteId", restauranteId.toString())
                        .param("latitude", String.valueOf(LAT_LONGE)).param("longitude", String.valueOf(LNG_DESTINO)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dentroDoRaio").value(false));
        mvc.perform(get("/entregas/estimativa").param("restauranteId", "999999")
                        .param("latitude", "-23.5").param("longitude", "-46.6"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/entregas/estimativa").param("restauranteId", restauranteId.toString())
                        .param("latitude", "100").param("longitude", "-46.6"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.mensagem", containsString("latitude")));
        mvc.perform(get("/entregas/estimativa").param("latitude", "-23.5").param("longitude", "-46.6"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rotaDeEntregaExistente() throws Exception {
        Long id = criarEntrega().id();
        mvc.perform(get("/entregas/{id}/rota", id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.distanciaKm").value(1.45))
                .andExpect(jsonPath("$.trajeto.length()").value(2));
        mvc.perform(get("/entregas/999999/rota")).andExpect(status().isNotFound());
    }

    // ---------- RN1: disponibilidade ----------

    @Test
    void restauranteInativoNaoCriaEntrega() throws Exception {
        restauranteService.atualizar(restauranteId, restaurante(false, "Rua A, 10"));
        postJson("/entregas", jsonEntrega(LAT_DESTINO)).andExpect(status().isConflict());
        assertThat(entregaRepository.count()).isZero();
    }

    @Test
    void aceitarRetiraDaListaDisponivelEImpedeSegundaAceitacao() throws Exception {
        Long id = criarEntrega().id();
        mvc.perform(get("/entregas/disponiveis")).andExpect(jsonPath("$[0].id").value(id));
        aceitar(id, motoboyId).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACEITA"))
                .andExpect(jsonPath("$.motoboyId").value(motoboyId))
                .andExpect(jsonPath("$.dataAceitacao").value("2026-11-17T15:00:00"));
        mvc.perform(get("/entregas/disponiveis")).andExpect(content().json("[]"));
        aceitar(id, cadastrarMotoboy("beto@example.com", true, true))
                .andExpect(status().isConflict());
        aceitar(id, motoboyId).andExpect(status().isConflict());
    }

    @ParameterizedTest
    @CsvSource({"false,true", "true,false", "false,false"})
    void somenteMotoboyAtivoDisponivelAceita(boolean ativo, boolean disponivel) throws Exception {
        Long outro = cadastrarMotoboy("outro@example.com", ativo, disponivel);
        aceitar(criarEntrega().id(), outro).andExpect(status().isConflict());
    }

    // ---------- RN2: limites ----------

    @Test
    void limiteUmaEntregaEConclusaoLiberaVaga() throws Exception {
        Long primeira = criarEntrega().id();
        Long segunda = criarEntrega().id();
        aceitar(primeira, motoboyId).andExpect(status().isOk());
        aceitar(segunda, motoboyId).andExpect(status().isConflict());
        alterarStatus(primeira, StatusEntrega.RETIRADA).andExpect(status().isOk());
        aceitar(segunda, motoboyId).andExpect(status().isConflict());
        alterarStatus(primeira, StatusEntrega.EM_ROTA).andExpect(status().isOk());
        aceitar(segunda, motoboyId).andExpect(status().isConflict());
        alterarStatus(primeira, StatusEntrega.ENTREGUE).andExpect(status().isOk())
                .andExpect(jsonPath("$.dataConclusao").value("2026-11-17T15:00:00"));
        aceitar(segunda, motoboyId).andExpect(status().isOk());
    }

    @Test
    void destinoForaDoRaioMaximoNaoECriado() throws Exception {
        postJson("/entregas", jsonEntrega(LAT_LONGE)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", containsString("15,0 km")));
        assertThat(entregaRepository.count()).isZero();
    }

    // ---------- RN4: penalidade por atraso ----------

    @ParameterizedTest
    @CsvSource({"25,false", "29,false", "30,true", "60,true"})
    void conclusaoAposPrazoMaisToleranciaMarcaAtraso(long minutosAteConcluir, boolean atrasada) throws Exception {
        Long id = criarEntrega().id();
        aceitar(id, motoboyId).andExpect(status().isOk()); // prazo 15:19, tolerância até 15:29
        relogio.avancar(Duration.ofMinutes(minutosAteConcluir));
        concluir(id).andExpect(jsonPath("$.atrasada").value(atrasada));
        mvc.perform(get("/motoboys/{id}", motoboyId)).andExpect(status().isOk())
                .andExpect(atrasada
                        ? jsonPath("$.bloqueadoAte").value(LocalDateTime.ofInstant(INICIO, ZoneOffset.UTC)
                                .plusMinutes(minutosAteConcluir).plusHours(2).toString() + ":00")
                        : jsonPath("$.bloqueadoAte").isEmpty());
    }

    @Test
    void motoboyBloqueadoNaoAceitaAteOFimDoBloqueio() throws Exception {
        Long primeira = criarEntrega().id();
        aceitar(primeira, motoboyId).andExpect(status().isOk());
        relogio.avancar(Duration.ofMinutes(40));
        concluir(primeira).andExpect(jsonPath("$.atrasada").value(true)); // bloqueado até 17:40

        Long segunda = criarEntrega().id();
        aceitar(segunda, motoboyId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem", containsString("17/11")))
                .andExpect(jsonPath("$.mensagem", containsString("17:40")));
        relogio.avancar(Duration.ofMinutes(119)); // 17:39
        aceitar(segunda, motoboyId).andExpect(status().isConflict());
        relogio.avancar(Duration.ofMinutes(1)); // 17:40: bloqueio encerrado
        aceitar(segunda, motoboyId).andExpect(status().isOk());
        mvc.perform(get("/motoboys/{id}", motoboyId)).andExpect(jsonPath("$.bloqueadoAte").isEmpty());
    }

    // ---------- Transições de status ----------

    static Stream<Arguments> transicoes() {
        return Arrays.stream(StatusEntrega.values()).flatMap(origem ->
                Arrays.stream(StatusEntrega.values()).map(destino -> Arguments.of(origem, destino)));
    }

    @ParameterizedTest
    @MethodSource("transicoes")
    void matrizDeTransicoes(StatusEntrega origem, StatusEntrega destino) throws Exception {
        Long id = criarEntrega().id();
        if (origem == StatusEntrega.CANCELADA) {
            alterarStatus(id, origem).andExpect(status().isOk());
        } else if (origem != StatusEntrega.DISPONIVEL) {
            aceitar(id, motoboyId).andExpect(status().isOk());
            for (StatusEntrega etapa : List.of(StatusEntrega.RETIRADA, StatusEntrega.EM_ROTA, StatusEntrega.ENTREGUE)) {
                if (entregas.buscarPorId(id).status() == origem) break;
                alterarStatus(id, etapa).andExpect(status().isOk());
            }
        }
        boolean permitida = switch (origem) {
            case DISPONIVEL -> destino == StatusEntrega.CANCELADA;
            case ACEITA -> destino == StatusEntrega.RETIRADA;
            case RETIRADA -> destino == StatusEntrega.EM_ROTA;
            case EM_ROTA -> destino == StatusEntrega.ENTREGUE;
            case ENTREGUE, CANCELADA -> false;
        };
        alterarStatus(id, destino).andExpect(permitida ? status().isOk() : status().isConflict());
        assertThat(entregas.buscarPorId(id).status()).isEqualTo(permitida ? destino : origem);
    }

    @Test
    void cancelamentoFinalEDadosHistoricos() throws Exception {
        Long id = criarEntrega().id();
        restauranteService.atualizar(restauranteId, new RestauranteRequestDTO("Burgers", "12345678000190",
                "Hamburgueria", "Novo endereço", -23.60, -46.70, true));
        EntregaResponseDTO historico = entregas.buscarPorId(id);
        assertThat(historico.enderecoRetirada()).isEqualTo("Rua A, 10");
        assertThat(historico.latitudeRetirada()).isEqualTo(LAT_RESTAURANTE);
        alterarStatus(id, StatusEntrega.CANCELADA).andExpect(status().isOk());
        aceitar(id, motoboyId).andExpect(status().isConflict());
        mvc.perform(delete("/restaurantes/{id}", restauranteId)).andExpect(status().isConflict());
        assertThat(entregas.buscarPorId(id).dataConclusao()).isNull();
    }

    // ---------- Consultas, atualizações e exclusões ----------

    @Test
    void consultasAtualizacoesEExclusao() throws Exception {
        Long id = criarEntrega().id();
        aceitar(id, motoboyId).andExpect(status().isOk());
        for (String url : List.of("/restaurantes", "/motoboys", "/entregas",
                "/restaurantes/" + restauranteId + "/entregas", "/motoboys/" + motoboyId + "/entregas")) {
            mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        }
        for (String url : List.of("/restaurantes/" + restauranteId, "/motoboys/" + motoboyId, "/entregas/" + id)) {
            mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.id").isNumber());
        }
        patchJson("/motoboys/" + motoboyId + "/disponibilidade", "{\"disponivel\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.disponivel").value(false));
        mvc.perform(put("/motoboys/{id}", motoboyId).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Ana Silva","email":"ana@example.com","telefone":"11999999999",
                 "ativo":true,"disponivel":true}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Ana Silva"));
        mvc.perform(put("/restaurantes/{id}", restauranteId).contentType(MediaType.APPLICATION_JSON).content("""
                {"nome":"Burgers","cnpj":"12345678000190","categoria":"Hamburgueria",
                 "enderecoRetirada":"Rua Nova","latitude":-23.6,"longitude":-46.7,"ativo":false}
                """)).andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.latitude").value(-23.6));
        Long semEntregas = restauranteService.cadastrar(new RestauranteRequestDTO(
                "Pizza", "98765432000110", "Pizzaria", "Rua C", -23.5, -46.6, true)).id();
        mvc.perform(delete("/restaurantes/{id}", semEntregas)).andExpect(status().isNoContent());
        mvc.perform(get("/restaurantes/{id}", semEntregas)).andExpect(status().isNotFound());
    }

    @Test
    void exclusaoDeMotoboyBloqueadaComHistorico() throws Exception {
        aceitar(criarEntrega().id(), motoboyId).andExpect(status().isOk());
        mvc.perform(delete("/motoboys/{id}", motoboyId)).andExpect(status().isConflict());
        Long semEntregas = cadastrarMotoboy("livre@example.com", true, true);
        mvc.perform(delete("/motoboys/{id}", semEntregas)).andExpect(status().isNoContent());
        mvc.perform(get("/motoboys/{id}", semEntregas)).andExpect(status().isNotFound());
        mvc.perform(delete("/motoboys/999999")).andExpect(status().isNotFound());
    }

    // ---------- DTOs e erros HTTP ----------

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/restaurantes|{}", "/motoboys|{}", "/entregas|{}",
            "/motoboys|{\"nome\":\"Ana\",\"telefone\":\"1\",\"email\":\"invalido\",\"ativo\":true,\"disponivel\":true}",
            "/entregas|{\"restauranteId\":-1,\"descricaoConteudo\":\" \",\"nomeDestinatario\":\"João\",\"enderecoEntrega\":\"Rua B\",\"latitudeEntrega\":-23.5,\"longitudeEntrega\":-46.6}",
            "/entregas|{\"restauranteId\":1,\"descricaoConteudo\":\"X\",\"nomeDestinatario\":\"João\",\"enderecoEntrega\":\"Rua B\"}",
            "/restaurantes|{\"nome\":\"P\",\"cnpj\":\"98765432000110\",\"categoria\":\"C\",\"enderecoRetirada\":\"Rua\",\"latitude\":-91,\"longitude\":0,\"ativo\":true}"
    })
    void dtoInvalidoRetorna400(String url, String json) throws Exception {
        postJson(url, json).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void errosHttpEDuplicidades() throws Exception {
        postJson("/motoboys", """
                {"nome":"Ana","telefone":"1","email":"ANA@example.com","ativo":true,"disponivel":true}
                """).andExpect(status().isConflict());
        postJson("/restaurantes", """
                {"nome":"Burgers","cnpj":"12.345.678/0001-90","categoria":"Hamburgueria",
                 "enderecoRetirada":"Rua A","latitude":-23.5,"longitude":-46.6,"ativo":true}
                """).andExpect(status().isConflict());
        for (String url : List.of("/restaurantes/999999", "/motoboys/999999", "/entregas/999999",
                "/restaurantes/999999/entregas", "/motoboys/999999/entregas", "/rota-inexistente")) {
            mvc.perform(get(url)).andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404));
        }
        Long id = criarEntrega().id();
        aceitar(999999L, motoboyId).andExpect(status().isNotFound());
        aceitar(id, 999999L).andExpect(status().isNotFound());
        patchJson("/entregas/" + id + "/aceitar", "{}").andExpect(status().isBadRequest());
        patchJson("/entregas/" + id + "/aceitar", "{\"motoboyId\":0}").andExpect(status().isBadRequest());
        patchJson("/entregas/" + id + "/status", "{\"status\":\"INEXISTENTE\"}").andExpect(status().isBadRequest());
        patchJson("/entregas/" + id + "/status", "{}").andExpect(status().isBadRequest());
        patchJson("/motoboys/" + motoboyId + "/disponibilidade", "{}").andExpect(status().isBadRequest());
        mvc.perform(get("/entregas/abc")).andExpect(status().isBadRequest());
        postJson("/entregas", "{").andExpect(status().isBadRequest());
        mvc.perform(put("/entregas/{id}", id)).andExpect(status().isMethodNotAllowed());
    }

    // ---------- Concorrência ----------

    @RepeatedTest(3)
    void concorrenciaNaMesmaEntregaRetorna200E409() throws Exception {
        Long id = criarEntrega().id();
        Long outro = cadastrarMotoboy("outro@example.com", true, true);
        assertThat(aceitarSimultaneamente(id, motoboyId, id, outro)).containsExactlyInAnyOrder(200, 409);
        EntregaResponseDTO resultado = entregas.buscarPorId(id);
        assertThat(resultado.status()).isEqualTo(StatusEntrega.ACEITA);
        assertThat(resultado.motoboyId()).isIn(motoboyId, outro);
        assertThat(resultado.dataAceitacao()).isEqualTo(LocalDateTime.now(relogio));
    }

    @RepeatedTest(3)
    void concorrenciaMesmoMotoboyEmEntregasDiferentes() throws Exception {
        Long primeira = criarEntrega().id();
        Long segunda = criarEntrega().id();
        assertThat(aceitarSimultaneamente(primeira, motoboyId, segunda, motoboyId))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(entregas.listarPorMotoboy(motoboyId)).hasSize(1);
        assertThat(entregas.listarDisponiveis()).hasSize(1);
    }

    List<Integer> aceitarSimultaneamente(Long primeira, Long primeiroMotoboy,
                                        Long segunda, Long segundoMotoboy) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);
        try {
            Future<Integer> a = executor.submit(() -> executarAceitacao(prontas, iniciar, primeira, primeiroMotoboy));
            Future<Integer> b = executor.submit(() -> executarAceitacao(prontas, iniciar, segunda, segundoMotoboy));
            assertThat(prontas.await(5, TimeUnit.SECONDS)).isTrue();
            iniciar.countDown();
            return List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
        } finally {
            iniciar.countDown();
            executor.shutdownNow();
            assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
        }
    }

    int executarAceitacao(CountDownLatch prontas, CountDownLatch iniciar, Long id, Long motoboy) throws Exception {
        prontas.countDown();
        if (!iniciar.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Tempo de início excedido");
        return aceitar(id, motoboy).andReturn().getResponse().getStatus();
    }
}
