package com.clubedelivery.exception;

// Violacao de regra de negocio (ex.: cupom expirado). Mapeada para HTTP 422.
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
