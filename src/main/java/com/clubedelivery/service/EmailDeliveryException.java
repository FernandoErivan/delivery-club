package com.clubedelivery.service;

// Falha ao entregar um e-mail ao provedor (erro HTTP, rede fora do ar, timeout...).
public class EmailDeliveryException extends RuntimeException {

    public EmailDeliveryException(String message) {
        super(message);
    }

    public EmailDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
