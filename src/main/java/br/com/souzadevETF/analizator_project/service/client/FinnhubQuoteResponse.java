package br.com.souzadevETF.analizator_project.service.client;



import com.fasterxml.jackson.annotation.JsonIgnoreProperties;



@JsonIgnoreProperties(ignoreUnknown = true)

public record FinnhubQuoteResponse(

		Double c,

		Double d,

		Double dp,

		Double h,

		Double l,

		Double o,

		Double pc,

		Long v) {

}

