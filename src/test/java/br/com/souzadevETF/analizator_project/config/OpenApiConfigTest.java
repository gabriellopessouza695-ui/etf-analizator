package br.com.souzadevETF.analizator_project.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import io.swagger.v3.oas.models.OpenAPI;

class OpenApiConfigTest {

	private final OpenApiConfig config = new OpenApiConfig();

	@Test
	void deveExporInfoCompleto() {
		OpenAPI openApi = config.analizatorOpenApi();

		assertThat(openApi.getInfo()).isNotNull();
		assertThat(openApi.getInfo().getTitle()).isEqualTo("Analizator Project API");
		assertThat(openApi.getInfo().getVersion()).isEqualTo("1.0.0");
		assertThat(openApi.getInfo().getDescription()).contains("ETFs", "Yahoo Chart");
	}

	@Test
	void deveExporContatoELicenca() {
		OpenAPI openApi = config.analizatorOpenApi();

		assertThat(openApi.getInfo().getContact().getName()).isEqualTo("souzadevETF");
		assertThat(openApi.getInfo().getLicense().getName()).isEqualTo("MIT");
	}

	@Test
	void naoDeveFixarServidorParaOSpringdocInferirAUrl() {
		OpenAPI openApi = config.analizatorOpenApi();

		assertThat(openApi.getServers()).isNull();
	}
}
