package com.clubedelivery.controller;

import com.clubedelivery.dto.PromotionResponse;
import com.clubedelivery.service.PromotionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/promotions")
@RequiredArgsConstructor
@Tag(name = "Promotions", description = "Promoções disponíveis no clube (público)")
public class PromotionController {

    private final PromotionService service;

    @GetMapping
    @Operation(summary = "Lista promoções disponíveis agora (paginado), com busca e filtros opcionais")
    public Page<PromotionResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long establishmentId,
            @ParameterObject @PageableDefault(size = 20, sort = "expiresAt") Pageable pageable) {
        return service.findPublic(q, category, establishmentId, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha uma promoção")
    public PromotionResponse get(@PathVariable Long id) {
        return service.findPublicById(id);
    }
}
