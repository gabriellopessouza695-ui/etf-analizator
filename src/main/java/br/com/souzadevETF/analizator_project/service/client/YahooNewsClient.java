package br.com.souzadevETF.analizator_project.service.client;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import br.com.souzadevETF.analizator_project.config.MarketDataProperties;
import br.com.souzadevETF.analizator_project.exception.MarketDataUnavailableException;
import br.com.souzadevETF.analizator_project.model.EtfNews;
import br.com.souzadevETF.analizator_project.model.EtfNews.NewsItem;
import br.com.souzadevETF.analizator_project.model.Market;

@Component
public class YahooNewsClient {

	private static final int MAX_LIMIT = 5;
	private static final int SEARCH_POOL_SIZE = 20;
	private static final Duration MAX_AGE = Duration.ofHours(48);
	private static final Duration MAX_AGE_BRAZIL_EQUITY = Duration.ofDays(7);
	private static final String SEARCH_BASE_URL = "https://query1.finance.yahoo.com/v1/finance/search";

	private static final List<String> GENERIC_THEME_KEYWORDS = List.of(
			"small cap", "smallcaps", "dividend", "dividendo");

	private static final List<String> BRAZIL_CONTEXT_KEYWORDS = List.of(
			"brasil", "brazil", "ibovespa", "bovespa", "b3", "ifix", "real",
			"selic", "copom", "bacen", "banco central", "petrobras", "vale",
			"brazilian", "nubank", "itau", "itaú", "stoneco", "ewz", "nu holdings");

	private static final Map<String, ThemeProfile> BR_THEMES = Map.ofEntries(
			Map.entry("BOVA11", ThemeProfile.of(
					"Ibovespa", true, List.of("Brazil stocks", "Selic", "EWZ"),
					"bova11", "ibovespa", "bovespa", "ewz", "selic", "copom",
					"petrobras", "vale", "brazil stock", "brazilian", "b3",
					"nubank", "itau", "stoneco", "nu holdings")),
			Map.entry("BOVV11", ThemeProfile.of(
					"Ibovespa", true, List.of("Brazil stocks"),
					"bovv11", "ibovespa", "bovespa", "selic", "copom", "brazil stock")),
			Map.entry("BBOV11", ThemeProfile.of(
					"Ibovespa", true, List.of("Brazil stocks"),
					"bbov11", "ibovespa", "bovespa", "selic", "copom")),
			Map.entry("SMAL11", ThemeProfile.of(
					"small caps Brasil", true, List.of("Brazil small caps"),
					"smal11", "small cap", "smallcaps", "selic", "copom", "b3")),
			Map.entry("DIVO11", ThemeProfile.of(
					"dividendos Brasil", true, List.of("Brazil dividends"),
					"divo11", "dividendo", "dividend", "selic", "copom")),
			Map.entry("FIND11", ThemeProfile.of(
					"IFIX fundos imobiliarios", true, List.of("Brazil real estate"),
					"find11", "ifix", "fundo imobili", "real estate brazil", "selic")),
			Map.entry("IVVB11", ThemeProfile.of(
					"S&P 500", false, List.of("S&P 500", "Federal Reserve"),
					"ivvb11", "s&p 500", "s&p500", "spy", "federal reserve", "fomc", "wall street")),
			Map.entry("HASH11", ThemeProfile.of(
					"Bitcoin ETF", false, List.of("Bitcoin", "crypto ETF"),
					"hash11", "bitcoin", "btc", "crypto", "ethereum")),
			Map.entry("XINA11", ThemeProfile.of(
					"China stocks", false, List.of("China stocks", "Hang Seng"),
					"xina11", "china", "hang seng", "yuan", "beijing")),
			Map.entry("GOLD11", ThemeProfile.of(
					"gold ETF", false, List.of("gold prices", "gold ETF"),
					"gold11", "ouro", "gold etf", "gld", "gold price", "bullion")));

