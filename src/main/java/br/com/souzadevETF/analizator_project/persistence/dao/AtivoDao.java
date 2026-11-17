package br.com.souzadevETF.analizator_project.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Repository;

import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;
import br.com.souzadevETF.analizator_project.persistence.ConnectionFactory;
import br.com.souzadevETF.analizator_project.persistence.Jdbc;
import br.com.souzadevETF.analizator_project.persistence.RegistroNaoEncontradoException;
import br.com.souzadevETF.analizator_project.persistence.model.Ativo;
import lombok.RequiredArgsConstructor;

/**
 * Ativo e suas subclasses (especialização parcial e disjunta).
 * A superclasse e a subclasse são gravadas na MESMA transação: o gatilho
 * de especialização do banco é DEFERRABLE e só valida no COMMIT.
 */
@Repository
@RequiredArgsConstructor
public class AtivoDao {

	private static final Set<String> TIPOS = Set.of("ACAO", "TITULO", "OUTRO");

	private static final String SQL_LISTAR = """
			SELECT a.id_ativo, a.ticker, a.nome, a.tipo_ativo, a.sigla_mercado, a.id_setor,
			       s.nome AS nome_setor,
			       ac.classe, ac.cnpj_emissor,
			       t.emissor, t.indexador, t.taxa, t.data_vencimento
			  FROM ativo a
			  LEFT JOIN setor  s  ON s.id_setor  = a.id_setor
			  LEFT JOIN acao   ac ON ac.id_ativo = a.id_ativo
			  LEFT JOIN titulo t  ON t.id_ativo  = a.id_ativo
			 WHERE (CAST(? AS VARCHAR) IS NULL OR a.tipo_ativo = ?)
			   AND (CAST(? AS VARCHAR) IS NULL
			        OR a.ticker ILIKE '%' || ? || '%'
			        OR a.nome   ILIKE '%' || ? || '%')
			 ORDER BY a.ticker, a.sigla_mercado
			""";

	private static final String SQL_INSERIR_ATIVO = """
			INSERT INTO ativo (ticker, nome, tipo_ativo, sigla_mercado, id_setor)
			VALUES (?, ?, ?, ?, ?)
			""";

	private static final String SQL_INSERIR_ACAO = """
			INSERT INTO acao (id_ativo, classe, cnpj_emissor) VALUES (?, ?, ?)
			""";

	private static final String SQL_INSERIR_TITULO = """
			INSERT INTO titulo (id_ativo, emissor, indexador, taxa, data_vencimento)
			VALUES (?, ?, ?, ?, ?)
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM ativo WHERE id_ativo = ?";

	private final ConnectionFactory connectionFactory;

	public List<Ativo> listar(String tipo, String busca) {
		String filtroTipo = tipo == null || tipo.isBlank() ? null : tipo.toUpperCase();
		String filtroBusca = busca == null || busca.isBlank() ? null : busca.trim();
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
			ps.setString(1, filtroTipo);
			ps.setString(2, filtroTipo);
			ps.setString(3, filtroBusca);
			ps.setString(4, filtroBusca);
			ps.setString(5, filtroBusca);
			try (ResultSet rs = ps.executeQuery()) {
				List<Ativo> ativos = new ArrayList<>();
				while (rs.next()) {
					ativos.add(new Ativo(
							rs.getInt("id_ativo"),
							rs.getString("ticker"),
							rs.getString("nome"),
							rs.getString("tipo_ativo"),
							rs.getString("sigla_mercado"),
							Jdbc.getInteger(rs, "id_setor"),
							rs.getString("nome_setor"),
							rs.getString("classe"),
							rs.getString("cnpj_emissor"),
							rs.getString("emissor"),
							rs.getString("indexador"),
							rs.getBigDecimal("taxa"),
							Jdbc.getDate(rs, "data_vencimento")));
				}
				return ativos;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(Ativo ativo) {
		String tipo = Jdbc.required(ativo.tipoAtivo(), "tipo do ativo").toUpperCase();
		if (!TIPOS.contains(tipo)) {
			throw new IllegalArgumentException("Tipo de ativo inválido: " + tipo);
		}

		try (Connection con = connectionFactory.getConnection()) {
			con.setAutoCommit(false);
			try {
				int idAtivo = inserirSuperclasse(con, ativo, tipo);
				if ("ACAO".equals(tipo)) {
					inserirAcao(con, idAtivo, ativo);
				} else if ("TITULO".equals(tipo)) {
					inserirTitulo(con, idAtivo, ativo);
				}
				con.commit();          // o gatilho de especialização é verificado aqui
				return idAtivo;
			} catch (SQLException | RuntimeException ex) {
				con.rollback();
				throw ex;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idAtivo) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idAtivo);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Ativo", idAtivo);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	private int inserirSuperclasse(Connection con, Ativo ativo, String tipo) throws SQLException {
		try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_ATIVO, new String[] { "id_ativo" })) {
			ps.setString(1, Jdbc.required(ativo.ticker(), "ticker").toUpperCase());
			ps.setString(2, Jdbc.required(ativo.nome(), "nome"));
			ps.setString(3, tipo);
			ps.setString(4, Jdbc.required(ativo.siglaMercado(), "mercado").toUpperCase());
			Jdbc.setInteger(ps, 5, ativo.idSetor());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		}
	}

	private void inserirAcao(Connection con, int idAtivo, Ativo ativo) throws SQLException {
		try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_ACAO)) {
			ps.setInt(1, idAtivo);
			ps.setString(2, Jdbc.required(ativo.classe(), "classe da ação").toUpperCase());
			Jdbc.setString(ps, 3, ativo.cnpjEmissor() == null ? null : ativo.cnpjEmissor().replaceAll("\\D", ""));
			ps.executeUpdate();
		}
	}

	private void inserirTitulo(Connection con, int idAtivo, Ativo ativo) throws SQLException {
		try (PreparedStatement ps = con.prepareStatement(SQL_INSERIR_TITULO)) {
			ps.setInt(1, idAtivo);
			ps.setString(2, Jdbc.required(ativo.emissor(), "emissor"));
			ps.setString(3, Jdbc.required(ativo.indexador(), "indexador").toUpperCase());
			ps.setBigDecimal(4, Jdbc.required(ativo.taxa(), "taxa"));
			Jdbc.setDate(ps, 5, Jdbc.required(ativo.dataVencimento(), "data de vencimento"));
			ps.executeUpdate();
		}
	}
}
