package br.com.souzadevETF.analizator_project.service.client;

import org.springframework.stereotype.Component;

import br.com.souzadevETF.analizator_project.config.MarketDataProperties;
import br.com.souzadevETF.analizator_project.exception.MarketDataUnavailableException;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.PriceHistory;
import lombok.extern.slf4j.Slf4j;

@Component
@Slf4j
public class MarketDataRouter {

	private final YahooChartClient yahooChartClient;
	private final BrapiClient brapiClient;
	private final FinnhubClient finnhubClient;
	private final MarketDataProperties properties;

	public MarketDataRouter(
			YahooChartClient yahooChartClient,
			BrapiClient brapiClient,
			FinnhubClient finnhubClient,
			MarketDataProperties properties) {
		this.yahooChartClient = yahooChartClient;
		this.brapiClient = brapiClient;
		this.finnhubClient = finnhubClient;
		this.properties = properties;
	}

	public RawQuote fetchQuote(Market market, String ticker) {
		try {
			return yahooChartClient.fetchQuote(market, ticker);
		} catch (MarketDataUnavailableException ex) {
			if (!properties.isFallbackEnabled()) {
				throw ex;
			}
			log.warn("Yahoo Chart indisponível para {}:{} ({}) — tentando fallback gratuito",
					market, ticker, ex.getMessage(), ex);
			return fetchFallback(market, ticker, ex);
		}
	}

	public PriceHistory fetchHistory(Market market, String ticker, String range, String interval) {
		return yahooChartClient.fetchHistory(market, ticker, range, interval);
	}

	private RawQuote fetchFallback(Market market, String ticker, MarketDataUnavailableException original) {
		return switch (market) {
			case BR -> fetchBrapiFallback(ticker, original);
			case US -> fetchFinnhubFallback(ticker, original);
		};
	}

	private RawQuote fetchBrapiFallback(String ticker, MarketDataUnavailableException original) {
		if (!hasBrapiToken()) {
			throw new MarketDataUnavailableException("yahoo",
					"Yahoo indisponível. Configure BRAPI_TOKEN (plano gratuito em brapi.dev) para fallback BR.",
					original);
		}
		return brapiClient.fetchQuote(ticker);
	}

	private RawQuote fetchFinnhubFallback(String ticker, MarketDataUnavailableException original) {
		if (!hasFinnhubToken()) {
			throw new MarketDataUnavailableException("yahoo",
					"Yahoo indisponível. Configure FINNHUB_TOKEN (plano gratuito em finnhub.io) para fallback US.",
					original);
		}
		return finnhubClient.fetchQuote(ticker);
	}

	private boolean hasBrapiToken() {
		String token = properties.getBrapi().getToken();
		return token != null && !token.isBlank();
	}

	private boolean hasFinnhubToken() {
		String token = properties.getFinnhub().getToken();
		return token != null && !token.isBlank();
	}
}
