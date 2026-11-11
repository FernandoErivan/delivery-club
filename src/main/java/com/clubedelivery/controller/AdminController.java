package com.clubedelivery.controller;

import com.clubedelivery.config.OpenApiConfig;
import com.clubedelivery.dto.DashboardResponse;
import com.clubedelivery.dto.PromotionRequest;
import com.clubedelivery.dto.PromotionResponse;
import com.clubedelivery.dto.PromotionStatusRequest;
import com.clubedelivery.model.PromotionStatus;
import com.clubedelivery.service.DashboardService;
import com.clubedelivery.service.PromotionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

// Área administrativa: exige perfil ADMIN (definido em SecurityConfig).
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Gestão de promoções e indicadores (ADMIN)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AdminController {

    private final PromotionService promotionService;
    private final DashboardService dashboardService;

    @GetMapping("/dashboard")
    @Operation(summary = "Indicadores do clube: usuários, promoções ativas, cupons, conversão e ranking")
    public DashboardResponse dashboard(@RequestParam(defaultValue = "5") int top) {
        return dashboardService.getDashboard(top);
    }

    @GetMapping("/promotions")
    @Operation(summary = "Lista todas as promoções (inclui pausadas e expiradas)")
    public Page<PromotionResponse> listPromotions(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long establishmentId,
            @RequestParam(required = false) PromotionStatus status,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt",
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return promotionService.findAllAdmin(q, establishmentId, status, pageable);
    }

    @GetMapping("/promotions/{id}")
    @Operation(summary = "Detalha uma promoção (qualquer status)")
    public PromotionResponse getPromotion(@PathVariable Long id) {
        return promotionService.findByIdAdmin(id);
    }

    @PostMapping("/promotions")
    @Operation(summary = "Cadastra uma promoção")
    public ResponseEntity<PromotionResponse> createPromotion(@Valid @RequestBody PromotionRequest request) {
        PromotionResponse created = promotionService.create(request);
        return ResponseEntity
                .created(URI.create("/api/admin/promotions/" + created.id()))
                .body(created);
    }

    @PutMapping("/promotions/{id}")
    @Operation(summary = "Atualiza todos os dados de uma promoção (substituição completa)")
    public PromotionResponse updatePromotion(@PathVariable Long id,
                                             @Valid @RequestBody PromotionRequest request) {
        return promotionService.update(id, request);
    }

    @PatchMapping("/promotions/{id}/status")
    @Operation(summary = "Pausa, reativa ou encerra uma promoção (envia só o status)")
    public PromotionResponse updatePromotionStatus(@PathVariable Long id,
                                                   @Valid @RequestBody PromotionStatusRequest request) {
        return promotionService.updateStatus(id, request.status());
    }

    @DeleteMapping("/promotions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove uma promoção")
    public void deletePromotion(@PathVariable Long id) {
        promotionService.delete(id);
    }
}
