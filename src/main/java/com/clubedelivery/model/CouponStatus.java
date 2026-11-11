package com.clubedelivery.model;


// Status gravado: AVAILABLE ou USED. O status EXPIRED é CALCULADO na leitura:
// um cupom AVAILABLE cuja promoção ja venceu é tratado como EXPIRED.

public enum CouponStatus {
    AVAILABLE,
    USED,
    EXPIRED
}
