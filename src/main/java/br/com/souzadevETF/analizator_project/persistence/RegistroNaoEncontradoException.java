package br.com.souzadevETF.analizator_project.persistence;

public class RegistroNaoEncontradoException extends RuntimeException {

	public RegistroNaoEncontradoException(String entidade, Object chave) {
		super(entidade + " não encontrado(a): " + chave);
	}
}
