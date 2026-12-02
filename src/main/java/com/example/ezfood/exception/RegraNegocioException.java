package com.example.ezfood.exception;

/** Violação de regra de negócio. Convertida em HTTP 409 pelo GlobalExceptionHandler. */
public class RegraNegocioException extends RuntimeException {
    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
