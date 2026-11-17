package br.com.souzadevETF.analizator_project.service.client;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import br.com.souzadevETF.analizator_project.config.MarketDataProperties;
import br.com.souzadevETF.analizator_project.exception.EtfNotFoundException;
import br.com.souzadevETF.analizator_project.exception.MarketDataUnavailableException;
import br.com.souzadevETF.analizator_project.exception.MarketMismatchException;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.MarketSessionStatus;
import br.com.souzadevETF.analizator_project.model.PriceHistory;
import br.com.souzadevETF.analizator_project.model.PriceHistory.PricePoint;

@Component
public class YahooChartClient {

	// "1d" = período "Hoje" (intraday); usa intervalos de minutos
	private static final Set<String> ALLOWED_RANGES = Set.of("1d", "5d", "1mo", "3mo", "6mo", "1y", "2y", "5y");
	private static final Set<String> ALLOWED_INTERVALS = Set.of("5m", "15m", "30m", "60m", "1d", "1wk", "1mo");
	private static final String INTRADAY_RANGE = "1d";
	private static final String DEFAULT_INTRADAY_INTERVAL = "5m";
	private static final String DEFAULT_DAILY_INTERVAL = "1d";
	private static final String QUOTE_RANGE = "5d";
	private static final String QUOTE_INTERVAL = "1d";

	private final RestClient restClient;
	private final MarketDataProperties properties;

	public YahooChartClient(RestClient restClient, MarketDataProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	public RawQuote fetchQuote(Market market, String ticker) {
		if (!properties.getYahoo().isEnabled()) {
			throw new MarketDataUnavailableException("yahoo", "Yahoo Chart desabilitado");
		}

		String yahooSymbol = toYahooSymbol(market, ticker);
		String normalizedTicker = normalizeTicker(ticker);

		try {
			String uri = UriComponentsBuilder
					.fromUriString(properties.getYahoo().getBaseUrl() + "/{symbol}")
					.queryParam("interval", QUOTE_INTERVAL)
					.queryParam("range", QUOTE_RANGE)
					.buildAndExpand(yahooSymbol)
					.toUriString();

			YahooChartResponse response = restClient.get()
					.uri(uri)
					.retrieve()
					.body(YahooChartResponse.class);

			return mapQuote(response, market, normalizedTicker, yahooSymbol);
		} catch (EtfNotFoundException | MarketMismatchException ex) {
			throw ex;
		} catch (RestClientResponseException ex) {
			if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
				throw new EtfNotFoundException(yahooSymbol);
			}
			throw new MarketDataUnavailableException("yahoo",
					"Falha ao consultar Yahoo Chart: HTTP " + ex.getStatusCode().value(), ex);
		} catch (RestClientException ex) {
			throw new MarketDataUnavailableException("yahoo", "Falha ao consultar Yahoo Chart", ex);
		}
	}

	public PriceHistory fetchHistory(Market market, String ticker, String range, String interval) {
		if (!properties.getYahoo().isEnabled()) {
			throw new MarketDataUnavailableException("yahoo", "Yahoo Chart desabilitado");
		}

		String normalizedRange = normalizeRange(range);
		String normalizedInterval = normalizeInterval(normalizedRange, interval);
		String yahooSymbol = toYahooSymbol(market, ticker);
		String normalizedTicker = normalizeTicker(ticker);

		try {
			String uri = UriComponentsBuilder
					.fromUriString(properties.getYahoo().getBaseUrl() + "/{symbol}")
					.queryParam("interval", normalizedInterval)
					.queryParam("range", normalizedRange)
					.buildAndExpand(yahooSymbol)
					.toUriString();

			YahooChartResponse response = restClient.get()
					.uri(uri)
					.retrieve()
					.body(YahooChartResponse.class);

			return mapHistory(response, market, normalizedTicker, yahooSymbol,
					normalizedRange, normalizedInterval);
		} catch (EtfNotFoundException | MarketMismatchException ex) {
			throw ex;
		} catch (RestClientResponseException ex) {
			if (ex.getStatusCode().value() == HttpStatus.NOT_FOUND.value()) {
				throw new EtfNotFoundException(yahooSymbol);
			}
			throw new MarketDataUnavailableException("yahoo",
					"Falha ao consultar histórico Yahoo Chart: HTTP " + ex.getStatusCode().value(), ex);
		} catch (RestClientException ex) {
			throw new MarketDataUnavailableException("yahoo", "Falha ao consultar histórico Yahoo Chart", ex);
		}
	}

