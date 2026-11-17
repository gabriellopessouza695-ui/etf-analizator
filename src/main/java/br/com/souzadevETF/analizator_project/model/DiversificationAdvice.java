package br.com.souzadevETF.analizator_project.model;

import java.util.List;

import lombok.Builder;

/**
 * Recomendação de diversificação baseada na correlação de Pearson entre os
 * retornos diários (3 meses) dos ETFs da cesta do usuário e dos demais ativos
 * do catálogo.
 */
@Builder
public record DiversificationAdvice(
		Market market,
		String historyRange,
		List<String> basket,
		CorrelatedPair mostCorrelatedPair,
		List<Suggestion> suggestions) {

	@Builder
	public record Suggestion(
			String ticker,
			Double avgCorrelation,
			String rationale) {
	}

	@Builder
	public record CorrelatedPair(
			String first,
			String second,
			Double correlation) {
	}
}
