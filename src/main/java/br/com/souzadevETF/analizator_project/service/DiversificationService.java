package br.com.souzadevETF.analizator_project.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import br.com.souzadevETF.analizator_project.model.DiversificationAdvice;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.PriceHistory;
import br.com.souzadevETF.analizator_project.model.PriceHistory.PricePoint;
import br.com.souzadevETF.analizator_project.service.client.MarketDataRouter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Motor de diversificação a custo zero: mede a correlação de Pearson entre os
 * retornos diários dos ETFs usando o histórico de 3 meses já disponível no
 * Yahoo Chart. Resultados são cacheados para não refazer dezenas de chamadas
 * a cada interação do widget.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DiversificationService {

	private static final String HISTORY_RANGE = "3mo";
	private static final String HISTORY_INTERVAL = "1d";
	private static final Duration CACHE_TTL = Duration.ofMinutes(30);
	private static final int MIN_OVERLAPPING_DAYS = 10;
	private static final int MAX_SUGGESTIONS = 3;
	private static final double LOW_CORRELATION = 0.3;
	private static final double HIGH_CORRELATION = 0.6;

	private final MarketDataRouter marketDataRouter;
	private final EtfService etfService;
	private final Map<String, CacheEntry> returnsCache = new ConcurrentHashMap<>();

	public DiversificationAdvice suggest(Market market, List<String> basketRaw) {
		List<String> basket = normalizeBasket(basketRaw);
		Map<String, Map<Long, Double>> basketReturns = new LinkedHashMap<>();
		for (String ticker : basket) {
			Map<Long, Double> returns = dailyReturns(market, ticker);
			if (returns != null) {
				basketReturns.put(ticker, returns);
			}
		}

		DiversificationAdvice.CorrelatedPair hottest = mostCorrelatedPair(basketReturns);

		List<DiversificationAdvice.Suggestion> suggestions = new ArrayList<>();
		if (!basketReturns.isEmpty()) {
			for (String candidate : etfService.catalogTickers(market)) {
				if (basketReturns.containsKey(candidate)) {
					continue;
				}
				Map<Long, Double> candidateReturns = dailyReturns(market, candidate);
				if (candidateReturns == null) {
					continue;
				}
				Double avg = averageCorrelation(candidateReturns, basketReturns.values());
				suggestions.add(DiversificationAdvice.Suggestion.builder()
						.ticker(candidate)
						.avgCorrelation(avg)
						.rationale(rationale(avg))
						.build());
			}
			// Menor correlação primeiro; sem dados suficientes vai para o fim
			suggestions.sort((s1, s2) -> {
				Double c1 = s1.avgCorrelation();
				Double c2 = s2.avgCorrelation();
				if (c1 == null && c2 == null) {
					return 0;
				}
				if (c1 == null) {
					return 1;
				}
				if (c2 == null) {
					return -1;
				}
				return Double.compare(c1, c2);
			});
			if (suggestions.size() > MAX_SUGGESTIONS) {
				suggestions = new ArrayList<>(suggestions.subList(0, MAX_SUGGESTIONS));
			}
		}

		return DiversificationAdvice.builder()
				.market(market)
				.historyRange(HISTORY_RANGE)
				.basket(basket)
				.mostCorrelatedPair(hottest)
				.suggestions(List.copyOf(suggestions))
				.build();
	}

	private DiversificationAdvice.CorrelatedPair mostCorrelatedPair(
			Map<String, Map<Long, Double>> basketReturns) {

		DiversificationAdvice.CorrelatedPair best = null;
		List<String> tickers = new ArrayList<>(basketReturns.keySet());
		for (int i = 0; i < tickers.size(); i++) {
			for (int j = i + 1; j < tickers.size(); j++) {
				Double corr = pearson(
						basketReturns.get(tickers.get(i)), basketReturns.get(tickers.get(j)));
				if (corr == null) {
					continue;
				}
				if (best == null || corr > best.correlation()) {
					best = DiversificationAdvice.CorrelatedPair.builder()
							.first(tickers.get(i))
							.second(tickers.get(j))
							.correlation(corr)
							.build();
				}
			}
		}
		return best;
	}

	private Double averageCorrelation(
			Map<Long, Double> candidate,
			Iterable<Map<Long, Double>> basketSeries) {

		double sum = 0;
		int count = 0;
		for (Map<Long, Double> series : basketSeries) {
			Double corr = pearson(candidate, series);
			if (corr != null) {
				sum += corr;
				count++;
			}
		}
		return count == 0 ? null : sum / count;
	}

	private String rationale(Double avgCorrelation) {
		if (avgCorrelation == null) {
			return "Sobreposição de histórico insuficiente para medir correlação.";
		}
		String corrText = String.format(java.util.Locale.ROOT, "%.2f", avgCorrelation);
		if (avgCorrelation < LOW_CORRELATION) {
			return "Correlação baixa (" + corrText + ") — bom diversificador para a cesta.";
		}
		if (avgCorrelation < HIGH_CORRELATION) {
			return "Correlação moderada (" + corrText + ") — diversificação parcial.";
		}
		return "Correlação elevada (" + corrText + ") — tende a oscilar junto com a cesta.";
	}

	/**
	 * Retornos diários por dia (epoch day), calculados a partir dos fechamentos.
	 */
	private Map<Long, Double> dailyReturns(Market market, String ticker) {
		String key = market.name() + ":" + ticker;
		CacheEntry cached = returnsCache.get(key);
		if (cached != null && !cached.isExpired()) {
			return cached.returns();
		}

		Map<Long, Double> returns;
		try {
			PriceHistory history = marketDataRouter.fetchHistory(
					market, ticker, HISTORY_RANGE, HISTORY_INTERVAL);
			returns = computeReturns(history);
		} catch (RuntimeException ex) {
			log.debug("Histórico indisponível para {} ({}): {}", ticker, market, ex.getMessage());
			returns = null;
		}

		returnsCache.put(key, new CacheEntry(returns, Instant.now().plus(CACHE_TTL)));
		return returns;
	}

	private Map<Long, Double> computeReturns(PriceHistory history) {
		Map<Long, Double> returns = new LinkedHashMap<>();
		List<PricePoint> points = history.points();
		for (int i = 1; i < points.size(); i++) {
			BigDecimal prev = points.get(i - 1).close();
			BigDecimal curr = points.get(i).close();
			if (prev == null || curr == null || prev.signum() == 0) {
				continue;
			}
			long day = points.get(i).timestamp() / 86_400L;
			returns.put(day, curr.doubleValue() / prev.doubleValue() - 1.0);
		}
		return returns;
	}

	/**
	 * Correlação de Pearson apenas nos dias presentes nas duas séries.
	 * Retorna {@code null} quando há menos de {@value #MIN_OVERLAPPING_DAYS}
	 * dias em comum ou variância nula (série constante).
	 */
	private Double pearson(Map<Long, Double> a, Map<Long, Double> b) {
		double sumX = 0;
		double sumY = 0;
		double sumXY = 0;
		double sumX2 = 0;
		double sumY2 = 0;
		int n = 0;

		for (Map.Entry<Long, Double> entry : a.entrySet()) {
			Double y = b.get(entry.getKey());
			if (y == null) {
				continue;
			}
			double x = entry.getValue();
			sumX += x;
			sumY += y;
			sumXY += x * y;
			sumX2 += x * x;
			sumY2 += y * y;
			n++;
		}

		if (n < MIN_OVERLAPPING_DAYS) {
			return null;
		}
		double numerator = n * sumXY - sumX * sumY;
		double denominator = Math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY));
		if (denominator == 0) {
			return null;
		}
		return numerator / denominator;
	}

	private List<String> normalizeBasket(List<String> basketRaw) {
		LinkedHashSet<String> unique = new LinkedHashSet<>();
		if (basketRaw == null) {
			return List.of();
		}
		for (String ticker : basketRaw) {
			if (ticker == null) {
				continue;
			}
			for (String part : ticker.split(",")) {
				String normalized = part.trim().toUpperCase().replace(".SA", "");
				if (!normalized.isEmpty()) {
					unique.add(normalized);
				}
			}
		}
		return List.copyOf(unique);
	}

	private record CacheEntry(Map<Long, Double> returns, Instant expiresAt) {
		boolean isExpired() {
			return Instant.now().isAfter(expiresAt);
		}
	}
}
