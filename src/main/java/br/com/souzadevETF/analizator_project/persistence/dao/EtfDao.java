package br.com.souzadevETF.analizator_project.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;
import br.com.souzadevETF.analizator_project.persistence.ConnectionFactory;
import br.com.souzadevETF.analizator_project.persistence.Jdbc;
import br.com.souzadevETF.analizator_project.persistence.RegistroNaoEncontradoException;
import br.com.souzadevETF.analizator_project.persistence.model.EtfCadastro;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class EtfDao {

	private static final String SQL_SELECT = """
			SELECT e.id_etf, e.ticker, e.nome, e.taxa_administracao, e.data_inicio,
			       e.sigla_mercado, e.id_gestora, e.id_indice,
			       g.nome AS nome_gestora, i.nome AS nome_indice, m.moeda
			  FROM etf e
			  JOIN mercado m                ON m.sigla = e.sigla_mercado
			  JOIN gestora g                ON g.id_gestora = e.id_gestora
			  LEFT JOIN indice_referencia i ON i.id_indice = e.id_indice
			""";

	private static final String SQL_LISTAR = SQL_SELECT + """
			 WHERE (CAST(? AS CHAR(2)) IS NULL OR e.sigla_mercado = ?)
			 ORDER BY e.sigla_mercado, e.ticker
			""";

	private static final String SQL_BUSCAR_POR_ID = SQL_SELECT + " WHERE e.id_etf = ?";

	private static final String SQL_BUSCAR_POR_TICKER = SQL_SELECT
			+ " WHERE e.ticker = ? AND e.sigla_mercado = ?";

	private static final String SQL_LISTAR_TICKERS = """
			SELECT ticker FROM etf WHERE sigla_mercado = ? ORDER BY id_etf
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO etf (ticker, nome, taxa_administracao, data_inicio,
			                 sigla_mercado, id_gestora, id_indice)
			VALUES (?, ?, ?, ?, ?, ?, ?)
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM etf WHERE id_etf = ?";

	private final ConnectionFactory connectionFactory;

	/** @param siglaMercado filtro opcional (null = todos os mercados) */
	public List<EtfCadastro> listar(String siglaMercado) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
			String filtro = siglaMercado == null || siglaMercado.isBlank() ? null : siglaMercado.toUpperCase();
			ps.setString(1, filtro);
			ps.setString(2, filtro);
			try (ResultSet rs = ps.executeQuery()) {
				List<EtfCadastro> etfs = new ArrayList<>();
				while (rs.next()) {
					etfs.add(map(rs));
				}
				return etfs;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public EtfCadastro buscarPorId(int idEtf) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_BUSCAR_POR_ID)) {
			ps.setInt(1, idEtf);
			try (ResultSet rs = ps.executeQuery()) {
				if (!rs.next()) {
					throw new RegistroNaoEncontradoException("ETF", idEtf);
				}
				return map(rs);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public Optional<EtfCadastro> buscarPorTicker(String ticker, String siglaMercado) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_BUSCAR_POR_TICKER)) {
			ps.setString(1, ticker);
			ps.setString(2, siglaMercado);
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? Optional.of(map(rs)) : Optional.empty();
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	/** Tickers do catálogo de um mercado — alimenta o painel principal. */
	public List<String> listarTickers(String siglaMercado) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR_TICKERS)) {
			ps.setString(1, siglaMercado);
			try (ResultSet rs = ps.executeQuery()) {
				List<String> tickers = new ArrayList<>();
				while (rs.next()) {
					tickers.add(rs.getString("ticker"));
				}
				return tickers;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(EtfCadastro etf) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_etf" })) {
			ps.setString(1, Jdbc.required(etf.ticker(), "ticker").toUpperCase());
			ps.setString(2, Jdbc.required(etf.nome(), "nome"));
			Jdbc.setDecimal(ps, 3, etf.taxaAdministracao());
			Jdbc.setDate(ps, 4, etf.dataInicio());
			ps.setString(5, Jdbc.required(etf.siglaMercado(), "mercado").toUpperCase());
			ps.setInt(6, Jdbc.required(etf.idGestora(), "gestora"));
			Jdbc.setInteger(ps, 7, etf.idIndice());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idEtf) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idEtf);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("ETF", idEtf);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	private EtfCadastro map(ResultSet rs) throws SQLException {
		return new EtfCadastro(
				rs.getInt("id_etf"),
				rs.getString("ticker"),
				rs.getString("nome"),
				rs.getBigDecimal("taxa_administracao"),
				Jdbc.getDate(rs, "data_inicio"),
				rs.getString("sigla_mercado"),
				rs.getInt("id_gestora"),
				Jdbc.getInteger(rs, "id_indice"),
				rs.getString("nome_gestora"),
				rs.getString("nome_indice"),
				rs.getString("moeda"));
	}
}
