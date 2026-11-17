package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Transacao(
		Integer idTransacao,
		Integer idCarteira,
		Integer idEtf,
		String tipo,
		LocalDate data,
		BigDecimal quantidade,
		BigDecimal precoUnitario,
		BigDecimal taxas,
		String ticker,
		String siglaMercado) {
}
