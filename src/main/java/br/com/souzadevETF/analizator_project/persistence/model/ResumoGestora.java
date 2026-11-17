package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;

public record ResumoGestora(
		String gestora,
		Integer quantidadeEtfs,
		BigDecimal taxaMedia,
		String indices) {
}
