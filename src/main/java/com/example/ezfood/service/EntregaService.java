package com.example.ezfood.service;

import com.example.ezfood.config.ParametrosEntrega;
import com.example.ezfood.dto.*;
import com.example.ezfood.entity.*;
import com.example.ezfood.exception.RecursoNaoEncontradoException;
import com.example.ezfood.exception.RegraNegocioException;
import com.example.ezfood.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Regras de negócio da entidade central (Entrega).
 *
 * RN1 Disponibilidade: só restaurante ativo cria; só motoboy ativo, disponível e não bloqueado aceita;
 *     só entrega DISPONIVEL pode ser aceita (bloqueio pessimista impede dois responsáveis).
 * RN2 Limites: o motoboy tem no máximo 1 entrega ativa; o destino precisa estar dentro do raio máximo.
 * RN3 Cálculos automáticos: distância, tempo estimado, frete, prazo, datas e status inicial.
 * RN4 Penalidade: entrega concluída após prazo + tolerância fica marcada como atrasada e o motoboy
 *     fica bloqueado para novas aceitações por algumas horas.
 */
@Service
@Transactional(readOnly = true)
public class EntregaService {
    private static final List<StatusEntrega> STATUS_ATIVOS =
            List.of(StatusEntrega.ACEITA, StatusEntrega.RETIRADA, StatusEntrega.EM_ROTA);
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    private final EntregaRepository entregas;
    private final MotoboyRepository motoboys;
    private final RestauranteRepository restaurantes;
    private final RotaService rotas;
    private final ParametrosEntrega parametros;
    private final Clock clock;

    public EntregaService(EntregaRepository entregas, MotoboyRepository motoboys,
                          RestauranteRepository restaurantes, RotaService rotas,
                          ParametrosEntrega parametros, Clock clock) {
        this.entregas = entregas;
        this.motoboys = motoboys;
        this.restaurantes = restaurantes;
        this.rotas = rotas;
        this.parametros = parametros;
        this.clock = clock;
    }

