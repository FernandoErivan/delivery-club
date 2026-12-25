package com.clubedelivery.integration;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogIntegrationTest extends IntegrationTestBase {

    @Test
    void pausedPromotionShouldDisappearFromPublicCatalogAndComeBackWhenReactivated() throws Exception {
        String admin = adminToken();
        long establishment = createEstablishment(admin);
        String title = "Promo-" + shortId();
        long promotion = createPromotion(admin, establishment, title, null);

        mvc.perform(get("/api/promotions").param("q", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value(title))
                .andExpect(jsonPath("$.content[0].available").value(true))
                .andExpect(jsonPath("$.content[0].status").value("ACTIVE"));

        setPromotionStatus(admin, promotion, "PAUSED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAUSED"));

        mvc.perform(get("/api/promotions").param("q", title))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
        mvc.perform(get("/api/promotions/" + promotion)).andExpect(status().isNotFound());

        setPromotionStatus(admin, promotion, "ACTIVE").andExpect(status().isOk());

        mvc.perform(get("/api/promotions").param("q", title))
                .andExpect(jsonPath("$.content[0].title").value(title));
        mvc.perform(get("/api/promotions/" + promotion)).andExpect(status().isOk());
    }

    @Test
    void publicListShouldFilterByCategoryAndEstablishment() throws Exception {
        String admin = adminToken();
        // As categorias agora são fixas e o banco dos testes é compartilhado: "Salgados" e "Pastel" ficam
        // reservadas a este teste (nenhum outro cria promoções nelas), para o filtro devolver só o que criamos aqui.
        String category = "Salgados";
        long establishment = createEstablishment(admin, category);
        long otherEstablishment = createEstablishment(admin, "Pastel");
        String title = "Filtro-" + shortId();
        createPromotion(admin, establishment, title, null);
        createPromotion(admin, otherEstablishment, "Outra-" + shortId(), null);

        mvc.perform(get("/api/promotions").param("category", category.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].title").value(title))
                .andExpect(jsonPath("$.content[0].establishment.id").value(establishment));

        mvc.perform(get("/api/promotions").param("establishmentId", String.valueOf(establishment)))
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void promotionShouldRejectInvalidPeriodDiscountAndUnknownEstablishment() throws Exception {
        String admin = adminToken();
        long establishment = createEstablishment(admin);
        Instant now = Instant.now();

        mvc.perform(post("/api/admin/promotions").header(AUTH, bearer(admin)).contentType(JSON).content("""
                        {"establishmentId":%d,"title":"Periodo invalido","discountPercent":10,
                         "startsAt":"%s","expiresAt":"%s"}
                        """.formatted(establishment, now.plus(2, ChronoUnit.DAYS), now.plus(1, ChronoUnit.DAYS))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/admin/promotions").header(AUTH, bearer(admin)).contentType(JSON).content("""
                        {"establishmentId":%d,"title":"Desconto invalido","discountPercent":150,
                         "startsAt":"%s","expiresAt":"%s"}
                        """.formatted(establishment, now, now.plus(1, ChronoUnit.DAYS))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.discountPercent").exists());

        mvc.perform(post("/api/admin/promotions").header(AUTH, bearer(admin)).contentType(JSON).content("""
                        {"establishmentId":999999,"title":"Sem estabelecimento","discountPercent":10,
                         "startsAt":"%s","expiresAt":"%s"}
                        """.formatted(now, now.plus(1, ChronoUnit.DAYS))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void establishmentWithPromotionsShouldNotBeDeletable() throws Exception {
        String admin = adminToken();
        long establishment = createEstablishment(admin);
        createPromotion(admin, establishment, "Vinculada-" + shortId(), null);

        mvc.perform(delete("/api/establishments/" + establishment).header(AUTH, bearer(admin)))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownSortFieldShouldBeABadRequestNotAServerError() throws Exception {
        mvc.perform(get("/api/promotions").param("sort", "string")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/establishments").param("sort", "string")).andExpect(status().isBadRequest());
    }
}
