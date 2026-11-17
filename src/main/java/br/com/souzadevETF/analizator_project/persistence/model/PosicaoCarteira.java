package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;

/** Linha da visão vw_posicao_carteira. */
public record PosicaoCarteira(
		Integer idEtf,
		String ticker,
		String siglaMercado,
		BigDecimal quantidade,
		BigDecimal precoMedioCompra,
		BigDecimal ultimaCotacao,
		BigDecimal valorMercado,
		BigDecimal resultadoPercentual) {
}
