package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** ETF como registrado no banco (tabela etf + nomes das tabelas relacionadas). */
public record EtfCadastro(
		Integer idEtf,
		String ticker,
		String nome,
		BigDecimal taxaAdministracao,
		LocalDate dataInicio,
		String siglaMercado,
		Integer idGestora,
		Integer idIndice,
		String nomeGestora,
		String nomeIndice,
		String moeda) {
}
