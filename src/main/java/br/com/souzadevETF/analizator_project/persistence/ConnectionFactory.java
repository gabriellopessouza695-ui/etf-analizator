package br.com.souzadevETF.analizator_project.persistence;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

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

	private final DatabaseProperties properties;

	public Connection getConnection() {
		try {
			return DriverManager.getConnection(
					properties.getUrl(), properties.getUsername(), properties.getPassword());
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex, true);
		}
	}
}
