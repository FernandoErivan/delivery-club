package com.clubedelivery;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;


// Desabilitado: o contexto completo exige um PostgreSQL real.
// Sera reativado na próxima fase usando Testcontainers (ver README).

@Disabled("Requer banco de dados - migrar para Testcontainers na próxima fase")
@SpringBootTest
class ClubeDeliveryApplicationTests {

	@Test
	void contextLoads() {
	}

}
