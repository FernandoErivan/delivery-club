package com.clubedelivery.model;

import org.junit.jupiter.api.Test;

import java.text.Normalizer;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EstablishmentCategoryTest {

    // Esta lista é o "contrato": precisa ser a mesma da constraint do banco (a migration mais recente que a
    // recria, hoje a V8) e de src/lib/categories.ts, no front.
    // Se este teste falhar porque você mudou a lista de propósito, crie também uma migration nova e atualize o front.
    @Test
    void shouldExposeTheOfficialListInOrder() {
        assertThat(EstablishmentCategory.labels()).containsExactly(
                "Brasileira", "Marmita", "Saudável", "Vegetariana/Vegana", "Massas", "Carnes",
                "Frutos do Mar", "Japonesa", "Chinesa", "Árabe", "Italiana",
                "Lanches", "Hambúrguer", "Pizzaria", "Pastel", "Salgados", "Hot Dog",
                "Doces e Bolos", "Açaí", "Sorvetes", "Padaria", "Cafeteria");
    }

    @Test
    void labelsShouldBeUniqueIgnoringCaseAndFitTheDatabaseColumn() {
        List<String> labels = EstablishmentCategory.labels();

        assertThat(labels.stream().map(String::toLowerCase).distinct().count()).isEqualTo(labels.size());
        assertThat(labels).allSatisfy(label -> assertThat(label.length()).isBetween(1, 60));
    }

    @Test
    void fromLabelShouldFindTheCategoryByItsOfficialText() {
        for (EstablishmentCategory category : EstablishmentCategory.values()) {
            assertThat(EstablishmentCategory.fromLabel(category.label())).contains(category);
        }
    }

    @Test
    void fromLabelShouldIgnoreCaseAndSurroundingSpaces() {
        assertThat(EstablishmentCategory.fromLabel("  pizzaria ")).contains(EstablishmentCategory.PIZZARIA);
        assertThat(EstablishmentCategory.fromLabel("HAMBÚRGUER")).contains(EstablishmentCategory.HAMBURGUER);
        assertThat(EstablishmentCategory.fromLabel("frutos do mar")).contains(EstablishmentCategory.FRUTOS_DO_MAR);
    }

    @Test
    void fromLabelShouldAcceptAccentsTypedInDecomposedForm() {
        String decomposed = Normalizer.normalize("Açaí", Normalizer.Form.NFD);

        assertThat(decomposed).isNotEqualTo("Açaí"); // garante que o teste exercita a forma decomposta
        assertThat(EstablishmentCategory.fromLabel(decomposed)).contains(EstablishmentCategory.ACAI);
    }

    @Test
    void fromLabelShouldRejectWhatIsNotInTheList() {
        // Categorias antigas ou removidas (Tapioca saiu na V8), grafia sem acento, nome de restaurante e entradas vazias.
        for (String invalid : new String[]{"Pizza", "Sobremesas", "Churrasco", "Tapioca", "Hamburguer", "Acai",
                "Pizzaria Napoli", "", "   ", null}) {
            assertThat(EstablishmentCategory.fromLabel(invalid)).as("valor: %s", invalid).isEmpty();
        }
    }
}
