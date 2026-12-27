package com.clubedelivery.exception;

// Violação de regra de negócio que pertence a um campo do formulário (ex.: "senha atual incorreta").
// Mapeada para HTTP 422, como a BusinessException, mas já devolve o campo em "fields" para o front mostrá-lo no lugar certo.
public class FieldBusinessException extends BusinessException {

    private final String field;

    public FieldBusinessException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
