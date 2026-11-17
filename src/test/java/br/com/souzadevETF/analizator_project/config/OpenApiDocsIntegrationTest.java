package br.com.souzadevETF.analizator_project.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "analizator.database.inicializar=false")
@AutoConfigureMockMvc
class OpenApiDocsIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void apiDocsDeveConterInfoConfigurado() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("Analizator Project API"))
				.andExpect(jsonPath("$.info.version").value("1.0.0"))
				.andExpect(jsonPath("$.info.description").value(containsString("Yahoo Chart")))
				.andExpect(jsonPath("$.info.contact.name").value("souzadevETF"))
				.andExpect(jsonPath("$.info.license.name").value("MIT"));
	}

	@Test
	void apiDocsDeveDocumentarEndpointsDeEtf() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.paths['/v1/etfs']").exists())
				.andExpect(jsonPath("$.paths['/v1/etfs/{market}/{ticker}']").exists())
				.andExpect(jsonPath("$.paths['/v1/etfs/{market}/{ticker}/history']").exists());
	}
}
