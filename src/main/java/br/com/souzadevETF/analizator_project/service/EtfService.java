package br.com.souzadevETF.analizator_project.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import br.com.souzadevETF.analizator_project.exception.MarketMismatchException;
import br.com.souzadevETF.analizator_project.model.Etf;
import br.com.souzadevETF.analizator_project.model.EtfNews;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.PriceHistory;
import br.com.souzadevETF.analizator_project.persistence.dao.EtfDao;
import br.com.souzadevETF.analizator_project.service.client.MarketDataRouter;
import br.com.souzadevETF.analizator_project.service.client.RawQuote;
import br.com.souzadevETF.analizator_project.service.client.YahooNewsClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EtfService {

	private final MarketDataRouter marketDataRouter;
	private final YahooNewsClient yahooNewsClient;
	private final EtfDao etfDao;

	public Etf findByMarketAndTicker(Market market, String ticker) {
		String normalizedTicker = normalizeTicker(ticker);
		RawQuote quote = marketDataRouter.fetchQuote(market, normalizedTicker);
		validateCurrency(market, quote.currency());
		return mapToEtf(quote);
	}

	/**
	 * ETFs do catálogo cadastrado no banco, com cotação em tempo real.
	 * Um ticker sem cotação (ex.: cadastrado com erro) é ignorado em vez de
	 * derrubar a lista inteira.
	 */
	public List<Etf> findByMarket(Market market) {
		List<Etf> etfs = new ArrayList<>();
		for (String ticker : catalogTickers(market)) {
			try {
				etfs.add(findByMarketAndTicker(market, ticker));
			} catch (RuntimeException ex) {
				log.warn("Sem cotação para {}:{} — omitido da lista ({})", market, ticker, ex.getMessage());
			}
		}
		return etfs;
	}

	public PriceHistory findHistory(
			Market market, String ticker, String range, String interval) {
		String normalizedTicker = normalizeTicker(ticker);
		return marketDataRouter.fetchHistory(market, normalizedTicker, range, interval);
	}

	public EtfNews findNews(Market market, String ticker, int limit) {
		String normalizedTicker = normalizeTicker(ticker);
		return yahooNewsClient.fetchNews(market, normalizedTicker, limit);
	}

	/** Tickers cadastrados na tabela etf para o mercado. */
	public List<String> catalogTickers(Market market) {
		return etfDao.listarTickers(market.name());
	}

	private String normalizeTicker(String ticker) {
		if (ticker == null || ticker.isBlank()) {
			throw new IllegalArgumentException("Ticker não informado");
		}
		return ticker.trim().toUpperCase().replace(".SA", "");
	}

	private void validateCurrency(Market market, String currency) {
		if (currency == null || !market.getExpectedCurrency().equalsIgnoreCase(currency)) {
			throw new MarketMismatchException(market, currency);
		}
	}

	private Etf mapToEtf(RawQuote quote) {
		return Etf.builder()
				.id(quote.market().name() + ":" + quote.ticker())
				.ticker(quote.ticker())
				.name(quote.name())
				.market(quote.market())
				.currency(quote.currency())
				.benchmarkIndex(null)
				.expenseRatio(null)
				.nav(null)
				.lastPrice(quote.lastPrice())
				.volume(quote.volume())
				.dividendYield(quote.dividendYield())
				.premiumDiscountToNav(null)
				.openPrice(quote.openPrice())
				.previousClose(quote.previousClose())
				.dailyChange(quote.dailyChange())
				.dailyChangePercent(quote.dailyChangePercent())
				.expectedClosePrice(quote.expectedClosePrice())
				.dayHigh(quote.dayHigh())
				.dayLow(quote.dayLow())
				.sessionStatus(quote.sessionStatus())
				.build();
	}
}
