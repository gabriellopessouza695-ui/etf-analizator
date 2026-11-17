package br.com.souzadevETF.analizator_project.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import br.com.souzadevETF.analizator_project.model.EtfNews;
import br.com.souzadevETF.analizator_project.model.EtfSentiment;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.service.client.YahooNewsClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Sentimento de mercado por análise léxica dos títulos de notícias recentes
 * (as mesmas já buscadas pelo {@link YahooNewsClient}). Custo zero: não
 * depende de provedor de sentimento pago. O resultado é cacheado por alguns
 * minutos para não multiplicar chamadas ao Yahoo quando a tabela renderiza
 * um medidor por linha.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SentimentService {

	private static final int NEWS_SAMPLE = 5;
	private static final Duration CACHE_TTL = Duration.ofMinutes(15);
	private static final int LABEL_THRESHOLD = 15;
	// Prior bayesiano: assume 2 manchetes "fantasma" (1 bull + 1 bear) para que
	// amostras pequenas não produzam leituras extremas de ±100.
	private static final double PSEUDO_HITS_PER_SIDE = 1.0;

	private static final List<String> BULLISH_TERMS = List.of(
			// EN
			"surge", "soar", "jump", "rally", "gain", "record high", "all-time high",
			"beats", "beat expectations", "upgrade", "upgraded", "outperform", "bullish",
			"profit", "earnings beat", "growth", "raises", "boost", "rebound", "recover",
			"breakout", "inflow", "buy rating",
			// PT
			"alta", "sobe", "subiu", "avança", "recorde", "lucro", "supera", "superou",
			"recomendação de compra", "eleva", "melhora", "otimista", "recupera",
			"valoriza", "dispara", "despempenho positivo");

	private static final List<String> BEARISH_TERMS = List.of(
			// EN
			"plunge", "plummet", "crash", "tumbles", "slump", "drop", "falls", "fell",
			"record low", "misses", "miss", "downgrade", "downgraded", "underperform",
			"bearish", "loss", "losses", "cuts", "fear", "recession", "selloff",
			"sell-off", "outflow", "sell rating", "warning", "warns",
			// PT
			"queda", "cai", "caiu", "desaba", "prejuízo", "rebaixa", "rebaixado",
			"piora", "pessimista", "recessão", "desvaloriza", "derrete", "alerta",
			"alertam", "risco", "frustra", "abaixo do esperado");

	private final YahooNewsClient yahooNewsClient;
	private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

	public EtfSentiment analyze(Market market, String ticker) {
		String normalized = ticker == null ? "" : ticker.trim().toUpperCase().replace(".SA", "");
		String key = market.name() + ":" + normalized;

		CacheEntry cached = cache.get(key);
		if (cached != null && !cached.isExpired()) {
			return cached.sentiment();
		}

		EtfSentiment fresh = compute(market, normalized);
		cache.put(key, new CacheEntry(fresh, Instant.now().plus(CACHE_TTL)));
		return fresh;
	}

	private EtfSentiment compute(Market market, String ticker) {
		int bullish = 0;
		int bearish = 0;
		int analyzed = 0;

		try {
			EtfNews news = yahooNewsClient.fetchNews(market, ticker, NEWS_SAMPLE);
			if (news != null && news.items() != null) {
				for (EtfNews.NewsItem item : news.items()) {
					String title = item.title() == null
							? "" : item.title().toLowerCase(Locale.ROOT);
					if (title.isBlank()) {
						continue;
					}
					analyzed++;
					bullish += countHits(title, BULLISH_TERMS);
					bearish += countHits(title, BEARISH_TERMS);
				}
			}
		} catch (RuntimeException ex) {
			log.debug("Sentimento indisponível para {} ({}): {}", ticker, market, ex.getMessage());
		}

		double smoothedBull = bullish + PSEUDO_HITS_PER_SIDE;
		double smoothedBear = bearish + PSEUDO_HITS_PER_SIDE;
		int score = (int) Math.round((smoothedBull - smoothedBear) * 100.0 / (smoothedBull + smoothedBear));

		EtfSentiment.SentimentLabel label;
		if (score >= LABEL_THRESHOLD) {
			label = EtfSentiment.SentimentLabel.BULLISH;
		} else if (score <= -LABEL_THRESHOLD) {
			label = EtfSentiment.SentimentLabel.BEARISH;
		} else {
			label = EtfSentiment.SentimentLabel.NEUTRAL;
		}

		return EtfSentiment.builder()
				.ticker(ticker)
				.market(market)
				.score(score)
				.label(label)
				.analyzed(analyzed)
				.bullishHits(bullish)
				.bearishHits(bearish)
				.computedAt(Instant.now())
				.build();
	}

	private int countHits(String title, List<String> terms) {
		int hits = 0;
		for (String term : terms) {
			if (title.contains(term)) {
				hits++;
			}
		}
		return hits;
	}

	private record CacheEntry(EtfSentiment sentiment, Instant expiresAt) {
		boolean isExpired() {
			return Instant.now().isAfter(expiresAt);
		}
	}
}
