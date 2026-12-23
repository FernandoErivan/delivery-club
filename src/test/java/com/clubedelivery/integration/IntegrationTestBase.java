package com.clubedelivery.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base dos testes de integracao: sobe UM PostgreSQL real em container (compartilhado por todas as classes),
 * aplica as migrations do Flyway de verdade e valida o schema com o Hibernate (ddl-auto=validate).
 *
 * Os valores abaixo sobrescrevem as propriedades da aplicacao, entao estes testes NUNCA tocam
 * o Neon nem o conteudo do seu .env.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=" + IntegrationTestBase.JWT_SECRET,
        "app.admin.email=" + IntegrationTestBase.ADMIN_EMAIL,
        "app.admin.password=" + IntegrationTestBase.ADMIN_PASSWORD,
        "app.cors.allowed-origins=" + IntegrationTestBase.ALLOWED_ORIGIN + ",https://outro-front-permitido.test",
        "app.demo.enabled=false",
        "app.frontend-url=" + IntegrationTestBase.FRONTEND_URL
})
@Import(TestMailConfig.class)
public abstract class IntegrationTestBase {

    protected static final String JWT_SECRET = "segredo-de-teste-de-integracao-com-mais-de-32-caracteres";
    protected static final String ADMIN_EMAIL = "admin-it@clubedelivery.test";
    protected static final String ADMIN_PASSWORD = "AdminTest1234";
    protected static final String ALLOWED_ORIGIN = "http://localhost:8080";
    protected static final String FRONTEND_URL = "http://localhost:8080";

    protected static final String AUTH = "Authorization";
    protected static final MediaType JSON = MediaType.APPLICATION_JSON;

    /** Container unico para toda a execucao dos testes (o Ryuk do Testcontainers o remove no final). */
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", POSTGRES::getUsername);
        registry.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired
    private WebApplicationContext context;

    protected MockMvc mvc;

    // E-mails "enviados" pela aplicacao durante os testes.
    @Autowired
    protected CapturingEmailService mailbox;

    @BeforeEach
    void setUpMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    // ------------------------------------------------------------ utilidades

    protected record TestUser(String email, String token) {
    }

    protected static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected static String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    protected static long longAt(String json, String path) {
        Number value = JsonPath.read(json, path);
        return value.longValue();
    }

    protected static String stringAt(String json, String path) {
        return JsonPath.read(json, path);
    }

    protected static String registerBody(String email, String password) {
        return """
                {"name":"Usuario Teste","email":"%s","phone":"(81) 99999-0000","password":"%s"}
                """.formatted(email, password);
    }

    protected static String uniqueEmail(String prefix) {
        return (prefix + "-" + shortId() + "@teste.com").toLowerCase();
    }

    // ------------------------------------------------------------ cenarios reutilizaveis

    protected TestUser registerUser(String prefix) throws Exception {
        String email = uniqueEmail(prefix);
        MvcResult result = mvc.perform(post("/api/auth/register").contentType(JSON)
                        .content(registerBody(email, "Senha1234")))
                .andExpect(status().isCreated())
                .andReturn();
        return new TestUser(email, stringAt(body(result), "$.accessToken"));
    }

    protected String adminToken() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(JSON).content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(ADMIN_EMAIL, ADMIN_PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return stringAt(body(result), "$.accessToken");
    }

    protected long createEstablishment(String adminToken, String category) throws Exception {
        MvcResult result = mvc.perform(post("/api/establishments")
                        .header(AUTH, bearer(adminToken)).contentType(JSON).content("""
                                {"name":"Estabelecimento IT %s","category":"%s"}
                                """.formatted(shortId(), category)))
                .andExpect(status().isCreated())
                .andReturn();
        return longAt(body(result), "$.id");
    }

    protected long createEstablishment(String adminToken) throws Exception {
        return createEstablishment(adminToken, "Pizzaria");
    }

    // Promoção válida agora (começou ontem, términa em 7 dias). maxRedemptions null = ilimitado.
    protected long createPromotion(String adminToken, long establishmentId, String title,
                                   Integer maxRedemptions) throws Exception {
        String max = maxRedemptions == null ? "" : ",\"maxRedemptions\":" + maxRedemptions;
        MvcResult result = mvc.perform(post("/api/admin/promotions")
                        .header(AUTH, bearer(adminToken)).contentType(JSON).content("""
                                {"establishmentId":%d,"title":"%s","description":"Promocao de teste",
                                 "discountPercent":30,"startsAt":"%s","expiresAt":"%s"%s}
                                """.formatted(establishmentId, title,
                                Instant.now().minus(1, ChronoUnit.DAYS), Instant.now().plus(7, ChronoUnit.DAYS), max)))
                .andExpect(status().isCreated())
                .andReturn();
        return longAt(body(result), "$.id");
    }

    protected ResultActions redeem(String token, long promotionId) throws Exception {
        return mvc.perform(post("/api/coupons/redeem/" + promotionId).header(AUTH, bearer(token)));
    }

    protected ResultActions useCoupon(String token, String code) throws Exception {
        return mvc.perform(post("/api/coupons/" + code + "/use").header(AUTH, bearer(token)));
    }

    protected ResultActions adminGetPromotion(String adminToken, long promotionId) throws Exception {
        return mvc.perform(get("/api/admin/promotions/" + promotionId).header(AUTH, bearer(adminToken)));
    }

    protected ResultActions setPromotionStatus(String adminToken, long promotionId, String status) throws Exception {
        return mvc.perform(patch("/api/admin/promotions/" + promotionId + "/status")
                .header(AUTH, bearer(adminToken)).contentType(JSON)
                .content("{\"status\":\"" + status + "\"}"));
    }

    // Executa as tarefas AO MESMO TEMPO (largada sincronizada) e devolve o status HTTP de cada uma.
    protected static List<Integer> runConcurrently(List<Callable<Integer>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            ready.await();
            go.countDown();

            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get(60, TimeUnit.SECONDS));
            }
            return statuses;
        } finally {
            pool.shutdownNow();
        }
    }
}
