package br.com.souzadevETF.analizator_project.service.client;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record YahooChartResponse(YahooChart chart) {

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooChart(List<YahooChartResult> result, YahooChartError error) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooChartResult(
			YahooChartMeta meta,
			List<Long> timestamp,
			YahooChartIndicators indicators) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooChartIndicators(List<YahooChartQuote> quote) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooChartQuote(
			List<Double> open,
			List<Double> high,
			List<Double> low,
			List<Double> close,
			List<Long> volume) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooChartMeta(
			String symbol,
			String currency,
			Double regularMarketPrice,
			Long regularMarketVolume,
			Double previousClose,
			Double chartPreviousClose,
			Double regularMarketOpen,
			Double regularMarketDayHigh,
			Double regularMarketDayLow,
			Long regularMarketTime,
			String exchangeTimezoneName,
			YahooTradingPeriods currentTradingPeriod,
			String longName,
			String shortName) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooTradingPeriods(
			YahooTradingPeriod pre,
			YahooTradingPeriod regular,
			YahooTradingPeriod post) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooTradingPeriod(Long start, Long end) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	public record YahooChartError(String code, String description) {
	}
}
