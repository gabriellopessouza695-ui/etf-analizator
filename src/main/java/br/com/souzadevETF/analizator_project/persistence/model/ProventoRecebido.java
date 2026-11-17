package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ProventoRecebido(
		String investidor,
		String carteira,
		String ticker,
		LocalDate dataCom,
		BigDecimal valorPorCota,
		BigDecimal quantidade,
		BigDecimal valorRecebido) {
}
