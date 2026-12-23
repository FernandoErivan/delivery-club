package com.clubedelivery.model;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;


// Categorias oficiais de estabelecimento. Só estas são aceitas na API.
// <p>No banco continua sendo gravado o texto ({@link #label()}), e não o nome da constante: assim os
// dados e o contrato da API não mudaram. Esta lista precisa ficar idêntica à da constraint
// {@code chk_establishments_category} (migration V7) e à do front-end ({@code src/lib/categories.ts}).
// Para incluir uma categoria: adicione aqui, crie uma migration que recrie a constraint e atualize o front.

public enum EstablishmentCategory {

    // Refeições e pratos
    BRASILEIRA("Brasileira"),
    MARMITA("Marmita"),
    SAUDAVEL("Saudável"),
    VEGETARIANA_VEGANA("Vegetariana/Vegana"),
    MASSAS("Massas"),
    CARNES("Carnes"),
    FRUTOS_DO_MAR("Frutos do Mar"),
    JAPONESA("Japonesa"),
    CHINESA("Chinesa"),
    ARABE("Árabe"),
    ITALIANA("Italiana"),

    // Lanches rápidos
    LANCHES("Lanches"),
    HAMBURGUER("Hambúrguer"),
    PIZZARIA("Pizzaria"),
    PASTEL("Pastel"),
    SALGADOS("Salgados"),
    HOT_DOG("Hot Dog"),
    TAPIOCA("Tapioca"),

    // Doces e cafés
    DOCES_E_BOLOS("Doces e Bolos"),
    ACAI("Açaí"),
    SORVETES("Sorvetes"),
    PADARIA("Padaria"),
    CAFETERIA("Cafeteria");

    private final String label;

    EstablishmentCategory(String label) {
        this.label = label;
    }

    // Texto oficial, exatamente como é salvo no banco e devolvido pela API (ex.: "Frutos do Mar").
    public String label() {
        return label;
    }


     // Encontra a categoria pelo texto, ignorando espaços nas pontas e diferença entre maiúsculas e minúsculas
     // ("  pizzaria " vale como "Pizzaria"). Os acentos precisam estar certos ("Hamburguer" não vale).

    public static Optional<EstablishmentCategory> fromLabel(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String wanted = Normalizer.normalize(value.trim(), Normalizer.Form.NFC);
        return Arrays.stream(values())
                .filter(category -> category.label.equalsIgnoreCase(wanted))
                .findFirst();
    }

    // Todos os textos oficiais, na ordem de declaração.
    public static List<String> labels() {
        return Arrays.stream(values()).map(EstablishmentCategory::label).toList();
    }
}
