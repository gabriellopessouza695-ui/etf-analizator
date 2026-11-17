package br.com.souzadevETF.analizator_project.model;

import java.math.BigDecimal;
import java.util.List;

import lombok.Builder;

/**
 * Composição do ETF (holdings subjacentes), mantida em catálogo curado
 * ({@code etf-composition.json}) por limitação das fontes gratuitas, que não
 * expõem a carteira completa sem autenticação paga.
 */
@Builder
public record EtfComposition(
		String ticker,
		Market market,
		String indexTracked,
		String asOf,
		String note,
		List<Holding> holdings) {

	@Builder
	public record Holding(
			int rank,
			String symbol,
			String name,
			String sector,
			BigDecimal weight) {
	}
}
