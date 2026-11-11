package com.clubedelivery.model;

// Status gravado no banco. O status EXPIRED tambem e CALCULADO na leitura:
// uma promocao ACTIVE cujo prazo ja passou e tratada como EXPIRED (nao ha job agendado).
public enum PromotionStatus {
    ACTIVE,
    PAUSED,
    EXPIRED
}
