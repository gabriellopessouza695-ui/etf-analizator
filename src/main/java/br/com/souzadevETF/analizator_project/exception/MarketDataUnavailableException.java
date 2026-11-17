package br.com.souzadevETF.analizator_project.exception;

public class MarketDataUnavailableException extends RuntimeException {

	public MarketDataUnavailableException(String provider, String message, Throwable cause) {
		super("[" + provider + "] " + message, cause);
	}

	public MarketDataUnavailableException(String provider, String message) {
		super("[" + provider + "] " + message);
	}
}