	private RawQuote mapQuote(
			YahooChartResponse response,
			Market market,
			String ticker,
			String yahooSymbol) {

		YahooChartResponse.YahooChartResult result = extractResult(response, yahooSymbol);
		YahooChartResponse.YahooChartMeta meta = extractMeta(result, yahooSymbol);
		validateCurrency(market, meta.currency());

		BigDecimal lastPrice = toBigDecimal(meta.regularMarketPrice());
		BigDecimal previousClose = resolvePreviousClose(meta, result);
		YahooChartResponse.YahooChartQuote candles = extractQuote(result);
		BigDecimal openPrice = resolveTodayOpen(meta, candles);
		BigDecimal dayHigh = resolveSessionValue(
				meta.regularMarketDayHigh(), candles == null ? null : candles.high());
		BigDecimal dayLow = resolveSessionValue(
				meta.regularMarketDayLow(), candles == null ? null : candles.low());
		Long volume = resolveVolume(meta, candles);
		MarketSessionStatus sessionStatus = resolveSessionStatus(meta);

		BigDecimal dailyChange = computeDailyChange(lastPrice, previousClose);
		BigDecimal dailyChangePercent = computeDailyChangePercent(dailyChange, previousClose);
		BigDecimal expectedClose = projectExpectedClose(meta, lastPrice, openPrice, sessionStatus);

		return new RawQuote(
				ticker,
				resolveName(meta),
				market,
				meta.currency(),
				lastPrice,
				volume,
				null,
				openPrice,
				previousClose,
				dailyChange,
				dailyChangePercent,
				expectedClose,
				dayHigh,
				dayLow,
				sessionStatus);
	}

	private PriceHistory mapHistory(
			YahooChartResponse response,
			Market market,
			String ticker,
			String yahooSymbol,
			String range,
			String interval) {

		YahooChartResponse.YahooChartResult result = extractResult(response, yahooSymbol);
		YahooChartResponse.YahooChartMeta meta = extractMeta(result, yahooSymbol);
		validateCurrency(market, meta.currency());

		List<Long> timestamps = result.timestamp();
		YahooChartResponse.YahooChartQuote quote = extractQuote(result);
		if (timestamps == null || timestamps.isEmpty() || quote == null) {
			throw new EtfNotFoundException(yahooSymbol);
		}

		List<PricePoint> points = new ArrayList<>();
		int size = timestamps.size();
		for (int i = 0; i < size; i++) {
			BigDecimal close = valueAt(quote.close(), i);
			if (close == null) {
				continue;
			}
			points.add(PricePoint.builder()
					.timestamp(timestamps.get(i))
					.open(valueAt(quote.open(), i))
					.high(valueAt(quote.high(), i))
					.low(valueAt(quote.low(), i))
					.close(close)
					.volume(valueAtLong(quote.volume(), i))
					.build());
		}

		if (points.isEmpty()) {
			throw new EtfNotFoundException(yahooSymbol);
		}

		return PriceHistory.builder()
				.ticker(ticker)
				.market(market)
				.currency(meta.currency())
				.range(range)
				.interval(interval)
				.points(points)
				.build();
	}

	private YahooChartResponse.YahooChartResult extractResult(YahooChartResponse response, String yahooSymbol) {
		if (response == null || response.chart() == null) {
			throw new EtfNotFoundException(yahooSymbol);
		}
		if (response.chart().error() != null) {
			throw new MarketDataUnavailableException("yahoo",
					response.chart().error().description());
		}
		if (response.chart().result() == null || response.chart().result().isEmpty()) {
			throw new EtfNotFoundException(yahooSymbol);
		}
		return response.chart().result().get(0);
	}

	private YahooChartResponse.YahooChartMeta extractMeta(
			YahooChartResponse.YahooChartResult result,
			String yahooSymbol) {

		YahooChartResponse.YahooChartMeta meta = result.meta();
		if (meta == null || meta.regularMarketPrice() == null || meta.regularMarketPrice() == 0.0) {
			throw new EtfNotFoundException(yahooSymbol);
		}
		return meta;
	}

