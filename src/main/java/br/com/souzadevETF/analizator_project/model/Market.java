package br.com.souzadevETF.analizator_project.model;

public enum Market {

	BR("BRL"),
	US("USD");

	private final String expectedCurrency;

	Market(String expectedCurrency) {
		this.expectedCurrency = expectedCurrency;
	}

	public String getExpectedCurrency() {
		return expectedCurrency;
	}

	public static Market fromCode(String code) {
		if (code == null || code.isBlank()) {
			throw new IllegalArgumentException("Mercado não informado");
		}
		return switch (code.trim().toUpperCase()) {
			case "BR" -> BR;
			case "US" -> US;
			default -> throw new IllegalArgumentException("Mercado invalido: " + code);
		};
	}
}
