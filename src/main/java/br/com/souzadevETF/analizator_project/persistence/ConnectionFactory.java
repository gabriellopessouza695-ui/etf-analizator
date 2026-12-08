package br.com.souzadevETF.analizator_project.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Única porta de entrada para o banco: abre conexões JDBC com
 * {@link DriverManager}. Cada operação de DAO abre sua conexão num
 * try-with-resources e a fecha ao final — não há pool nem framework de
 * persistência envolvido.
 */
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(DatabaseProperties.class)
public class ConnectionFactory {

	/** Grupo 1: prefixo até a barra; grupo 2: nome do banco; grupo 3: parâmetros. */
	private static final Pattern URL_JDBC = Pattern.compile("^(jdbc:postgresql://[^/]*/)([^?]+)(\\?.*)?$");

	/** Banco de manutenção que toda instalação do PostgreSQL possui. */
	private static final String BANCO_MANUTENCAO = "postgres";

	private final DatabaseProperties properties;

	public Connection getConnection() {
		return conectar(properties.getUrl());
	}

	/**
	 * Conexão com o banco de manutenção {@code postgres} do mesmo servidor,
	 * usada para criar o banco da aplicação quando ele ainda não existe.
	 */
	public Connection getConnectionManutencao() {
		Matcher m = casarUrl();
		String parametros = m.group(3) == null ? "" : m.group(3);
		return conectar(m.group(1) + BANCO_MANUTENCAO + parametros);
	}

	/** Nome do banco informado no fim da URL JDBC (ex.: {@code analizator}). */
	public String getNomeBanco() {
		return casarUrl().group(2);
	}

	private Matcher casarUrl() {
		Matcher m = URL_JDBC.matcher(properties.getUrl());
		if (!m.matches()) {
			throw new IllegalStateException("URL JDBC inválida: " + properties.getUrl()
					+ " (esperado jdbc:postgresql://servidor:porta/banco)");
		}
		return m;
	}

	private Connection conectar(String url) {
		try {
			return DriverManager.getConnection(url, properties.getUsername(), properties.getPassword());
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex, true);
		}
	}
}