	private YahooChartResponse.YahooChartQuote extractQuote(YahooChartResponse.YahooChartResult result) {
		if (result.indicators() == null || result.indicators().quote() == null
				|| result.indicators().quote().isEmpty()) {
			return null;
		}
		return result.indicators().quote().get(0);
	}

	private BigDecimal resolvePreviousClose(
			YahooChartResponse.YahooChartMeta meta,
			YahooChartResponse.YahooChartResult result) {

		if (meta.previousClose() != null) {
			return toBigDecimal(meta.previousClose());
		}
		if (meta.chartPreviousClose() != null) {
			return toBigDecimal(meta.chartPreviousClose());
		}

		YahooChartResponse.YahooChartQuote quote = extractQuote(result);
		if (quote == null || quote.close() == null || quote.close().size() < 2) {
			return null;
		}
		return lastNonNullBeforeLast(quote.close());
	}

	private BigDecimal resolveTodayOpen(
			YahooChartResponse.YahooChartMeta meta,
			YahooChartResponse.YahooChartQuote candles) {

		return resolveSessionValue(
				meta.regularMarketOpen(), candles == null ? null : candles.open());
	}

	/**
	 * Fora do pregão o Yahoo zera os campos de OHLC/volume do dia em {@code meta}.
	 * Nesses casos o valor da última vela é a referência válida da sessão.
	 */
	private BigDecimal resolveSessionValue(Double metaValue, List<Double> candleValues) {
		BigDecimal fromMeta = toPositiveBigDecimal(metaValue);
		if (fromMeta != null) {
			return fromMeta;
		}
		if (candleValues == null) {
			return null;
		}
		return lastNonNull(candleValues);
	}

	private Long resolveVolume(
			YahooChartResponse.YahooChartMeta meta,
			YahooChartResponse.YahooChartQuote candles) {

		Long fromMeta = meta.regularMarketVolume();
		if (fromMeta != null && fromMeta > 0L) {
			return fromMeta;
		}
		if (candles == null || candles.volume() == null) {
			return fromMeta;
		}
		for (int i = candles.volume().size() - 1; i >= 0; i--) {
			Long value = candles.volume().get(i);
			if (value != null && value > 0L) {
				return value;
			}
		}
		return fromMeta;
	}

	private BigDecimal lastNonNull(List<Double> values) {
		for (int i = values.size() - 1; i >= 0; i--) {
			BigDecimal value = toPositiveBigDecimal(values.get(i));
			if (value != null) {
				return value;
			}
		}
		return null;
	}

