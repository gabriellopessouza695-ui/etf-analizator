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
import br.com.souzadevETF.analizator_project.persistence.model.Carteira;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class CarteiraDao {

	private static final String SQL_LISTAR = """
			SELECT c.id_carteira, c.id_investidor, c.nome, c.descricao, c.data_criacao,
			       i.nome AS nome_investidor, COUNT(t.id_transacao) AS quantidade_transacoes
			  FROM carteira c
			  JOIN investidor i     ON i.id_investidor = c.id_investidor
			  LEFT JOIN transacao t ON t.id_carteira = c.id_carteira
			 WHERE (CAST(? AS INTEGER) IS NULL OR c.id_investidor = ?)
			 GROUP BY c.id_carteira, c.id_investidor, c.nome, c.descricao, c.data_criacao, i.nome
			 ORDER BY i.nome, c.nome
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO carteira (id_investidor, nome, descricao, data_criacao)
			VALUES (?, ?, ?, COALESCE(?, CURRENT_DATE))
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM carteira WHERE id_carteira = ?";

	private final ConnectionFactory connectionFactory;

	/** @param idInvestidor filtro opcional (null = todas as carteiras) */
	public List<Carteira> listar(Integer idInvestidor) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
			Jdbc.setInteger(ps, 1, idInvestidor);
			Jdbc.setInteger(ps, 2, idInvestidor);
			try (ResultSet rs = ps.executeQuery()) {
				List<Carteira> carteiras = new ArrayList<>();
				while (rs.next()) {
					carteiras.add(new Carteira(
							rs.getInt("id_carteira"),
							rs.getInt("id_investidor"),
							rs.getString("nome"),
							rs.getString("descricao"),
							Jdbc.getDate(rs, "data_criacao"),
							rs.getString("nome_investidor"),
							rs.getInt("quantidade_transacoes")));
				}
				return carteiras;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(int idInvestidor, Carteira carteira) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_carteira" })) {
			ps.setInt(1, idInvestidor);
			ps.setString(2, Jdbc.required(carteira.nome(), "nome"));
			Jdbc.setString(ps, 3, carteira.descricao());
			Jdbc.setDate(ps, 4, carteira.dataCriacao());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idCarteira) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idCarteira);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Carteira", idCarteira);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
