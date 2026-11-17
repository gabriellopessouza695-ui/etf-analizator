package br.com.souzadevETF.analizator_project.persistence.model;

import java.time.LocalDate;
import java.math.BigDecimal;

/**
 * Ativo (superclasse) com os atributos das subclasses ACAO e TITULO.
 * Os campos da subclasse que não se aplica ficam nulos.
 */
public record Ativo(
		Integer idAtivo,
		String ticker,
		String nome,
		String tipoAtivo,
		String siglaMercado,
		Integer idSetor,
		String nomeSetor,
		// ACAO
		String classe,
		String cnpjEmissor,
		// TITULO
		String emissor,
		String indexador,
		BigDecimal taxa,
		LocalDate dataVencimento) {
}
