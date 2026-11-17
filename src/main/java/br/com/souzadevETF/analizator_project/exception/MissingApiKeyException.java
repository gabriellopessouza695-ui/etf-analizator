package br.com.souzadevETF.analizator_project.exception;

public class MissingApiKeyException extends RuntimeException {

	public MissingApiKeyException(String provider, String message) {
		super("[" + provider + "] " + message);
	}
}