	private BigDecimal lastNonNullBeforeLast(List<Double> values) {
		for (int i = values.size() - 2; i >= 0; i--) {
			BigDecimal value = toBigDecimal(values.get(i));
			if (value != null) {
				return value;
			}
		}
		return null;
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

	private MarketSessionStatus resolveSessionStatus(YahooChartResponse.YahooChartMeta meta) {
		if (meta.currentTradingPeriod() == null) {
			return MarketSessionStatus.CLOSED;
		}

		long now = meta.regularMarketTime() != null
				? meta.regularMarketTime()
				: Instant.now().getEpochSecond();

		YahooChartResponse.YahooTradingPeriods periods = meta.currentTradingPeriod();
		if (isWithin(now, periods.pre())) {
			return MarketSessionStatus.PRE_MARKET;
		}
		if (isWithin(now, periods.regular())) {
			return MarketSessionStatus.OPEN;
		}
		if (isWithin(now, periods.post())) {
			return MarketSessionStatus.POST_MARKET;
		}
		return MarketSessionStatus.CLOSED;
	}

	private boolean isWithin(long instant, YahooChartResponse.YahooTradingPeriod period) {
		if (period == null || period.start() == null || period.end() == null) {
			return false;
		}
		return instant >= period.start() && instant < period.end();
	}

	/**
	 * Projeção linear intraday: extrapola o movimento desde a abertura até o
	 * horário previsto de fechamento do pregão. Fora do pregão, usa o último preço.
	 */
	private BigDecimal projectExpectedClose(
			YahooChartResponse.YahooChartMeta meta,
			BigDecimal lastPrice,
			BigDecimal openPrice,
			MarketSessionStatus sessionStatus) {

		if (lastPrice == null) {
			return null;
		}
		if (sessionStatus != MarketSessionStatus.OPEN || openPrice == null) {
			return lastPrice.setScale(4, RoundingMode.HALF_UP);
		}

		YahooChartResponse.YahooTradingPeriod regular = meta.currentTradingPeriod() != null
				? meta.currentTradingPeriod().regular()
				: null;
		if (regular == null || regular.start() == null || regular.end() == null) {
			return lastPrice.setScale(4, RoundingMode.HALF_UP);
		}

		long now = meta.regularMarketTime() != null
				? meta.regularMarketTime()
				: Instant.now().getEpochSecond();
		long elapsed = now - regular.start();
		long total = regular.end() - regular.start();
		if (elapsed <= 0 || total <= 0 || elapsed >= total) {
			return lastPrice.setScale(4, RoundingMode.HALF_UP);
		}

		BigDecimal intradayMove = lastPrice.subtract(openPrice);
		BigDecimal ratio = BigDecimal.valueOf(total)
				.divide(BigDecimal.valueOf(elapsed), 6, RoundingMode.HALF_UP);
		return openPrice.add(intradayMove.multiply(ratio)).setScale(4, RoundingMode.HALF_UP);
	}

	private BigDecimal valueAt(List<Double> values, int index) {
		if (values == null || index >= values.size()) {
			return null;
		}
		return toBigDecimal(values.get(index));
	}

	private Long valueAtLong(List<Long> values, int index) {
		if (values == null || index >= values.size()) {
			return null;
		}
		return values.get(index);
	}

	private BigDecimal toBigDecimal(Double value) {
		if (value == null) {
			return null;
		}
		return BigDecimal.valueOf(value);
	}

	private BigDecimal toPositiveBigDecimal(Double value) {
		if (value == null || value <= 0.0) {
			return null;
		}
		return BigDecimal.valueOf(value);
	}

	private String normalizeRange(String range) {
		if (range == null || range.isBlank()) {
			return "1mo";
		}
		String normalized = range.trim().toLowerCase();
		if (!ALLOWED_RANGES.contains(normalized)) {
			throw new IllegalArgumentException("Range inválido: " + range
					+ ". Valores aceitos: " + ALLOWED_RANGES);
		}
		return normalized;
	}

	private String normalizeInterval(String range, String interval) {
		boolean intraday = INTRADAY_RANGE.equals(range);
		if (interval == null || interval.isBlank()) {
			return intraday ? DEFAULT_INTRADAY_INTERVAL : DEFAULT_DAILY_INTERVAL;
		}
		String normalized = interval.trim().toLowerCase();
		// "Hoje" com intervalo diário renderia um único ponto; força granularidade de minutos
		if (intraday && !normalized.endsWith("m")) {
			return DEFAULT_INTRADAY_INTERVAL;
		}
		if (!ALLOWED_INTERVALS.contains(normalized)) {
			throw new IllegalArgumentException("Interval inválido: " + interval
					+ ". Valores aceitos: " + ALLOWED_INTERVALS);
		}
		return normalized;
	}

	private String toYahooSymbol(Market market, String ticker) {
		String normalized = normalizeTicker(ticker);
		return switch (market) {
			case BR -> normalized + ".SA";
			case US -> normalized;
		};
	}

	private String normalizeTicker(String ticker) {
		return ticker.trim().toUpperCase().replace(".SA", "");
	}

	private void validateCurrency(Market market, String currency) {
		if (currency == null || !market.getExpectedCurrency().equalsIgnoreCase(currency)) {
			throw new MarketMismatchException(market, currency);
		}
	}

	private String resolveName(YahooChartResponse.YahooChartMeta meta) {
		if (meta.longName() != null && !meta.longName().isBlank()) {
			return meta.longName();
		}
		if (meta.shortName() != null && !meta.shortName().isBlank()) {
			return meta.shortName();
		}
		return normalizeTicker(meta.symbol() != null ? meta.symbol() : "");
	}
}
