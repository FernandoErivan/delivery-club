package com.clubedelivery;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Desabilitado: o contexto completo exige um PostgreSQL real, por isso o mesmo será desabilitado temporariamente.
@Disabled("Requer banco de dados - migrar para Testcontainers em uma futura fase")
@SpringBootTest
class ClubeDeliveryApplicationTests {

	@Test
	void contextLoads() {
	}

}
