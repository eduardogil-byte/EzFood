package com.example.ezfood.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Converte as exceções da aplicação em respostas JSON padronizadas. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 404 - Registro não encontrado
    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<Map<String, Object>> naoEncontrado(RecursoNaoEncontradoException ex) {
        return montarErro(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    // 409 - Regra de negócio violada
    @ExceptionHandler(RegraNegocioException.class)
    public ResponseEntity<Map<String, Object>> regraNegocio(RegraNegocioException ex) {
        return montarErro(HttpStatus.CONFLICT, ex.getMessage());
    }

    // 409 - Outra transação está alterando o mesmo registro
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> concorrencia(PessimisticLockingFailureException ex) {
        return montarErro(HttpStatus.CONFLICT, "Operação concorrente. Tente novamente.");
    }

    // 409 - Violação de unicidade ou chave estrangeira no banco
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> integridade(DataIntegrityViolationException ex) {
        return montarErro(HttpStatus.CONFLICT, "Conflito de integridade dos dados.");
    }

    // 400 - Bean Validation nos DTOs de corpo JSON (@Valid @RequestBody)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validacao(MethodArgumentNotValidException ex) {
        return erroDeValidacao(ex.getBindingResult());
    }

    // 400 - Bean Validation em DTOs preenchidos por parâmetros de consulta (@Valid @ModelAttribute)
    @ExceptionHandler(BindException.class)
    public ResponseEntity<Map<String, Object>> validacaoParametros(BindException ex) {
        return erroDeValidacao(ex.getBindingResult());
    }

    // 400 - JSON malformado ou valor incompatível (ex.: status inexistente)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> jsonInvalido(HttpMessageNotReadableException ex) {
        return montarErro(HttpStatus.BAD_REQUEST, "JSON inválido ou valor incompatível com o esperado.");
    }

    // 400 - Parâmetro de URL ausente ou com tipo errado (ex.: /entregas/abc)
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> parametroInvalido(Exception ex) {
        return montarErro(HttpStatus.BAD_REQUEST, "Parâmetro obrigatório ausente ou inválido.");
    }

    // 404 - Rota inexistente
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, Object>> rotaNaoEncontrada(NoResourceFoundException ex) {
        return montarErro(HttpStatus.NOT_FOUND, "Rota não encontrada.");
    }

    // Demais erros: mantém o status HTTP do Spring (405, 415...) ou responde 500 sem expor detalhes internos
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> inesperado(Exception ex) {
        if (ex instanceof ErrorResponse resposta) {
            HttpStatus status = HttpStatus.valueOf(resposta.getStatusCode().value());
            return montarErro(status, status.getReasonPhrase());
        }
        log.error("Erro inesperado", ex);
        return montarErro(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno. Tente novamente mais tarde.");
    }

    private ResponseEntity<Map<String, Object>> erroDeValidacao(BindingResult resultado) {
        String mensagem = resultado.getFieldErrors().stream()
                .map(erro -> erro.getField() + ": " + (erro.isBindingFailure()
                        ? "valor inválido" : erro.getDefaultMessage()))
                .sorted()
                .collect(Collectors.joining("; "));
        return montarErro(HttpStatus.BAD_REQUEST, mensagem.isEmpty() ? "Dados inválidos." : mensagem);
    }

    private ResponseEntity<Map<String, Object>> montarErro(HttpStatus status, String mensagem) {
        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("dataHora", LocalDateTime.now().toString());
        resposta.put("status", status.value());
        resposta.put("erro", status.getReasonPhrase());
        resposta.put("mensagem", mensagem);
        return ResponseEntity.status(status).body(resposta);
    }
}
