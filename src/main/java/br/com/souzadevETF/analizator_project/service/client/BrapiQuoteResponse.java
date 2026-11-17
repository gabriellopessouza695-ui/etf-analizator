package br.com.souzadevETF.analizator_project.service.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record BrapiQuoteResponse(List<BrapiQuoteResult> results) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record BrapiQuoteResult(
			String symbol,
			String shortName,
			String longName,
			String currency,
			Double regularMarketPrice,
			Long regularMarketVolume,
			Double regularMarketOpen,
			Double regularMarketPreviousClose,
			Double regularMarketDayHigh,
			Double regularMarketDayLow) {
	}
}
