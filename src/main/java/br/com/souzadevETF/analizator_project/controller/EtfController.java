package br.com.souzadevETF.analizator_project.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import br.com.souzadevETF.analizator_project.model.DiversificationAdvice;
import br.com.souzadevETF.analizator_project.model.Etf;
import br.com.souzadevETF.analizator_project.model.EtfComposition;
import br.com.souzadevETF.analizator_project.model.EtfNews;
import br.com.souzadevETF.analizator_project.model.EtfSentiment;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.PriceHistory;
import br.com.souzadevETF.analizator_project.service.CompositionService;
import br.com.souzadevETF.analizator_project.service.DiversificationService;
import br.com.souzadevETF.analizator_project.service.EtfService;
import br.com.souzadevETF.analizator_project.service.SentimentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/v1/etfs")
@RequiredArgsConstructor
@Tag(name = "ETFs", description = "Consulta de ETFs brasileiros e americanos em fontes gratuitas")
public class EtfController {

	private final EtfService etfService;
	private final CompositionService compositionService;
	private final SentimentService sentimentService;
	private final DiversificationService diversificationService;

	@GetMapping("/{market}/{ticker}")
	@Operation(summary = "Buscar ETF por mercado e ticker")
	public Etf getEtf(@PathVariable String market, @PathVariable String ticker) {
		return etfService.findByMarketAndTicker(Market.fromCode(market), ticker);
	}

	@GetMapping("/{market}/{ticker}/history")
	@Operation(summary = "Histórico de preços para gráfico")
	public PriceHistory getEtfHistory(
			@PathVariable String market,
			@PathVariable String ticker,
			@RequestParam(defaultValue = "1mo") String range,
			@RequestParam(defaultValue = "1d") String interval) {
		return etfService.findHistory(Market.fromCode(market), ticker, range, interval);
	}

	@GetMapping("/{market}/{ticker}/news")
	@Operation(summary = "Notícias recentes relacionadas ao ETF")
	public EtfNews getEtfNews(
			@PathVariable String market,
			@PathVariable String ticker,
			@RequestParam(defaultValue = "4") int limit) {
		return etfService.findNews(Market.fromCode(market), ticker, limit);
	}

	@GetMapping("/{market}/{ticker}/composition")
	@Operation(summary = "Composição do fundo (holdings de referência)")
	public EtfComposition getEtfComposition(
			@PathVariable String market,
			@PathVariable String ticker) {
		return compositionService.findComposition(Market.fromCode(market), ticker);
	}

	@GetMapping("/{market}/{ticker}/sentiment")
	@Operation(summary = "Sentimento agregado a partir das notícias recentes")
	public EtfSentiment getEtfSentiment(
			@PathVariable String market,
			@PathVariable String ticker) {
		return sentimentService.analyze(Market.fromCode(market), ticker);
	}

	@GetMapping("/{market}/diversification")
	@Operation(summary = "Sugestões de diversificação por correlação (retornos de 3 meses)")
	public DiversificationAdvice getDiversification(
			@PathVariable String market,
			@RequestParam(defaultValue = "") List<String> basket) {
		return diversificationService.suggest(Market.fromCode(market), basket);
	}

	@GetMapping
	@Operation(summary = "Listar ETFs conhecidos de um mercado")
	public List<Etf> listEtfs(@RequestParam String market) {
		return etfService.findByMarket(Market.fromCode(market));
	}
}
