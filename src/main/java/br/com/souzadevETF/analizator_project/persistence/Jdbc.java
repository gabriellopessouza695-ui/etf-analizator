package br.com.souzadevETF.analizator_project.persistence;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;

/**
 * Utilitários mínimos para lidar com valores NULL no JDBC, que exige
 * {@code setNull}/{@code wasNull} explícitos para tipos primitivos.
 */
public final class Jdbc {

	private Jdbc() {
	}

	public static void setInteger(PreparedStatement ps, int index, Integer value) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.INTEGER);
		} else {
			ps.setInt(index, value);
		}
	}

	public static void setLong(PreparedStatement ps, int index, Long value) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.BIGINT);
		} else {
			ps.setLong(index, value);
		}
	}

	public static void setDecimal(PreparedStatement ps, int index, BigDecimal value) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.NUMERIC);
		} else {
			ps.setBigDecimal(index, value);
		}
	}

	public static void setDate(PreparedStatement ps, int index, LocalDate value) throws SQLException {
		if (value == null) {
			ps.setNull(index, Types.DATE);
		} else {
			ps.setDate(index, Date.valueOf(value));
		}
	}

	public static void setString(PreparedStatement ps, int index, String value) throws SQLException {
		String trimmed = value == null ? null : value.trim();
		if (trimmed == null || trimmed.isEmpty()) {
			ps.setNull(index, Types.VARCHAR);
		} else {
			ps.setString(index, trimmed);
		}
	}

	public static Integer getInteger(ResultSet rs, String column) throws SQLException {
		int value = rs.getInt(column);
		return rs.wasNull() ? null : value;
	}

	public static Long getLong(ResultSet rs, String column) throws SQLException {
		long value = rs.getLong(column);
		return rs.wasNull() ? null : value;
	}

	public static LocalDate getDate(ResultSet rs, String column) throws SQLException {
		Date value = rs.getDate(column);
		return value == null ? null : value.toLocalDate();
	}

	/** Lê o valor da chave gerada (IDENTITY) após um INSERT com RETURN_GENERATED_KEYS. */
	public static int generatedId(PreparedStatement ps) throws SQLException {
		try (ResultSet keys = ps.getGeneratedKeys()) {
			if (!keys.next()) {
				throw new SQLException("O banco não retornou a chave gerada");
			}
			return keys.getInt(1);
		}
	}

	/** Exige um campo obrigatório antes de ir ao banco, com mensagem amigável. */
	public static String required(String value, String campo) {
		if (value == null || value.isBlank()) {
			throw new IllegalArgumentException("Campo obrigatório: " + campo);
		}
		return value.trim();
	}

	public static <T> T required(T value, String campo) {
		if (value == null) {
			throw new IllegalArgumentException("Campo obrigatório: " + campo);
		}
		return value;
	}
}
