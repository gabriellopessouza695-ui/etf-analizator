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
import br.com.souzadevETF.analizator_project.persistence.model.Setor;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class SetorDao {

	private static final String SQL_LISTAR = """
			SELECT s.id_setor, s.nome, COUNT(a.id_ativo) AS quantidade_ativos
			  FROM setor s
			  LEFT JOIN ativo a ON a.id_setor = s.id_setor
			 GROUP BY s.id_setor, s.nome
			 ORDER BY s.nome
			""";

	private static final String SQL_INSERIR = "INSERT INTO setor (nome) VALUES (?)";

	private final ConnectionFactory connectionFactory;

	public List<Setor> listar() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR);
				ResultSet rs = ps.executeQuery()) {
			List<Setor> setores = new ArrayList<>();
			while (rs.next()) {
				setores.add(new Setor(rs.getInt("id_setor"), rs.getString("nome"), rs.getInt("quantidade_ativos")));
			}
			return setores;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(Setor setor) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_setor" })) {
			ps.setString(1, Jdbc.required(setor.nome(), "nome"));
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
