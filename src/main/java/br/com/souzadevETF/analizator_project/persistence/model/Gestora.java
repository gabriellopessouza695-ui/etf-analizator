package br.com.souzadevETF.analizator_project.persistence.model;

public record Gestora(
		Integer idGestora,
		String nome,
		String identificadorRegistro,
		String pais,
		String site,
		Integer quantidadeEtfs) {
}
