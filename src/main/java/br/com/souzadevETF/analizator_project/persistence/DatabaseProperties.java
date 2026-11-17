package br.com.souzadevETF.analizator_project.persistence;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Getter;
import lombok.Setter;

/**
 * Parâmetros de conexão com o PostgreSQL ({@code analizator.database.*}).
 */
@ConfigurationProperties(prefix = "analizator.database")
@Getter
@Setter
public class DatabaseProperties {

	private String url = "jdbc:postgresql://localhost:5432/analizator";
	private String username = "postgres";
	private String password = "";

	/** Cria e povoa o esquema na inicialização se a tabela etf não existir. */
	private boolean inicializar = true;
}
