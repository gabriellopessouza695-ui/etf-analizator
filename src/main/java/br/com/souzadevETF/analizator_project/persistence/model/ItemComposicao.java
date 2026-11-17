package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ItemComposicao(
		Integer idEtf,
		Integer idAtivo,
		LocalDate dataReferencia,
		BigDecimal pesoPercentual,
		String ticker,
		String nome,
		String tipoAtivo,
		String setor) {
}
