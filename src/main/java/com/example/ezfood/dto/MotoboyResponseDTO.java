package com.example.ezfood.dto;

import java.time.LocalDateTime;

/** bloqueadoAte só vem preenchido enquanto o bloqueio por atraso (RN4) estiver valendo. */
public record MotoboyResponseDTO(Long id, String nome, String telefone, String email,
        boolean ativo, boolean disponivel, LocalDateTime dataCadastro, LocalDateTime bloqueadoAte) {}
