package br.com.souzadevETF.analizator_project.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.model.PriceHistory;
import br.com.souzadevETF.analizator_project.persistence.dao.CotacaoDao;
import br.com.souzadevETF.analizator_project.persistence.model.Cotacao;
import br.com.souzadevETF.analizator_project.persistence.model.EtfCadastro;
import lombok.RequiredArgsConstructor;

/**
 * Busca o histórico diário no Yahoo (cliente já existente) e grava na tabela
 * cotacao em lote. É a ponte entre a API externa e o banco.
 */
@Service
@RequiredArgsConstructor
public class CotacaoImportService {

	private final EtfService etfService;
	private final CotacaoDao cotacaoDao;

	public int importar(EtfCadastro etf, String range) {
		Market market = Market.fromCode(etf.siglaMercado());
		ZoneId zona = market == Market.BR ? ZoneId.of("America/Sao_Paulo") : ZoneId.of("America/New_York");
		PriceHistory history = etfService.findHistory(market, etf.ticker(), range, "1d");

		Map<LocalDate, Cotacao> porDia = new LinkedHashMap<>();
		for (PriceHistory.PricePoint p : history.points()) {
			if (p.close() == null) {
				continue;
			}
			LocalDate dia = Instant.ofEpochSecond(p.timestamp()).atZone(zona).toLocalDate();
			porDia.put(dia, normalizar(etf.idEtf(), dia, p));
		}
		List<Cotacao> cotacoes = new ArrayList<>(porDia.values());
		return cotacoes.isEmpty() ? 0 : cotacaoDao.gravarLote(etf.idEtf(), cotacoes);
	}

	/** O Yahoo às vezes devolve máxima/mínima que não contêm abertura/fechamento. */
	private Cotacao normalizar(int idEtf, LocalDate dia, PriceHistory.PricePoint p) {
		BigDecimal maxima = p.high();
		BigDecimal minima = p.low();
		if (maxima != null && minima != null) {
			maxima = maior(maior(maxima, p.close()), p.open());
			minima = menor(menor(minima, p.close()), p.open());
		}
		return new Cotacao(idEtf, dia, p.open(), maxima, minima, p.close(), p.volume());
	}

	private BigDecimal maior(BigDecimal a, BigDecimal b) {
		return b == null || a.compareTo(b) >= 0 ? a : b;
	}

	private BigDecimal menor(BigDecimal a, BigDecimal b) {
		return b == null || a.compareTo(b) <= 0 ? a : b;
	}
}
