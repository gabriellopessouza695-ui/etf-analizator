package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Provento(
		Integer idProvento,
		Integer idEtf,
		String tipo,
		LocalDate dataCom,
		LocalDate dataPagamento,
		BigDecimal valorPorCota,
		String ticker) {
}
