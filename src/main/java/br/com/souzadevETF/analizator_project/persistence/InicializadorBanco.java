package br.com.souzadevETF.analizator_project.persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Na inicialização, verifica se o esquema existe (tabela {@code etf}). Se não
 * existir, executa {@code database/01_criacao.sql} e
 * {@code database/02_povoamento.sql} via JDBC ({@link Statement}), para que
 * baste criar o banco vazio — sem psql nem pgAdmin.
 *
 * <p>Os arquivos são executados inteiros num único {@code Statement.execute}:
 * o driver do PostgreSQL divide os comandos respeitando strings e blocos
 * {@code $$ … $$} das funções PL/pgSQL, e cada script já traz seu próprio
 * {@code BEGIN … COMMIT}.
 *
 * <p>Falhas não impedem a aplicação de subir (o painel de mercado continua
 * funcionando); o motivo é registrado no log e os endpoints do banco
 * respondem 503 até o problema ser resolvido.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InicializadorBanco implements ApplicationRunner {

	private static final String[] SCRIPTS = {
			"database/01_criacao.sql",
			"database/02_povoamento.sql" };

	private static final String SQL_ESQUEMA_EXISTE = "SELECT to_regclass('public.etf') IS NOT NULL";

	private final ConnectionFactory connectionFactory;
	private final DatabaseProperties properties;

	@Override
	public void run(ApplicationArguments args) {
		if (!properties.isInicializar()) {
			log.info("Inicialização automática do banco desativada (analizator.database.inicializar=false)");
			return;
		}
		try (Connection con = connectionFactory.getConnection()) {
			if (esquemaExiste(con)) {
				log.info("Banco {} já possui o esquema — nenhum script executado", properties.getUrl());
				return;
			}
			log.info("Tabela 'etf' não encontrada em {} — criando e povoando o esquema…", properties.getUrl());
			for (String script : SCRIPTS) {
				executarScript(con, script);
			}
			log.info("Esquema criado e povoado com sucesso");
		} catch (BancoDeDadosException | SQLException | IOException ex) {
			log.error("Não foi possível inicializar o banco ({}). Verifique DB_URL, DB_USER e DB_PASSWORD "
					+ "e se o banco 'analizator' foi criado. Os endpoints /v1/db responderão 503.",
					ex.getMessage());
		}
	}

	private boolean esquemaExiste(Connection con) throws SQLException {
		try (Statement st = con.createStatement();
				ResultSet rs = st.executeQuery(SQL_ESQUEMA_EXISTE)) {
			return rs.next() && rs.getBoolean(1);
		}
	}

	private void executarScript(Connection con, String caminho) throws IOException, SQLException {
		String sql;
		try (InputStream in = new ClassPathResource(caminho).getInputStream()) {
			sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		long inicio = System.currentTimeMillis();
		try (Statement st = con.createStatement()) {
			st.execute(sql);
		}
		log.info("Script {} executado em {} ms", caminho, System.currentTimeMillis() - inicio);
	}
}
