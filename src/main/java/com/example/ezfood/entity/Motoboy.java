package com.example.ezfood.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Entidade Base 2: entregador que aceita e realiza as entregas. */
@Entity
public class Motoboy {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, length = 30)
    private String telefone;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private boolean ativo;

    @Column(nullable = false)
    private boolean disponivel;

    @Column(nullable = false, updatable = false)
    private LocalDateTime dataCadastro;

    /** Preenchido pela RN4 (atraso). Nulo quando o motoboy não está bloqueado. */
    private LocalDateTime bloqueadoAte;

    @OneToMany(mappedBy = "motoboy")
    private List<Entrega> entregas = new ArrayList<>();

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getTelefone() { return telefone; }
    public void setTelefone(String telefone) { this.telefone = telefone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
    public boolean isDisponivel() { return disponivel; }
    public void setDisponivel(boolean disponivel) { this.disponivel = disponivel; }
    public LocalDateTime getDataCadastro() { return dataCadastro; }
    public void setDataCadastro(LocalDateTime dataCadastro) { this.dataCadastro = dataCadastro; }
    public LocalDateTime getBloqueadoAte() { return bloqueadoAte; }
    public void setBloqueadoAte(LocalDateTime bloqueadoAte) { this.bloqueadoAte = bloqueadoAte; }
    public List<Entrega> getEntregas() { return entregas; }

    public boolean estaBloqueado(LocalDateTime agora) {
        return bloqueadoAte != null && agora.isBefore(bloqueadoAte);
    }
}
