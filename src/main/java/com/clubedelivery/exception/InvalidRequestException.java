package com.clubedelivery.exception;

// Requisição inválida do cliente que não é erro de validação de campo (ex.: ordenação por campo inexistente). Mapeada para HTTP 400.
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
