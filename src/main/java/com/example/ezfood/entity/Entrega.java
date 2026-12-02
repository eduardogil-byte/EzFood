package com.example.ezfood.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Entidade Central: relaciona um Restaurante (1:N) e um Motoboy (1:N). */
@Entity
@Table(indexes = {
    @Index(name = "idx_entrega_status", columnList = "status"),
    @Index(name = "idx_entrega_motoboy_status", columnList = "motoboy_id,status"),
    @Index(name = "idx_entrega_restaurante", columnList = "restaurante_id")
})
public class Entrega {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "restaurante_id", nullable = false)
    private Restaurante restaurante;

    /** Nulo até um motoboy aceitar a entrega. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "motoboy_id")
    private Motoboy motoboy;

    @Column(nullable = false, length = 500)
    private String descricaoConteudo;

    @Column(nullable = false)
    private String nomeDestinatario;

    // Retirada copiada do restaurante na criação, para preservar o histórico.
    @Column(nullable = false, length = 500, updatable = false)
    private String enderecoRetirada;

    @Column(nullable = false, updatable = false)
    private Double latitudeRetirada;

    @Column(nullable = false, updatable = false)
    private Double longitudeRetirada;

    @Column(nullable = false, length = 500)
    private String enderecoEntrega;

    @Column(nullable = false)
    private Double latitudeEntrega;

    @Column(nullable = false)
    private Double longitudeEntrega;

    @Column(length = 500)
    private String referenciaEntrega;

    @Column(length = 1000)
    private String observacoes;

    // Campos calculados pelo backend (RN3).
    @Column(nullable = false)
    private Double distanciaKm;

    @Column(nullable = false)
    private Integer tempoEstimadoMinutos;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorFrete;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dataCriacao;

    private LocalDateTime dataAceitacao;

    /** Prazo calculado na aceitação: aceitação + tempo de retirada + tempo estimado da rota. */
    private LocalDateTime prazoEntrega;

    private LocalDateTime dataConclusao;

    /** Preenchido na conclusão (RN4). */
    private Boolean atrasada;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusEntrega status;

    public Long getId() { return id; }
    public Restaurante getRestaurante() { return restaurante; }
    public void setRestaurante(Restaurante restaurante) { this.restaurante = restaurante; }
    public Motoboy getMotoboy() { return motoboy; }
    public void setMotoboy(Motoboy motoboy) { this.motoboy = motoboy; }
    public String getDescricaoConteudo() { return descricaoConteudo; }
    public void setDescricaoConteudo(String descricaoConteudo) { this.descricaoConteudo = descricaoConteudo; }
    public String getNomeDestinatario() { return nomeDestinatario; }
    public void setNomeDestinatario(String nomeDestinatario) { this.nomeDestinatario = nomeDestinatario; }
    public String getEnderecoRetirada() { return enderecoRetirada; }
    public void setEnderecoRetirada(String enderecoRetirada) { this.enderecoRetirada = enderecoRetirada; }
    public Double getLatitudeRetirada() { return latitudeRetirada; }
    public void setLatitudeRetirada(Double latitudeRetirada) { this.latitudeRetirada = latitudeRetirada; }
    public Double getLongitudeRetirada() { return longitudeRetirada; }
    public void setLongitudeRetirada(Double longitudeRetirada) { this.longitudeRetirada = longitudeRetirada; }
    public String getEnderecoEntrega() { return enderecoEntrega; }
    public void setEnderecoEntrega(String enderecoEntrega) { this.enderecoEntrega = enderecoEntrega; }
    public Double getLatitudeEntrega() { return latitudeEntrega; }
    public void setLatitudeEntrega(Double latitudeEntrega) { this.latitudeEntrega = latitudeEntrega; }
    public Double getLongitudeEntrega() { return longitudeEntrega; }
    public void setLongitudeEntrega(Double longitudeEntrega) { this.longitudeEntrega = longitudeEntrega; }
    public String getReferenciaEntrega() { return referenciaEntrega; }
    public void setReferenciaEntrega(String referenciaEntrega) { this.referenciaEntrega = referenciaEntrega; }
    public String getObservacoes() { return observacoes; }
    public void setObservacoes(String observacoes) { this.observacoes = observacoes; }
    public Double getDistanciaKm() { return distanciaKm; }
    public void setDistanciaKm(Double distanciaKm) { this.distanciaKm = distanciaKm; }
    public Integer getTempoEstimadoMinutos() { return tempoEstimadoMinutos; }
    public void setTempoEstimadoMinutos(Integer tempoEstimadoMinutos) { this.tempoEstimadoMinutos = tempoEstimadoMinutos; }
    public BigDecimal getValorFrete() { return valorFrete; }
    public void setValorFrete(BigDecimal valorFrete) { this.valorFrete = valorFrete; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
    public void setDataCriacao(LocalDateTime dataCriacao) { this.dataCriacao = dataCriacao; }
    public LocalDateTime getDataAceitacao() { return dataAceitacao; }
    public void setDataAceitacao(LocalDateTime dataAceitacao) { this.dataAceitacao = dataAceitacao; }
    public LocalDateTime getPrazoEntrega() { return prazoEntrega; }
    public void setPrazoEntrega(LocalDateTime prazoEntrega) { this.prazoEntrega = prazoEntrega; }
    public LocalDateTime getDataConclusao() { return dataConclusao; }
    public void setDataConclusao(LocalDateTime dataConclusao) { this.dataConclusao = dataConclusao; }
    public Boolean getAtrasada() { return atrasada; }
    public void setAtrasada(Boolean atrasada) { this.atrasada = atrasada; }
    public StatusEntrega getStatus() { return status; }
    public void setStatus(StatusEntrega status) { this.status = status; }
}
