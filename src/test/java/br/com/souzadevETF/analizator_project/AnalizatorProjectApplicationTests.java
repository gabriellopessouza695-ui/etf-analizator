package br.com.souzadevETF.analizator_project;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "analizator.database.inicializar=false")
class AnalizatorProjectApplicationTests {

	@Test
	void contextLoads() {
	}

}
