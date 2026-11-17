package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;

public record PatrimonioInvestidor(
		Integer idInvestidor,
		String investidor,
		String moeda,
		Integer carteiras,
		BigDecimal patrimonio) {
}
