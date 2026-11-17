package br.com.souzadevETF.analizator_project.service;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import br.com.souzadevETF.analizator_project.model.EtfComposition;
import br.com.souzadevETF.analizator_project.model.Market;
import br.com.souzadevETF.analizator_project.persistence.dao.ComposicaoDao;
import br.com.souzadevETF.analizator_project.persistence.dao.EtfDao;
import br.com.souzadevETF.analizator_project.persistence.model.EtfCadastro;
import br.com.souzadevETF.analizator_project.persistence.model.ItemComposicao;
import lombok.RequiredArgsConstructor;

/**
 * Fornece a composição (holdings) dos ETFs a partir das tabelas
 * {@code composicao}, {@code ativo} e {@code setor} do PostgreSQL. As fontes
 * gratuitas não expõem a carteira completa, então a composição é cadastrada
 * (povoamento inicial a partir de {@code etf-composition.json} e manutenção
 * pela interface web).
 */
@Service
@RequiredArgsConstructor
public class CompositionService {

	private static final String DISCLAIMER =
			"Composição de referência (não auditada em tempo real). Consulte o emissor para dados oficiais.";
	private static final DateTimeFormatter AS_OF = DateTimeFormatter.ofPattern("yyyy-MM");

	private final EtfDao etfDao;
	private final ComposicaoDao composicaoDao;

	public EtfComposition findComposition(Market market, String ticker) {
		String normalized = normalize(ticker);
		Optional<EtfCadastro> etf = etfDao.buscarPorTicker(normalized, market.name());
		List<ItemComposicao> itens = etf.map(e -> composicaoDao.listarAtual(e.idEtf())).orElse(List.of());

		if (itens.isEmpty()) {
			return EtfComposition.builder()
					.ticker(normalized)
					.market(market)
					.indexTracked(etf.map(EtfCadastro::nomeIndice).orElse(null))
					.asOf(null)
					.note(DISCLAIMER + " Composição não cadastrada no banco.")
					.holdings(List.of())
					.build();
		}

		List<EtfComposition.Holding> holdings = new ArrayList<>();
		int rank = 1;
		for (ItemComposicao item : itens) {
			holdings.add(EtfComposition.Holding.builder()
					.rank(rank++)
					.symbol(item.ticker())
					.name(item.nome())
					.sector(item.setor())
					.weight(item.pesoPercentual())
					.build());
		}

		return EtfComposition.builder()
				.ticker(normalized)
				.market(market)
				.indexTracked(etf.get().nomeIndice() != null ? etf.get().nomeIndice() : "Gestão ativa")
				.asOf(itens.get(0).dataReferencia().format(AS_OF))
				.note(DISCLAIMER)
				.holdings(List.copyOf(holdings))
				.build();
	}

	private String normalize(String ticker) {
		if (ticker == null || ticker.isBlank()) {
			throw new IllegalArgumentException("Ticker não informado");
		}
		return ticker.trim().toUpperCase().replace(".SA", "");
	}
}
