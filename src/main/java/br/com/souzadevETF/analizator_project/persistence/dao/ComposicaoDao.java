package br.com.souzadevETF.analizator_project.persistence.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Repository;

import br.com.souzadevETF.analizator_project.persistence.BancoDeDadosException;
import br.com.souzadevETF.analizator_project.persistence.ConnectionFactory;
import br.com.souzadevETF.analizator_project.persistence.Jdbc;
import br.com.souzadevETF.analizator_project.persistence.RegistroNaoEncontradoException;
import br.com.souzadevETF.analizator_project.persistence.model.ItemComposicao;
import lombok.RequiredArgsConstructor;

/** Relacionamento N:M ETF × ATIVO (tabela composicao). */
@Repository
@RequiredArgsConstructor
public class ComposicaoDao {

	/** Composição mais recente do ETF, do maior para o menor peso. */
	private static final String SQL_LISTAR_ATUAL = """
			SELECT c.id_etf, c.id_ativo, c.data_referencia, c.peso_percentual,
			       a.ticker, a.nome, a.tipo_ativo, s.nome AS setor
			  FROM composicao c
			  JOIN ativo a      ON a.id_ativo = c.id_ativo
			  LEFT JOIN setor s ON s.id_setor = a.id_setor
			 WHERE c.id_etf = ?
			   AND c.data_referencia = (SELECT MAX(data_referencia)
			                              FROM composicao
			                             WHERE id_etf = c.id_etf)
			 ORDER BY c.peso_percentual DESC, a.ticker
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO composicao (id_etf, id_ativo, data_referencia, peso_percentual)
			VALUES (?, ?, ?, ?)
			""";

	private static final String SQL_EXCLUIR = """
			DELETE FROM composicao
			 WHERE id_etf = ? AND id_ativo = ? AND data_referencia = ?
			""";

	private final ConnectionFactory connectionFactory;

	public List<ItemComposicao> listarAtual(int idEtf) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR_ATUAL)) {
			ps.setInt(1, idEtf);
			try (ResultSet rs = ps.executeQuery()) {
				List<ItemComposicao> itens = new ArrayList<>();
				while (rs.next()) {
					itens.add(new ItemComposicao(
							rs.getInt("id_etf"),
							rs.getInt("id_ativo"),
							Jdbc.getDate(rs, "data_referencia"),
							rs.getBigDecimal("peso_percentual"),
							rs.getString("ticker"),
							rs.getString("nome"),
							rs.getString("tipo_ativo"),
							rs.getString("setor")));
				}
				return itens;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void inserir(int idEtf, ItemComposicao item) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR)) {
			ps.setInt(1, idEtf);
			ps.setInt(2, Jdbc.required(item.idAtivo(), "ativo"));
			Jdbc.setDate(ps, 3, Jdbc.required(item.dataReferencia(), "data de referência"));
			ps.setBigDecimal(4, Jdbc.required(item.pesoPercentual(), "peso"));
			ps.executeUpdate();
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idEtf, int idAtivo, LocalDate dataReferencia) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idEtf);
			ps.setInt(2, idAtivo);
			Jdbc.setDate(ps, 3, dataReferencia);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Item de composição", idAtivo);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
