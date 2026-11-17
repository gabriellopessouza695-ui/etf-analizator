package br.com.souzadevETF.analizator_project.persistence;

import java.sql.SQLException;

/**
 * Embrulha uma {@link SQLException} (checada) para que os DAOs não precisem
 * propagar {@code throws SQLException} até os controllers. O SQLSTATE é
 * preservado para o tratamento centralizado de erros traduzir a causa
 * (chave duplicada, FK, CHECK, gatilho…) em uma resposta HTTP adequada.
 */
public class BancoDeDadosException extends RuntimeException {

	private final String sqlState;
	private final boolean falhaDeConexao;

	public BancoDeDadosException(SQLException cause) {
		this(cause, false);
	}

	/** @param falhaDeConexao true quando nem foi possível abrir a conexão */
	public BancoDeDadosException(SQLException cause, boolean falhaDeConexao) {
		super(cause.getMessage(), cause);
		this.sqlState = cause.getSQLState();
		this.falhaDeConexao = falhaDeConexao;
	}

	public String getSqlState() {
		return sqlState;
	}

	public boolean isFalhaDeConexao() {
		return falhaDeConexao;
	}
}
