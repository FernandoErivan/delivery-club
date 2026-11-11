package com.clubedelivery.exception;

// Violação de regra de negócio (ex.: cupom expirado). Mapeada para HTTP 422.
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
