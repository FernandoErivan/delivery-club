package com.clubedelivery.model;

 // Status gravado no banco. O status EXPIRED também é CALCULADO na leitura:
 // uma promoção ACTIVE cujo prazo já passou é tratada como EXPIRED (não há job agendado).
public enum PromotionStatus {
    ACTIVE,
    PAUSED,
    EXPIRED
}
