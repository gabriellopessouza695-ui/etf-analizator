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
import br.com.souzadevETF.analizator_project.persistence.model.Gestora;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class GestoraDao {

	private static final String SQL_LISTAR = """
			SELECT g.id_gestora, g.nome, g.identificador_registro, g.pais, g.site,
			       COUNT(e.id_etf) AS quantidade_etfs
			  FROM gestora g
			  LEFT JOIN etf e ON e.id_gestora = g.id_gestora
			 GROUP BY g.id_gestora, g.nome, g.identificador_registro, g.pais, g.site
			 ORDER BY g.nome
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO gestora (nome, identificador_registro, pais, site)
			VALUES (?, ?, ?, ?)
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM gestora WHERE id_gestora = ?";

	private final ConnectionFactory connectionFactory;

	public List<Gestora> listar() {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR);
				ResultSet rs = ps.executeQuery()) {
			List<Gestora> gestoras = new ArrayList<>();
			while (rs.next()) {
				gestoras.add(new Gestora(
						rs.getInt("id_gestora"),
						rs.getString("nome"),
						rs.getString("identificador_registro"),
						rs.getString("pais"),
						rs.getString("site"),
						rs.getInt("quantidade_etfs")));
			}
			return gestoras;
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(Gestora gestora) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_gestora" })) {
			ps.setString(1, Jdbc.required(gestora.nome(), "nome"));
			Jdbc.setString(ps, 2, gestora.identificadorRegistro());
			ps.setString(3, Jdbc.required(gestora.pais(), "país"));
			Jdbc.setString(ps, 4, gestora.site());
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idGestora) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idGestora);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Gestora", idGestora);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