    @Transactional
    public EntregaResponseDTO cadastrar(EntregaRequestDTO dados) {
        // O restaurante fica bloqueado até o commit para coordenar com desativação/exclusão simultâneas.
        Restaurante restaurante = restaurantes.findByIdForUpdate(dados.restauranteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Restaurante não encontrado."));
        // RN1 - Disponibilidade
        if (!restaurante.isAtivo()) {
            throw new RegraNegocioException("Restaurante inativo não pode solicitar entregas.");
        }
        RotaService.Rota rota = rotas.calcular(restaurante.getLatitude(), restaurante.getLongitude(),
                dados.latitudeEntrega(), dados.longitudeEntrega());
        // RN2 - Limite de distância
        if (rota.distanciaKm() > parametros.raioMaximoKm()) {
            throw new RegraNegocioException("Endereço fora da área de entrega: %s km de distância (máximo %s km)."
                    .formatted(formatarKm(rota.distanciaKm()), formatarKm(parametros.raioMaximoKm())));
        }

        Entrega entrega = new Entrega();
        entrega.setRestaurante(restaurante);
        entrega.setEnderecoRetirada(restaurante.getEnderecoRetirada());
        entrega.setLatitudeRetirada(restaurante.getLatitude());
        entrega.setLongitudeRetirada(restaurante.getLongitude());
        entrega.setDescricaoConteudo(dados.descricaoConteudo().strip());
        entrega.setNomeDestinatario(dados.nomeDestinatario().strip());
        entrega.setEnderecoEntrega(dados.enderecoEntrega().strip());
        entrega.setLatitudeEntrega(dados.latitudeEntrega());
        entrega.setLongitudeEntrega(dados.longitudeEntrega());
        entrega.setReferenciaEntrega(textoOpcional(dados.referenciaEntrega()));
        entrega.setObservacoes(textoOpcional(dados.observacoes()));
        // RN3 - Cálculos automáticos (nenhum destes valores é aceito via JSON)
        entrega.setDistanciaKm(rota.distanciaKm());
        entrega.setTempoEstimadoMinutos(rota.minutos());
        entrega.setValorFrete(calcularFrete(rota.distanciaKm()));
        entrega.setDataCriacao(LocalDateTime.now(clock));
        entrega.setStatus(StatusEntrega.DISPONIVEL);
        return converter(entregas.save(entrega));
    }

    /** Simula distância, tempo e frete antes de criar a entrega (usado pelo mapa do frontend). */
    public RotaResponseDTO estimar(EstimativaEntregaRequestDTO dados) {
        Restaurante restaurante = buscarRestaurante(dados.restauranteId());
        RotaService.Rota rota = rotas.calcular(restaurante.getLatitude(), restaurante.getLongitude(),
                dados.latitude(), dados.longitude());
        return new RotaResponseDTO(rota.distanciaKm(), rota.minutos(), calcularFrete(rota.distanciaKm()),
                parametros.raioMaximoKm(), rota.distanciaKm() <= parametros.raioMaximoKm(),
                rota.rotaReal(), rota.trajeto());
    }

    /** Trajeto de uma entrega existente. Distância, tempo e frete são os registrados na criação. */
    public RotaResponseDTO rotaDaEntrega(Long id) {
        Entrega e = buscar(id);
        RotaService.Rota rota = rotas.calcular(e.getLatitudeRetirada(), e.getLongitudeRetirada(),
                e.getLatitudeEntrega(), e.getLongitudeEntrega());
        return new RotaResponseDTO(e.getDistanciaKm(), e.getTempoEstimadoMinutos(), e.getValorFrete(),
                parametros.raioMaximoKm(), e.getDistanciaKm() <= parametros.raioMaximoKm(),
                rota.rotaReal(), rota.trajeto());
    }

    public List<EntregaResponseDTO> listarTodos() {
        return converterLista(entregas.findAll());
    }

    public List<EntregaResponseDTO> listarDisponiveis() {
        return converterLista(entregas.findByStatus(StatusEntrega.DISPONIVEL));
    }

    public EntregaResponseDTO buscarPorId(Long id) {
        return converter(buscar(id));
    }

    public List<EntregaResponseDTO> listarPorRestaurante(Long id) {
        if (!restaurantes.existsById(id)) throw new RecursoNaoEncontradoException("Restaurante não encontrado.");
        return converterLista(entregas.findByRestauranteId(id));
    }

    public List<EntregaResponseDTO> listarPorMotoboy(Long id) {
        if (!motoboys.existsById(id)) throw new RecursoNaoEncontradoException("Motoboy não encontrado.");
        return converterLista(entregas.findByMotoboyId(id));
    }

    @Transactional
    public EntregaResponseDTO aceitar(Long id, AceitarEntregaRequestDTO dados) {
        // Ordem fixa de bloqueio: entrega, depois motoboy. Ambos ficam bloqueados até o commit.
        Entrega entrega = buscarParaAtualizar(id);
        if (entrega.getStatus() != StatusEntrega.DISPONIVEL) {
            throw new RegraNegocioException("Entrega não está disponível.");
        }
        Motoboy motoboy = motoboys.findByIdForUpdate(dados.motoboyId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Motoboy não encontrado."));
        LocalDateTime agora = LocalDateTime.now(clock);

        // RN1 - Disponibilidade do motoboy
        if (!motoboy.isAtivo() || !motoboy.isDisponivel()) {
            throw new RegraNegocioException("Motoboy deve estar ativo e disponível.");
        }
        // RN4 - Bloqueio por atraso ainda vigente
        if (motoboy.estaBloqueado(agora)) {
            throw new RegraNegocioException("Motoboy bloqueado até " + motoboy.getBloqueadoAte().format(HORA)
                    + " por atraso em entrega anterior.");
        }
        // RN2 - Limite de uma entrega ativa (o bloqueio do motoboy serializa aceitações simultâneas)
        if (entregas.existsByMotoboyIdAndStatusIn(motoboy.getId(), STATUS_ATIVOS)) {
            throw new RegraNegocioException("Motoboy já possui uma entrega ativa.");
        }

        entrega.setMotoboy(motoboy);
        entrega.setStatus(StatusEntrega.ACEITA);
        entrega.setDataAceitacao(agora);
        // RN3 - Prazo = aceitação + margem de retirada + tempo estimado da rota
        entrega.setPrazoEntrega(agora.plusMinutes(parametros.minutosRetirada() + entrega.getTempoEstimadoMinutos()));
        return converter(entrega);
    }

    @Transactional
    public EntregaResponseDTO atualizarStatus(Long id, StatusEntregaRequestDTO dados) {
        Entrega entrega = buscarParaAtualizar(id);
        StatusEntrega novo = dados.status();
        boolean valida = switch (entrega.getStatus()) {
            case DISPONIVEL -> novo == StatusEntrega.CANCELADA;
            case ACEITA -> novo == StatusEntrega.RETIRADA;
            case RETIRADA -> novo == StatusEntrega.EM_ROTA;
            case EM_ROTA -> novo == StatusEntrega.ENTREGUE;
            case ENTREGUE, CANCELADA -> false;
        };
        if (!valida) {
            throw new RegraNegocioException("Transição de status não permitida: %s → %s."
                    .formatted(entrega.getStatus(), novo));
        }
        entrega.setStatus(novo);
        if (novo == StatusEntrega.ENTREGUE) concluir(entrega);
        return converter(entrega);
    }

    /** RN4 - Penalidade por atraso na conclusão. */
    private void concluir(Entrega entrega) {
        LocalDateTime agora = LocalDateTime.now(clock);
        entrega.setDataConclusao(agora);
        LocalDateTime prazo = entrega.getPrazoEntrega();
        boolean atrasada = prazo != null && agora.isAfter(prazo.plusMinutes(parametros.toleranciaAtrasoMinutos()));
        entrega.setAtrasada(atrasada);
        if (atrasada) {
            Motoboy motoboy = motoboys.findByIdForUpdate(entrega.getMotoboy().getId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Motoboy não encontrado."));
            motoboy.setBloqueadoAte(agora.plusHours(parametros.horasBloqueio()));
        }
    }

    /** RN3 - Frete = taxa base + valor por km × distância, arredondado em centavos. */
    BigDecimal calcularFrete(double distanciaKm) {
        return parametros.taxaBase()
                .add(parametros.valorPorKm().multiply(BigDecimal.valueOf(distanciaKm)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Restaurante buscarRestaurante(Long id) {
        return restaurantes.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Restaurante não encontrado."));
    }

    private Entrega buscar(Long id) {
        return entregas.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega não encontrada."));
    }

    private Entrega buscarParaAtualizar(Long id) {
        return entregas.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Entrega não encontrada."));
    }

    private static String textoOpcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private static String formatarKm(double km) {
        return BigDecimal.valueOf(km).setScale(1, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private List<EntregaResponseDTO> converterLista(List<Entrega> lista) {
        return lista.stream().map(this::converter).toList();
    }

    private EntregaResponseDTO converter(Entrega e) {
        Motoboy m = e.getMotoboy();
        return new EntregaResponseDTO(e.getId(), e.getRestaurante().getId(), e.getRestaurante().getNome(),
                m == null ? null : m.getId(), m == null ? null : m.getNome(),
                e.getDescricaoConteudo(), e.getNomeDestinatario(),
                e.getEnderecoRetirada(), e.getLatitudeRetirada(), e.getLongitudeRetirada(),
                e.getEnderecoEntrega(), e.getLatitudeEntrega(), e.getLongitudeEntrega(),
                e.getReferenciaEntrega(), e.getObservacoes(),
                e.getDistanciaKm(), e.getTempoEstimadoMinutos(), e.getValorFrete(),
                e.getDataCriacao(), e.getDataAceitacao(), e.getPrazoEntrega(), e.getDataConclusao(),
                e.getAtrasada(), e.getStatus());
    }
}
