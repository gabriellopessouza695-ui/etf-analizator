package br.com.souzadevETF.analizator_project.persistence.model;

import java.math.BigDecimal;

public record ExposicaoSetorial(String setor, BigDecimal exposicao, BigDecimal percentual) {
}