	private static final Map<String, ThemeProfile> US_THEMES = Map.ofEntries(
			Map.entry("SPY", ThemeProfile.of(
					"SPY", false, List.of("S&P 500", "Federal Reserve"),
					"spy", "s&p 500", "s&p500", "federal reserve", "fomc", "wall street")),
			Map.entry("QQQ", ThemeProfile.of(
					"QQQ", false, List.of("Nasdaq", "tech stocks"),
					"qqq", "nasdaq", "magnificent", "nvidia", "apple")),
			Map.entry("VTI", ThemeProfile.of(
					"VTI", false, List.of("US stock market"),
					"vti", "stock market", "s&p 500", "federal reserve")),
			Map.entry("VOO", ThemeProfile.of(
					"VOO", false, List.of("S&P 500"),
					"voo", "s&p 500", "s&p500", "federal reserve", "fomc")),
			Map.entry("ARKK", ThemeProfile.of(
					"ARKK", false, List.of("ARK Invest"),
					"arkk", "ark invest", "cathie wood")),
			Map.entry("IWM", ThemeProfile.of(
					"IWM", false, List.of("Russell 2000"),
					"iwm", "russell 2000", "small cap")),
			Map.entry("EFA", ThemeProfile.of(
					"EFA", false, List.of("international stocks"),
					"efa", "europe stocks", "international stock")),
			Map.entry("GLD", ThemeProfile.of(
					"GLD", false, List.of("gold prices"),
					"gld", "gold etf", "gold price", "bullion")),
			Map.entry("SCHD", ThemeProfile.of(
					"SCHD", false, List.of("dividend ETF"),
					"schd", "dividend etf", "dividend")),
			Map.entry("VXUS", ThemeProfile.of(
					"VXUS", false, List.of("international stocks"),
					"vxus", "international stock", "ex-us")));

	private final RestClient restClient;
	private final MarketDataProperties properties;

	public YahooNewsClient(RestClient restClient, MarketDataProperties properties) {
		this.restClient = restClient;
		this.properties = properties;
	}

	public EtfNews fetchNews(Market market, String ticker, int limit) {
		if (!properties.getYahoo().isEnabled()) {
			throw new MarketDataUnavailableException("yahoo", "Yahoo News desabilitado");
		}

		int normalizedLimit = Math.min(MAX_LIMIT, Math.max(1, limit));
		String normalizedTicker = normalizeTicker(ticker);
		ThemeProfile theme = resolveTheme(market, normalizedTicker);

		try {
			List<YahooNewsSearchResponse.YahooNewsItem> pooled = searchQueries(theme.searchQueries(normalizedTicker));
			List<NewsItem> items = mapNewsItems(pooled, normalizedTicker, theme, market, normalizedLimit);
			return EtfNews.builder()
					.ticker(normalizedTicker)
					.market(market)
					.searchQuery(theme.query())
					.items(items)
					.build();
		} catch (RestClientException ex) {
			throw new MarketDataUnavailableException("yahoo", "Falha ao consultar notícias Yahoo: " + ex.getMessage(), ex);
		}
	}

	private List<YahooNewsSearchResponse.YahooNewsItem> searchQueries(List<String> queries) {
		Map<String, YahooNewsSearchResponse.YahooNewsItem> unique = new LinkedHashMap<>();
		for (String query : queries) {
			YahooNewsSearchResponse response = restClient.get()
					.uri(buildSearchUri(query))
					.retrieve()
					.body(YahooNewsSearchResponse.class);
			if (response == null || response.news() == null) {
				continue;
			}
			for (YahooNewsSearchResponse.YahooNewsItem item : response.news()) {
				if (item == null) {
					continue;
				}
				String key = item.uuid() != null ? item.uuid() : item.link();
				if (key != null) {
					unique.putIfAbsent(key, item);
				}
			}
		}
		return new ArrayList<>(unique.values());
	}

	private String buildSearchUri(String query) {
		return UriComponentsBuilder
				.fromUriString(SEARCH_BASE_URL)
				.queryParam("q", query)
				.queryParam("quotesCount", 0)
				.queryParam("newsCount", SEARCH_POOL_SIZE)
				.queryParam("enableFuzzyQuery", false)
				.queryParam("newsQueryId", "news_cie_vespa")
				.build()
				.toUriString();
	}

