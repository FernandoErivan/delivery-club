package com.clubedelivery.integration;

import com.clubedelivery.model.EstablishmentCategory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Categorias de estabelecimento: só a lista oficial vale, na API (service) e no banco (constraint criada na V7
// e recriada pelas migrations seguintes).
class EstablishmentCategoryIntegrationTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private static String establishmentBody(String name, String category) {
        return """
                {"name":"%s","category":"%s"}
                """.formatted(name, category);
    }

    @Test
    void everyOfficialCategoryShouldBeAcceptedByTheApiAndTheDatabase() throws Exception {
        String admin = adminToken();

        // Se a lista da constraint do banco estiver diferente da do enum, o INSERT de alguma delas falha aqui.
        for (EstablishmentCategory category : EstablishmentCategory.values()) {
            MvcResult result = mvc.perform(post("/api/establishments")
                            .header(AUTH, bearer(admin)).contentType(JSON)
                            .content(establishmentBody("Cat IT " + shortId(), category.label())))
                    .andExpect(status().isCreated())
                    .andReturn();

            assertThat(stringAt(body(result), "$.category")).isEqualTo(category.label());
        }
    }

    @Test
    void categoryOutsideTheListShouldBeRejectedAndNothingShouldBeSaved() throws Exception {
        String admin = adminToken();
        String name = "Cat Invalida " + shortId();

        MvcResult result = mvc.perform(post("/api/establishments")
                        .header(AUTH, bearer(admin)).contentType(JSON)
                        .content(establishmentBody(name, "Categoria Inventada")))
                .andExpect(status().isBadRequest())
                .andReturn();

        assertThat(stringAt(body(result), "$.detail"))
                .contains("Categoria inválida")
                .contains("Pizzaria"); // a resposta diz quais categorias são aceitas

        mvc.perform(get("/api/establishments").param("name", name))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void removedCategoryShouldNoLongerBeAccepted() throws Exception {
        String admin = adminToken();

        // "Tapioca" fazia parte da lista até a V8; hoje precisa ser recusada pela API.
        mvc.perform(post("/api/establishments")
                        .header(AUTH, bearer(admin)).contentType(JSON)
                        .content(establishmentBody("Cat Removida " + shortId(), "Tapioca")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void categoryShouldBeSavedWithTheOfficialSpelling() throws Exception {
        String admin = adminToken();

        MvcResult created = mvc.perform(post("/api/establishments")
                        .header(AUTH, bearer(admin)).contentType(JSON)
                        .content(establishmentBody("Cat Grafia " + shortId(), "  hambúrguer ")))
                .andExpect(status().isCreated())
                .andReturn();
        assertThat(stringAt(body(created), "$.category")).isEqualTo("Hambúrguer");

        long id = longAt(body(created), "$.id");
        MvcResult fetched = mvc.perform(get("/api/establishments/" + id))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(stringAt(body(fetched), "$.category")).isEqualTo("Hambúrguer");
    }

    @Test
    void updateToCategoryOutsideTheListShouldBeRejectedAndKeepTheOldOne() throws Exception {
        String admin = adminToken();
        long id = createEstablishment(admin, "Padaria");

        mvc.perform(put("/api/establishments/" + id)
                        .header(AUTH, bearer(admin)).contentType(JSON)
                        .content(establishmentBody("Nome Novo " + shortId(), "Padaria Gourmet")))
                .andExpect(status().isBadRequest());

        MvcResult fetched = mvc.perform(get("/api/establishments/" + id))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(stringAt(body(fetched), "$.category")).isEqualTo("Padaria");
        assertThat(stringAt(body(fetched), "$.name")).startsWith("Estabelecimento IT");
    }

    @Test
    void databaseShouldRefuseCategoryOutsideTheListEvenWithoutTheApi() {
        String name = "Cat Banco " + shortId();

        // O banco compara o texto exatamente: quem ajusta caixa e espaços é a API, não a constraint.
        for (String invalid : new String[]{"Categoria Inventada", "pizzaria", "Tapioca", ""}) {
            assertThatThrownBy(() -> jdbc.update(
                    "INSERT INTO establishments (name, category) VALUES (?, ?)", name, invalid))
                    .isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("chk_establishments_category");
        }

        Integer saved = jdbc.queryForObject(
                "SELECT count(*) FROM establishments WHERE name = ?", Integer.class, name);
        assertThat(saved).isZero();
    }
}
