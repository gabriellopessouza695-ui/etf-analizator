package br.com.souzadevETF.analizator_project.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;
import br.com.souzadevETF.analizator_project.persistence.ConnectionFactory;
import br.com.souzadevETF.analizator_project.persistence.Jdbc;
import br.com.souzadevETF.analizator_project.persistence.model.Cotacao;
import lombok.RequiredArgsConstructor;

/** Cotação: entidade fraca de ETF, chave (id_etf, data). */
@Repository
@RequiredArgsConstructor
public class CotacaoDao {

	private static final String SQL_LISTAR = """
			SELECT id_etf, data, abertura, maxima, minima, fechamento, volume
			  FROM cotacao
			 WHERE id_etf = ?
			 ORDER BY data DESC
			 LIMIT ?
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO cotacao (id_etf, data, abertura, maxima, minima, fechamento, volume)
			VALUES (?, ?, ?, ?, ?, ?, ?)
			""";

	/** Usado na importação do Yahoo: atualiza o pregão se ele já existir. */
	private static final String SQL_UPSERT = SQL_INSERIR + """
			ON CONFLICT (id_etf, data) DO UPDATE
			   SET abertura   = EXCLUDED.abertura,
			       maxima     = EXCLUDED.maxima,
			       minima     = EXCLUDED.minima,
			       fechamento = EXCLUDED.fechamento,
			       volume     = EXCLUDED.volume
			""";

	private final ConnectionFactory connectionFactory;

	public List<Cotacao> listar(int idEtf, int limite) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
			ps.setInt(1, idEtf);
			ps.setInt(2, limite);
			try (ResultSet rs = ps.executeQuery()) {
				List<Cotacao> cotacoes = new ArrayList<>();
				while (rs.next()) {
					cotacoes.add(new Cotacao(
							rs.getInt("id_etf"),
							Jdbc.getDate(rs, "data"),
							rs.getBigDecimal("abertura"),
							rs.getBigDecimal("maxima"),
							rs.getBigDecimal("minima"),
							rs.getBigDecimal("fechamento"),
							Jdbc.getLong(rs, "volume")));
				}
				return cotacoes;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void inserir(int idEtf, Cotacao cotacao) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR)) {
			preencher(ps, idEtf, cotacao);
			ps.executeUpdate();
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	/**
	 * Grava um lote de cotações numa única transação, com executeBatch:
	 * ou entram todas, ou nenhuma.
	 */
	public int gravarLote(int idEtf, List<Cotacao> cotacoes) {
		try (Connection con = connectionFactory.getConnection()) {
			con.setAutoCommit(false);
			try (PreparedStatement ps = con.prepareStatement(SQL_UPSERT)) {
				for (Cotacao cotacao : cotacoes) {
					preencher(ps, idEtf, cotacao);
					ps.addBatch();
				}
				ps.executeBatch();
				con.commit();
				return cotacoes.size();
			} catch (SQLException | RuntimeException ex) {
				con.rollback();
				throw ex;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	private void preencher(PreparedStatement ps, int idEtf, Cotacao c) throws SQLException {
		ps.setInt(1, idEtf);
		Jdbc.setDate(ps, 2, Jdbc.required(c.data(), "data"));
		Jdbc.setDecimal(ps, 3, c.abertura());
		Jdbc.setDecimal(ps, 4, c.maxima());
		Jdbc.setDecimal(ps, 5, c.minima());
		ps.setBigDecimal(6, Jdbc.required(c.fechamento(), "fechamento"));
		Jdbc.setLong(ps, 7, c.volume());
	}
}