	private List<NewsItem> mapNewsItems(
			List<YahooNewsSearchResponse.YahooNewsItem> pooled,
			String ticker,
			ThemeProfile theme,
			Market market,
			int limit) {
		Instant cutoff = Instant.now().minus(
				theme.requireBrazilContext() ? MAX_AGE_BRAZIL_EQUITY : MAX_AGE);

		return pooled.stream()
				.filter(item -> item.title() != null && !item.title().isBlank())
				.filter(item -> item.link() != null && !item.link().isBlank())
				.filter(item -> isWithinLast48Hours(item, cutoff))
				.filter(item -> matchesSelectedEtf(item, ticker, theme, market))
				.sorted(Comparator.comparing(
						YahooNewsSearchResponse.YahooNewsItem::providerPublishTime,
						Comparator.nullsLast(Comparator.reverseOrder())))
				.limit(limit)
				.map(this::toNewsItem)
				.toList();
	}

	private boolean isWithinLast48Hours(YahooNewsSearchResponse.YahooNewsItem item, Instant cutoff) {
		if (item.providerPublishTime() == null) {
			return false;
		}
		return Instant.ofEpochSecond(item.providerPublishTime()).isAfter(cutoff);
	}

	private boolean matchesSelectedEtf(
			YahooNewsSearchResponse.YahooNewsItem item,
			String ticker,
			ThemeProfile theme,
			Market market) {
		String title = item.title().toLowerCase(Locale.ROOT);
		Set<String> related = item.relatedTickers();
		boolean tickerHit = title.contains(ticker.toLowerCase(Locale.ROOT))
				|| (related != null && related.contains(ticker));
		boolean strongThemeHit = theme.keywords().stream()
				.filter(keyword -> !GENERIC_THEME_KEYWORDS.contains(keyword))
				.anyMatch(title::contains);
		boolean genericThemeHit = GENERIC_THEME_KEYWORDS.stream().anyMatch(title::contains);

		if (tickerHit || strongThemeHit) {
			return true;
		}
		if (!genericThemeHit) {
			return false;
		}
		return market != Market.BR || !theme.requireBrazilContext()
				|| containsAny(title, BRAZIL_CONTEXT_KEYWORDS);
	}

	private boolean containsAny(String title, List<String> keywords) {
		return keywords.stream().anyMatch(title::contains);
	}

	private NewsItem toNewsItem(YahooNewsSearchResponse.YahooNewsItem item) {
		return NewsItem.builder()
				.id(item.uuid())
				.title(item.title())
				.publisher(item.publisher())
				.url(item.link())
				.publishedAt(item.providerPublishTime() != null
						? Instant.ofEpochSecond(item.providerPublishTime())
						: null)
				.thumbnailUrl(resolveThumbnail(item))
				.build();
	}

	private String resolveThumbnail(YahooNewsSearchResponse.YahooNewsItem item) {
		if (item.thumbnail() == null || item.thumbnail().resolutions() == null) {
			return null;
		}
		return item.thumbnail().resolutions().stream()
				.filter(resolution -> resolution.url() != null && !resolution.url().isBlank())
				.min(Comparator.comparingInt(resolution -> resolution.width() != null ? resolution.width() : Integer.MAX_VALUE))
				.map(YahooNewsSearchResponse.YahooNewsThumbnailResolution::url)
				.orElse(null);
	}

	private ThemeProfile resolveTheme(Market market, String ticker) {
		Map<String, ThemeProfile> catalog = market == Market.BR ? BR_THEMES : US_THEMES;
		return catalog.getOrDefault(
				ticker,
				ThemeProfile.of(ticker, market == Market.BR, List.of(), ticker.toLowerCase(Locale.ROOT)));
	}

	private String normalizeTicker(String ticker) {
		if (ticker == null || ticker.isBlank()) {
			throw new IllegalArgumentException("Ticker não informado");
		}
		return ticker.trim().toUpperCase(Locale.ROOT).replace(".SA", "");
	}

	private record ThemeProfile(
			String query,
			boolean requireBrazilContext,
			List<String> extraQueries,
			List<String> keywords) {

		static ThemeProfile of(
				String query,
				boolean requireBrazilContext,
				List<String> extraQueries,
				String... keywords) {
			return new ThemeProfile(query, requireBrazilContext, extraQueries, List.of(keywords));
		}

		List<String> searchQueries(String ticker) {
			LinkedHashMap<String, Boolean> unique = new LinkedHashMap<>();
			unique.put(query, true);
			for (String extra : extraQueries) {
				unique.put(extra, true);
			}
			unique.put(ticker, true);
			return List.copyOf(unique.keySet());
		}
	}
}
