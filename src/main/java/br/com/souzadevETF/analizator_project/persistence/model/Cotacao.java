package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Cotacao(
		Integer idEtf,
		LocalDate data,
		BigDecimal abertura,
		BigDecimal maxima,
		BigDecimal minima,
		BigDecimal fechamento,
		Long volume) {
}
