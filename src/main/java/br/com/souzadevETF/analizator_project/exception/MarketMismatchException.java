package br.com.souzadevETF.analizator_project.exception;

import br.com.souzadevETF.analizator_project.model.Market;

public class MarketMismatchException extends RuntimeException {

	public MarketMismatchException(Market market, String currency) {
		super("Mercado inconsistente: esperado " + market.getExpectedCurrency()
				+ " para " + market + ", mas Yahoo retornou " + currency);
	}
}
