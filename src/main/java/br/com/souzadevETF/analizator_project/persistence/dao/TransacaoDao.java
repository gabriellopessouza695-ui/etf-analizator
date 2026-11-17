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
import br.com.souzadevETF.analizator_project.persistence.RegistroNaoEncontradoException;
import br.com.souzadevETF.analizator_project.persistence.model.PosicaoCarteira;
import br.com.souzadevETF.analizator_project.persistence.model.Transacao;
import lombok.RequiredArgsConstructor;

/**
 * Compras e vendas. A regra "não vender mais do que se tem" é garantida pelo
 * gatilho trg_transacao_saldo_nao_negativo no banco; aqui só traduzimos o erro.
 */
@Repository
@RequiredArgsConstructor
public class TransacaoDao {

	private static final String SQL_LISTAR = """
			SELECT t.id_transacao, t.id_carteira, t.id_etf, t.tipo, t.data, t.quantidade,
			       t.preco_unitario, t.taxas, e.ticker, e.sigla_mercado
			  FROM transacao t
			  JOIN etf e ON e.id_etf = t.id_etf
			 WHERE t.id_carteira = ?
			 ORDER BY t.data DESC, t.id_transacao DESC
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO transacao (id_carteira, id_etf, tipo, data, quantidade, preco_unitario, taxas)
			VALUES (?, ?, ?, ?, ?, ?, COALESCE(?, 0))
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM transacao WHERE id_transacao = ?";

	private static final String SQL_POSICAO = """
			SELECT id_etf, ticker, sigla_mercado, quantidade, preco_medio_compra,
			       ultima_cotacao, valor_mercado,
			       ROUND((ultima_cotacao / preco_medio_compra - 1) * 100, 2) AS resultado_percentual
			  FROM vw_posicao_carteira
			 WHERE id_carteira = ?
			 ORDER BY valor_mercado DESC NULLS LAST
			""";

	private final ConnectionFactory connectionFactory;

	public List<Transacao> listar(int idCarteira) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
			ps.setInt(1, idCarteira);
			try (ResultSet rs = ps.executeQuery()) {
				List<Transacao> transacoes = new ArrayList<>();
				while (rs.next()) {
					transacoes.add(new Transacao(
							rs.getInt("id_transacao"),
							rs.getInt("id_carteira"),
							rs.getInt("id_etf"),
							rs.getString("tipo"),
							Jdbc.getDate(rs, "data"),
							rs.getBigDecimal("quantidade"),
							rs.getBigDecimal("preco_unitario"),
							rs.getBigDecimal("taxas"),
							rs.getString("ticker"),
							rs.getString("sigla_mercado")));
				}
				return transacoes;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(int idCarteira, Transacao transacao) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_transacao" })) {
			ps.setInt(1, idCarteira);
			ps.setInt(2, Jdbc.required(transacao.idEtf(), "ETF"));
			ps.setString(3, Jdbc.required(transacao.tipo(), "tipo (C/V)").toUpperCase());
			Jdbc.setDate(ps, 4, Jdbc.required(transacao.data(), "data"));
			ps.setBigDecimal(5, Jdbc.required(transacao.quantidade(), "quantidade"));
			ps.setBigDecimal(6, Jdbc.required(transacao.precoUnitario(), "preço unitário"));
			Jdbc.setDecimal(ps, 7, transacao.taxas());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idTransacao) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idTransacao);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Transação", idTransacao);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public List<PosicaoCarteira> posicao(int idCarteira) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_POSICAO)) {
			ps.setInt(1, idCarteira);
			try (ResultSet rs = ps.executeQuery()) {
				List<PosicaoCarteira> posicoes = new ArrayList<>();
				while (rs.next()) {
					posicoes.add(new PosicaoCarteira(
							rs.getInt("id_etf"),
							rs.getString("ticker"),
							rs.getString("sigla_mercado"),
							rs.getBigDecimal("quantidade"),
							rs.getBigDecimal("preco_medio_compra"),
							rs.getBigDecimal("ultima_cotacao"),
							rs.getBigDecimal("valor_mercado"),
							rs.getBigDecimal("resultado_percentual")));
				}
				return posicoes;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
