package br.com.souzadevETF.analizator_project.persistence.model;

import java.time.LocalDate;

public record Carteira(
		Integer idCarteira,
		Integer idInvestidor,
		String nome,
		String descricao,
		LocalDate dataCriacao,
		String nomeInvestidor,
		Integer quantidadeTransacoes) {
}
