package com.clubedelivery.exception;

// Requisicao invalida do cliente que nao é erro de validacao de campo (ex.: ordenacao por campo inexistente). Mapeada para HTTP 400.
public class InvalidRequestException extends RuntimeException {
    public InvalidRequestException(String message) {
        super(message);
    }
}
