package br.com.souzadevETF.analizator_project.service.client;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import br.com.souzadevETF.analizator_project.config.MarketDataProperties;
import br.com.souzadevETF.analizator_project.exception.EtfNotFoundException;
import br.com.souzadevETF.analizator_project.exception.MarketDataUnavailableException;
import br.com.souzadevETF.analizator_project.exception.MissingApiKeyException;
import br.com.souzadevETF.analizator_project.model.Market;

@Component
public class FinnhubClient {

	private final RestClient restClient;
	private final MarketDataProperties properties;

	public FinnhubClient(RestClient restClient, MarketDataProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	public RawQuote fetchQuote(String ticker) {
		String token = properties.getFinnhub().getToken();
		if (token == null || token.isBlank()) {
			throw new MissingApiKeyException("finnhub",
					"Token Finnhub obrigatório para ETFs americanos. Obtenha em https://finnhub.io e configure FINNHUB_TOKEN");
		}

		try {
			String baseUrl = properties.getFinnhub().getBaseUrl();
			FinnhubQuoteResponse quote = restClient.get()
					.uri(baseUrl + "/quote?symbol={ticker}&token={token}", ticker, token)
					.retrieve()
					.body(FinnhubQuoteResponse.class);

			if (quote == null || quote.c() == null || quote.c() == 0.0) {
				throw new EtfNotFoundException(ticker);
			}

			FinnhubProfileResponse profile = fetchProfile(ticker, token);

			BigDecimal lastPrice = BigDecimal.valueOf(quote.c());
			BigDecimal previousClose = quote.pc() != null ? BigDecimal.valueOf(quote.pc()) : null;
			BigDecimal openPrice = quote.o() != null ? BigDecimal.valueOf(quote.o()) : null;
			BigDecimal dailyChange = quote.d() != null
					? BigDecimal.valueOf(quote.d())
					: computeDailyChange(lastPrice, previousClose);
			BigDecimal dailyChangePercent = quote.dp() != null
					? BigDecimal.valueOf(quote.dp())
					: computeDailyChangePercent(dailyChange, previousClose);

			return new RawQuote(
					ticker,
					resolveName(profile, ticker),
					Market.US,
					profile != null && profile.currency() != null ? profile.currency() : Market.US.getExpectedCurrency(),
					lastPrice,
					quote.v(),
					null,
					openPrice,
					previousClose,
					dailyChange,
					dailyChangePercent,
					lastPrice,
					quote.h() != null ? BigDecimal.valueOf(quote.h()) : null,
					quote.l() != null ? BigDecimal.valueOf(quote.l()) : null,
					null);
		} catch (EtfNotFoundException ex) {
			throw ex;
		} catch (RestClientResponseException ex) {
			if (ex.getStatusCode().value() == 404) {
				throw new EtfNotFoundException(ticker);
			}
			throw new MarketDataUnavailableException("finnhub", "Falha ao consultar Finnhub: " + ex.getMessage(), ex);
		} catch (RestClientException ex) {
			throw new MarketDataUnavailableException("finnhub", "Falha ao consultar Finnhub", ex);
		}
	}

	private FinnhubProfileResponse fetchProfile(String ticker, String token) {
		try {
			String baseUrl = properties.getFinnhub().getBaseUrl();
			return restClient.get()
					.uri(baseUrl + "/stock/profile2?symbol={ticker}&token={token}", ticker, token)
					.retrieve()
					.body(FinnhubProfileResponse.class);
		} catch (RestClientException ex) {
			return null;
		}
	}

	private String resolveName(FinnhubProfileResponse profile, String ticker) {
		if (profile != null && profile.name() != null && !profile.name().isBlank()) {
			return profile.name();
		}
		return ticker;
	}

	private BigDecimal computeDailyChange(BigDecimal lastPrice, BigDecimal previousClose) {
		if (lastPrice == null || previousClose == null) {
			return null;
		}
		return lastPrice.subtract(previousClose).setScale(4, RoundingMode.HALF_UP);
	}

	private BigDecimal computeDailyChangePercent(BigDecimal dailyChange, BigDecimal previousClose) {
		if (dailyChange == null || previousClose == null || previousClose.compareTo(BigDecimal.ZERO) == 0) {
			return null;
		}
		return dailyChange
				.divide(previousClose, 6, RoundingMode.HALF_UP)
				.multiply(BigDecimal.valueOf(100))
				.setScale(2, RoundingMode.HALF_UP);
	}
}
