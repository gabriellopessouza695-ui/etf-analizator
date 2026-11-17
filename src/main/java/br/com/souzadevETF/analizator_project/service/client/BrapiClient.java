package br.com.souzadevETF.analizator_project.service.client;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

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
public class BrapiClient {

	private static final Set<String> FREE_TICKERS = Set.of("PETR4", "MGLU3", "VALE3", "ITUB4");

	private final RestClient restClient;
	private final MarketDataProperties properties;

	public BrapiClient(RestClient restClient, MarketDataProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	public RawQuote fetchQuote(String ticker) {
		ensureTokenIfRequired(ticker);

		try {
			var request = restClient.get().uri(properties.getBrapi().getBaseUrl() + "/quote/{ticker}", ticker);
			if (properties.getBrapi().getToken() != null && !properties.getBrapi().getToken().isBlank()) {
				request = request.headers(headers -> headers.setBearerAuth(properties.getBrapi().getToken()));
			}

			BrapiQuoteResponse response = request.retrieve().body(BrapiQuoteResponse.class);

			if (response == null || response.results() == null || response.results().isEmpty()) {
				throw new EtfNotFoundException(ticker);
			}

			BrapiQuoteResponse.BrapiQuoteResult result = response.results().get(0);
			if (result.regularMarketPrice() == null) {
				throw new EtfNotFoundException(ticker);
			}

			BigDecimal lastPrice = BigDecimal.valueOf(result.regularMarketPrice());
			BigDecimal previousClose = result.regularMarketPreviousClose() != null
					? BigDecimal.valueOf(result.regularMarketPreviousClose())
					: null;
			BigDecimal openPrice = result.regularMarketOpen() != null
					? BigDecimal.valueOf(result.regularMarketOpen())
					: null;
			BigDecimal dailyChange = computeDailyChange(lastPrice, previousClose);
			BigDecimal dailyChangePercent = computeDailyChangePercent(dailyChange, previousClose);

			return new RawQuote(
					result.symbol(),
					resolveName(result),
					Market.BR,
					result.currency() != null ? result.currency() : Market.BR.getExpectedCurrency(),
					lastPrice,
					result.regularMarketVolume(),
					null,
					openPrice,
					previousClose,
					dailyChange,
					dailyChangePercent,
					lastPrice,
					result.regularMarketDayHigh() != null ? BigDecimal.valueOf(result.regularMarketDayHigh()) : null,
					result.regularMarketDayLow() != null ? BigDecimal.valueOf(result.regularMarketDayLow()) : null,
					null);
		} catch (EtfNotFoundException ex) {
			throw ex;
		} catch (RestClientResponseException ex) {
			if (ex.getStatusCode().value() == 404) {
				throw new EtfNotFoundException(ticker);
			}
			if (ex.getStatusCode().value() == 401) {
				throw new MissingApiKeyException("brapi",
						"Token Brapi obrigatório para ETFs. Configure analizator.market-data.brapi.token ou BRAPI_TOKEN");
			}
			throw new MarketDataUnavailableException("brapi", "Falha ao consultar Brapi: " + ex.getMessage(), ex);
		} catch (RestClientException ex) {
			throw new MarketDataUnavailableException("brapi", "Falha ao consultar Brapi", ex);
		}
	}

	private void ensureTokenIfRequired(String ticker) {
		String token = properties.getBrapi().getToken();
		if ((token == null || token.isBlank()) && !FREE_TICKERS.contains(ticker)) {
			throw new MissingApiKeyException("brapi",
					"Token Brapi obrigatório para ETFs como " + ticker
							+ ". Obtenha em https://brapi.dev e configure BRAPI_TOKEN");
		}
	}

	private String resolveName(BrapiQuoteResponse.BrapiQuoteResult result) {
		if (result.longName() != null && !result.longName().isBlank()) {
			return result.longName();
		}
		if (result.shortName() != null && !result.shortName().isBlank()) {
			return result.shortName();
		}
		return result.symbol();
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
