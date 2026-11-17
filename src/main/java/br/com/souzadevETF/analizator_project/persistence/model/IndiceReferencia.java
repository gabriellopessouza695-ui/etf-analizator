package br.com.souzadevETF.analizator_project.persistence.model;

public record IndiceReferencia(
		Integer idIndice,
		String nome,
		String provedor,
		String siglaMercado) {
}
