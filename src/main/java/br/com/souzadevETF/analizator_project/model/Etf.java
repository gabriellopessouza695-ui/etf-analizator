package br.com.souzadevETF.analizator_project.model;

import java.math.BigDecimal;

import lombok.Builder;

@Builder
public record Etf(
		String id,
		String ticker,
		String name,
		Market market,
		String currency,
		String benchmarkIndex,
		BigDecimal expenseRatio,
		BigDecimal nav,
		BigDecimal lastPrice,
		Long volume,
		BigDecimal dividendYield,
		BigDecimal premiumDiscountToNav,
		BigDecimal openPrice,
		BigDecimal previousClose,
		BigDecimal dailyChange,
		BigDecimal dailyChangePercent,
		BigDecimal expectedClosePrice,
		BigDecimal dayHigh,
		BigDecimal dayLow,
		MarketSessionStatus sessionStatus) {
}
