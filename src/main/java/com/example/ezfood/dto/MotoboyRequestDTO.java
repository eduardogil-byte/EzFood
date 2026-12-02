package com.example.ezfood.dto;

import jakarta.validation.constraints.*;
import java.util.Locale;

public record MotoboyRequestDTO(
        @NotBlank(message = "é obrigatório")
        @Size(max = 255, message = "deve ter no máximo {max} caracteres")
        String nome,

        @NotBlank(message = "é obrigatório")
        @Size(max = 30, message = "deve ter no máximo {max} caracteres")
        String telefone,

        @NotBlank(message = "é obrigatório")
        @Email(message = "deve ser um e-mail válido")
        @Size(max = 255, message = "deve ter no máximo {max} caracteres")
        String email,

        @NotNull(message = "é obrigatório")
        Boolean ativo,

        @NotNull(message = "é obrigatório")
        Boolean disponivel
) {
    public MotoboyRequestDTO {
        nome = nome == null ? null : nome.strip();
        telefone = telefone == null ? null : telefone.strip();
        email = email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }
}
