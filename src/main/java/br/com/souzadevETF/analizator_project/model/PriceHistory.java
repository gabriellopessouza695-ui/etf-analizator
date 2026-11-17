package br.com.souzadevETF.analizator_project.model;

import java.util.List;

import lombok.Builder;

@Builder
public record PriceHistory(
		String ticker,
		Market market,
		String currency,
		String range,
		String interval,
		List<PricePoint> points) {

	@Builder
	public record PricePoint(
			long timestamp,
			java.math.BigDecimal open,
			java.math.BigDecimal high,
			java.math.BigDecimal low,
			java.math.BigDecimal close,
			Long volume) {
	}
}
