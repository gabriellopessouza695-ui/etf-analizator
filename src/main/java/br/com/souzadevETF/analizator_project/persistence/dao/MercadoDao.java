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
import br.com.souzadevETF.analizator_project.persistence.model.Mercado;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class MercadoDao {

	private static final String SQL_LISTAR = """
			SELECT sigla, nome, moeda
			  FROM mercado
			 ORDER BY sigla
			""";

	private final ConnectionFactory connectionFactory;

	public List<Mercado> listar() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR);
				ResultSet rs = ps.executeQuery()) {
			List<Mercado> mercados = new ArrayList<>();
			while (rs.next()) {
				mercados.add(new Mercado(rs.getString("sigla"), rs.getString("nome"), rs.getString("moeda")));
			}
			return mercados;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
