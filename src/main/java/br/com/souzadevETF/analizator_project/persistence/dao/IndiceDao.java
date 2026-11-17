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
import br.com.souzadevETF.analizator_project.persistence.model.IndiceReferencia;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class IndiceDao {

	private static final String SQL_LISTAR = """
			SELECT id_indice, nome, provedor, sigla_mercado
			  FROM indice_referencia
			 ORDER BY nome
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO indice_referencia (nome, provedor, sigla_mercado)
			VALUES (?, ?, ?)
			""";

	private final ConnectionFactory connectionFactory;

	public List<IndiceReferencia> listar() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR);
				ResultSet rs = ps.executeQuery()) {
			List<IndiceReferencia> indices = new ArrayList<>();
			while (rs.next()) {
				indices.add(new IndiceReferencia(
						rs.getInt("id_indice"),
						rs.getString("nome"),
						rs.getString("provedor"),
						rs.getString("sigla_mercado")));
			}
			return indices;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(IndiceReferencia indice) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_indice" })) {
			ps.setString(1, Jdbc.required(indice.nome(), "nome"));
			ps.setString(2, Jdbc.required(indice.provedor(), "provedor"));
			ps.setString(3, Jdbc.required(indice.siglaMercado(), "mercado").toUpperCase());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
