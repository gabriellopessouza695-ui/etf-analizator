package br.com.souzadevETF.analizator_project.handler;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.com.souzadevETF.analizator_project.exception.ErrorResponse;
import br.com.souzadevETF.analizator_project.exception.EtfNotFoundException;
import br.com.souzadevETF.analizator_project.exception.MarketDataUnavailableException;
import br.com.souzadevETF.analizator_project.exception.MarketMismatchException;
import br.com.souzadevETF.analizator_project.exception.MissingApiKeyException;
import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;
import br.com.souzadevETF.analizator_project.persistence.RegistroNaoEncontradoException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(EtfNotFoundException.class)
	public ResponseEntity<ErrorResponse> handleNotFound(EtfNotFoundException ex) {
		return build(HttpStatus.NOT_FOUND, "ETF não encontrado", ex.getMessage());
	}

	@ExceptionHandler(MarketMismatchException.class)
	public ResponseEntity<ErrorResponse> handleMarketMismatch(MarketMismatchException ex) {
		return build(HttpStatus.UNPROCESSABLE_ENTITY, "Mercado inconsistente", ex.getMessage());
	}

	@ExceptionHandler(MissingApiKeyException.class)
	public ResponseEntity<ErrorResponse> handleMissingApiKey(MissingApiKeyException ex) {
		return build(HttpStatus.SERVICE_UNAVAILABLE, "API key não configurada", ex.getMessage());
	}

	@ExceptionHandler(MarketDataUnavailableException.class)
	public ResponseEntity<ErrorResponse> handleMarketDataUnavailable(MarketDataUnavailableException ex) {
		return build(HttpStatus.BAD_GATEWAY, "Provedor de dados indisponível", ex.getMessage());
	}

	@ExceptionHandler(BancoDeDadosException.class)
	public ResponseEntity<ErrorResponse> handleBancoDeDados(BancoDeDadosException ex) {
		TradutorErroBanco.Traducao traducao = TradutorErroBanco.traduzir(ex);
		if (traducao.status().is5xxServerError()) {
			log.error("Erro de banco (SQLSTATE {}): {}", ex.getSqlState(), ex.getMessage());
		}
		return build(traducao.status(), traducao.titulo(), traducao.mensagem());
	}

	@ExceptionHandler(RegistroNaoEncontradoException.class)
	public ResponseEntity<ErrorResponse> handleRegistroNaoEncontrado(RegistroNaoEncontradoException ex) {
		return build(HttpStatus.NOT_FOUND, "Registro não encontrado", ex.getMessage());
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleCorpoInvalido(HttpMessageNotReadableException ex) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida",
				"Corpo da requisição inválido: verifique números (use ponto decimal) e datas (AAAA-MM-DD).");
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException ex) {
		return build(HttpStatus.BAD_REQUEST, "Requisição inválida", ex.getMessage());
	}

	private ResponseEntity<ErrorResponse> build(HttpStatus status, String error, String message) {
		return ResponseEntity.status(status).body(new ErrorResponse(
				status.value(),
				error,
				message,
				Instant.now()));
	}
}
