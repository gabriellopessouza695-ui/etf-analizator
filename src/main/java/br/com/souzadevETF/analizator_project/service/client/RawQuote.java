package br.com.souzadevETF.analizator_project.service.client;

import java.math.BigDecimal;

import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.MarketSessionStatus;

public record RawQuote(
		String ticker,
		String name,
		Market market,
		String currency,
		BigDecimal lastPrice,
		Long volume,
		BigDecimal dividendYield,
		BigDecimal openPrice,
		BigDecimal previousClose,
		BigDecimal dailyChange,
		BigDecimal dailyChangePercent,
		BigDecimal expectedClosePrice,
		BigDecimal dayHigh,
		BigDecimal dayLow,
		MarketSessionStatus sessionStatus) {
}
