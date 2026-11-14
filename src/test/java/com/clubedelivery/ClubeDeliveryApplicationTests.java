package com.clubedelivery;

import com.clubedelivery.integration.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


// Sobe a aplicacao inteira contra um PostgreSQL real em container: se as migrations do Flyway
// e o mapeamento das entidades (ddl-auto=validate) estiverem divergentes, este teste falha.

class ClubeDeliveryApplicationTests extends IntegrationTestBase {

	@Test
	void contextLoads() throws Exception {
		MvcResult result = mvc.perform(get("/api/establishments")).andExpect(status().isOk()).andReturn();
		assertThat(body(result)).contains("content");
	}

	@Test
	void healthEndpointShouldBeUp() throws Exception {
		mvc.perform(get("/actuator/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

}
