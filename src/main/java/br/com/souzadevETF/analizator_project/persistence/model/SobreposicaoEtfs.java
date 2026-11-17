package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;

public record SobreposicaoEtfs(
		String etf1,
		String etf2,
		Integer ativosEmComum,
		BigDecimal sobreposicaoPercentual) {
}
