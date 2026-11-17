package br.com.souzadevETF.analizator_project.exception;

public class EtfNotFoundException extends RuntimeException {

	public EtfNotFoundException(String ticker) {
		super("ETF não encontrado: " + ticker);
	}
}
