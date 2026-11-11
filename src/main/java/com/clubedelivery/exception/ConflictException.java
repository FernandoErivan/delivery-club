package com.clubedelivery.exception;

// Conflito com o estado atual (ex.: e-mail já cadastrado). Mapeada para HTTP 409.
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
