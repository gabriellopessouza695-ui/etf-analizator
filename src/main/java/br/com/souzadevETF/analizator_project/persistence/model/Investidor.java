package br.com.souzadevETF.analizator_project.persistence.model;

import java.time.LocalDate;

public record Investidor(
		Integer idInvestidor,
		String nome,
		String cpf,
		String email,
		String perfilRisco,
		LocalDate dataCadastro,
		Integer quantidadeCarteiras) {
}
