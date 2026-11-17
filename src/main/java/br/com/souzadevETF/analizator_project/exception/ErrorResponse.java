package br.com.souzadevETF.analizator_project.exception;

import java.time.Instant;

public record ErrorResponse(
		int status,
		String error,
		String message,
		Instant timestamp) {
}
