package com.clubedelivery.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

// Registro da utilização de um cupom (histórico e base para relatórios).
@Entity
@Table(name = "coupon_usages")
@Getter
@Setter
public class CouponUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false, unique = true)
    private Coupon coupon;

    @Column(name = "used_at", nullable = false)
    private Instant usedAt;
}
