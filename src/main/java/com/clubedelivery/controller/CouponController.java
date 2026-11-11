package com.clubedelivery.controller;

import com.clubedelivery.config.OpenApiConfig;
import com.clubedelivery.dto.CouponResponse;
import com.clubedelivery.model.CouponStatus;
import com.clubedelivery.service.CouponService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Coupons", description = "Resgate, uso e histórico de cupons do usuário logado")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class CouponController {

    private final CouponService couponService;

    @PostMapping("/coupons/redeem/{promotionId}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Resgata uma promoção e gera o cupom (um por usuário e promoção)")
    public CouponResponse redeem(Authentication authentication, @PathVariable Long promotionId) {
        return couponService.redeem(authentication.getName(), promotionId);
    }

    @PostMapping("/coupons/{code}/use")
    @Operation(summary = "Utiliza o cupom (simula a aplicação em um pedido)")
    public CouponResponse use(Authentication authentication, @PathVariable String code) {
        return couponService.use(authentication.getName(), code);
    }

    @GetMapping("/users/me/coupons")
    @Operation(summary = "Meus cupons (histórico), com filtro opcional por status")
    public Page<CouponResponse> myCoupons(
            Authentication authentication,
            @RequestParam(required = false) CouponStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt",
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return couponService.findMine(authentication.getName(), status, pageable);
    }
}
