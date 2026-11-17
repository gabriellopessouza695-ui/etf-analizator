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
import br.com.souzadevETF.analizator_project.persistence.model.Provento;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class ProventoDao {

	private static final String SQL_LISTAR = """
			SELECT p.id_provento, p.id_etf, p.tipo, p.data_com, p.data_pagamento,
			       p.valor_por_cota, e.ticker
			  FROM provento p
			  JOIN etf e ON e.id_etf = p.id_etf
			 WHERE p.id_etf = ?
			 ORDER BY p.data_com DESC
			""";

	private static final String SQL_INSERIR = """
			INSERT INTO provento (id_etf, tipo, data_com, data_pagamento, valor_por_cota)
			VALUES (?, ?, ?, ?, ?)
			""";

	private static final String SQL_EXCLUIR = "DELETE FROM provento WHERE id_provento = ?";

	private final ConnectionFactory connectionFactory;

	public List<Provento> listar(int idEtf) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_LISTAR)) {
			ps.setInt(1, idEtf);
			try (ResultSet rs = ps.executeQuery()) {
				List<Provento> proventos = new ArrayList<>();
				while (rs.next()) {
					proventos.add(new Provento(
							rs.getInt("id_provento"),
							rs.getInt("id_etf"),
							rs.getString("tipo"),
							Jdbc.getDate(rs, "data_com"),
							Jdbc.getDate(rs, "data_pagamento"),
							rs.getBigDecimal("valor_por_cota"),
							rs.getString("ticker")));
				}
				return proventos;
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public int inserir(int idEtf, Provento provento) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_INSERIR, new String[] { "id_provento" })) {
			ps.setInt(1, idEtf);
			ps.setString(2, Jdbc.required(provento.tipo(), "tipo").toUpperCase());
			Jdbc.setDate(ps, 3, Jdbc.required(provento.dataCom(), "data-com"));
			Jdbc.setDate(ps, 4, provento.dataPagamento());
			ps.setBigDecimal(5, Jdbc.required(provento.valorPorCota(), "valor por cota"));
			ps.executeUpdate();
			return Jdbc.generatedId(ps);
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}

	public void excluir(int idProvento) {
		try (Connection con = connectionFactory.getConnection();
				PreparedStatement ps = con.prepareStatement(SQL_EXCLUIR)) {
			ps.setInt(1, idProvento);
			if (ps.executeUpdate() == 0) {
				throw new RegistroNaoEncontradoException("Provento", idProvento);
			}
		} catch (SQLException ex) {
			throw new BancoDeDadosException(ex);
		}
	}
}
