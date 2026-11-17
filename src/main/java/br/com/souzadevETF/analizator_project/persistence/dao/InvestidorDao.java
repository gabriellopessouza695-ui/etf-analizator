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
import br.com.souzadevETF.analizator_project.persistence.model.Investidor;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class InvestidorDao {

	private static final String SQL_LISTAR = """
			SELECT i.id_investidor, i.nome, i.cpf, i.email, i.perfil_risco, i.data_cadastro,
			       COUNT(c.id_carteira) AS quantidade_carteiras
			  FROM investidor i
			  LEFT JOIN carteira c ON c.id_investidor = i.id_investidor
			 GROUP BY i.id_investidor, i.nome, i.cpf, i.email, i.perfil_risco, i.data_cadastro
			 ORDER BY i.nome
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO investidor (nome, cpf, email, perfil_risco, data_cadastro)
			VALUES (?, ?, ?, ?, COALESCE(?, CURRENT_DATE))
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM investidor WHERE id_investidor = ?";

	private final ConnectionFactory connectionFactory;

	public List<Investidor> listar() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR);
				ResultSet rs = ps.executeQuery()) {
			List<Investidor> investidores = new ArrayList<>();
			while (rs.next()) {
				investidores.add(new Investidor(
						rs.getInt("id_investidor"),
						rs.getString("nome"),
						rs.getString("cpf"),
						rs.getString("email"),
						rs.getString("perfil_risco"),
						Jdbc.getDate(rs, "data_cadastro"),
						rs.getInt("quantidade_carteiras")));
			}
			return investidores;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(Investidor investidor) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_investidor" })) {
			ps.setString(1, Jdbc.required(investidor.nome(), "nome"));
			ps.setString(2, Jdbc.required(investidor.cpf(), "CPF").replaceAll("\\D", ""));
			ps.setString(3, Jdbc.required(investidor.email(), "e-mail").toLowerCase());
			ps.setString(4, Jdbc.required(investidor.perfilRisco(), "perfil de risco").toUpperCase());
			Jdbc.setDate(ps, 5, investidor.dataCadastro());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	/** As carteiras e transações do investidor saem junto (ON DELETE CASCADE). */
	public void excluir(int idInvestidor) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idInvestidor);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Investidor", idInvestidor);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
