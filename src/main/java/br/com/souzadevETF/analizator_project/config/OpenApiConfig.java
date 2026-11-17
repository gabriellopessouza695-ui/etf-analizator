package br.com.souzadevETF.analizator_project.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;

@Configuration
public class OpenApiConfig {

	private static final String API_TITLE = "Analizator Project API";
	private static final String API_VERSION = "1.0.0";
	private static final String API_DESCRIPTION = """
			API para análise de ETFs brasileiros (B3) e americanos (US).

			Fonte principal: Yahoo Chart (`/v8/finance/chart`), gratuita e sem API key.
			Fallback opcional: Brapi (BR) e Finnhub (US), somente em planos gratuitos.
			""";

	// Sem servers() explícito: o springdoc deriva a URL base da própria requisição,
	// evitando URL fixa errada quando a porta ou o host mudam.
	@Bean
	public OpenAPI analizatorOpenApi() {
		return new OpenAPI().info(apiInfo());
	}

	private Info apiInfo() {
		return new Info()
				.title(API_TITLE)
				.version(API_VERSION)
				.description(API_DESCRIPTION)
				.contact(new Contact()
						.name("souzadevETF")
						.url("https://github.com/souzadevETF"))
				.license(new License()
						.name("MIT")
						.url("https://opensource.org/licenses/MIT"));
	}
}
