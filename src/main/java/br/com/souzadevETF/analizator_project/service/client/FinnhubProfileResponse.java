package br.com.souzadevETF.analizator_project.service.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FinnhubProfileResponse(
		String name,
		String ticker,
		String currency) {
}
