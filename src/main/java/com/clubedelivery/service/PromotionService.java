package com.clubedelivery.service;

import com.clubedelivery.dto.PromotionRequest;
import com.clubedelivery.dto.PromotionResponse;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.InvalidRequestException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Establishment;
import com.clubedelivery.model.Promotion;
import com.clubedelivery.model.PromotionStatus;
import com.clubedelivery.repository.CouponRepository;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.repository.PromotionRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PromotionService {

    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "title", "discountPercent", "startsAt", "expiresAt", "createdAt");

    private final PromotionRepository promotionRepository;
    private final EstablishmentRepository establishmentRepository;
    private final CouponRepository couponRepository;
    private final Clock clock;

    // ---------------------------------------------------------------- publico

    // Somente promoções disponiveis agora: ACTIVE, dentro do periodo e com saldo de resgates.
    @Transactional(readOnly = true)
    public Page<PromotionResponse> findPublic(String q, String category, Long establishmentId, Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        Instant now = Instant.now(clock);

        Specification<Promotion> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), PromotionStatus.ACTIVE));
            predicates.add(cb.lessThanOrEqualTo(root.<Instant>get("startsAt"), now));
            predicates.add(cb.greaterThan(root.<Instant>get("expiresAt"), now));
            predicates.add(cb.or(
                    cb.isNull(root.get("maxRedemptions")),
                    cb.lessThan(root.<Integer>get("redeemedCount"), root.<Integer>get("maxRedemptions"))));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        spec = spec.and(commonFilters(q, category, establishmentId));

        return promotionRepository.findAll(spec, pageable).map(p -> PromotionResponse.from(p, now));
    }

    // Detalhe publico: 404 para promocoes pausadas ou que ainda nao comecaram. Expiradas continuam visiveis.
    @Transactional(readOnly = true)
    public PromotionResponse findPublicById(Long id) {
        Instant now = Instant.now(clock);
        Promotion promotion = getOrThrow(id);
        if (promotion.getStatus() == PromotionStatus.PAUSED || promotion.getStartsAt().isAfter(now)) {
            throw notFound(id);
        }
        return PromotionResponse.from(promotion, now);
    }

    // ------------------------------------------------------------------ admin

    @Transactional(readOnly = true)
    public Page<PromotionResponse> findAllAdmin(String q, Long establishmentId, PromotionStatus status,
                                                Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        Instant now = Instant.now(clock);

        Specification<Promotion> spec = commonFilters(q, null, establishmentId);
        if (status != null) {
            spec = spec.and(statusFilter(status, now));
        }
        return promotionRepository.findAll(spec, pageable).map(p -> PromotionResponse.from(p, now));
    }

    @Transactional(readOnly = true)
    public PromotionResponse findByIdAdmin(Long id) {
        return PromotionResponse.from(getOrThrow(id), Instant.now(clock));
    }

    @Transactional
    public PromotionResponse create(PromotionRequest request) {
        Establishment establishment = getEstablishmentOrThrow(request.establishmentId());
        validatePeriod(request);

        Promotion promotion = new Promotion();
        apply(promotion, request, establishment);
        promotion.setStatus(request.status() == null ? PromotionStatus.ACTIVE : request.status());
        promotion.setRedeemedCount(0);

        return PromotionResponse.from(promotionRepository.save(promotion), Instant.now(clock));
    }

    @Transactional
    public PromotionResponse update(Long id, PromotionRequest request) {
        Promotion promotion = getOrThrow(id);
        Establishment establishment = getEstablishmentOrThrow(request.establishmentId());
        validatePeriod(request);

        if (request.maxRedemptions() != null && request.maxRedemptions() < promotion.getRedeemedCount()) {
            throw new InvalidRequestException("A quantidade máxima de resgates (" + request.maxRedemptions()
                    + ") não pode ser menor que a já resgatada (" + promotion.getRedeemedCount() + ")");
        }

        apply(promotion, request, establishment);
        if (request.status() != null) {
            promotion.setStatus(request.status());
        }
        return PromotionResponse.from(promotion, Instant.now(clock)); // entidade gerenciada: flush no commit
    }

    // Troca apenas o status (pausar, reativar ou encerrar), sem exigir os demais campos.
    @Transactional
    public PromotionResponse updateStatus(Long id, PromotionStatus status) {
        Promotion promotion = getOrThrow(id);
        promotion.setStatus(status);
        return PromotionResponse.from(promotion, Instant.now(clock)); // entidade gerenciada: flush no commit
    }

    @Transactional
    public void delete(Long id) {
        Promotion promotion = getOrThrow(id);
        if (couponRepository.existsByPromotionId(id)) {
            throw new ConflictException(
                    "A promoção possui cupons resgatados e não pode ser excluída. Pause-a para retirá-la do clube.");
        }
        promotionRepository.delete(promotion);
    }

    // ---------------------------------------------------------------- helpers

    private Promotion getOrThrow(Long id) {
        return promotionRepository.findById(id).orElseThrow(() -> notFound(id));
    }

    private ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Promoção " + id + " não encontrada");
    }

    private Establishment getEstablishmentOrThrow(Long establishmentId) {
        return establishmentRepository.findById(establishmentId)
                .orElseThrow(() -> new InvalidRequestException(
                        "Estabelecimento " + establishmentId + " não encontrado"));
    }

    private void validatePeriod(PromotionRequest request) {
        if (!request.expiresAt().isAfter(request.startsAt())) {
            throw new InvalidRequestException("A data de término deve ser posterior à data de início");
        }
    }

    private void apply(Promotion target, PromotionRequest source, Establishment establishment) {
        target.setEstablishment(establishment);
        target.setTitle(source.title().trim());
        target.setDescription(source.description());
        target.setDiscountPercent(source.discountPercent());
        target.setStartsAt(source.startsAt());
        target.setExpiresAt(source.expiresAt());
        target.setMaxRedemptions(source.maxRedemptions());
    }

    // Filtros opcionais: busca por titulo, categoria do estabelecimento e id do estabelecimento.
    private Specification<Promotion> commonFilters(String q, String category, Long establishmentId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (q != null && !q.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("title")), "%" + q.trim().toLowerCase() + "%"));
            }
            if (establishmentId != null) {
                predicates.add(cb.equal(root.get("establishment").get("id"), establishmentId));
            }
            if (category != null && !category.isBlank()) {
                Join<Promotion, Establishment> establishment = root.join("establishment");
                predicates.add(cb.equal(cb.lower(establishment.<String>get("category")),
                        category.trim().toLowerCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    // Filtro por status EFETIVO (mesma regra usada na resposta).
    private Specification<Promotion> statusFilter(PromotionStatus status, Instant now) {
        return (root, query, cb) -> switch (status) {
            case ACTIVE -> cb.and(
                    cb.equal(root.get("status"), PromotionStatus.ACTIVE),
                    cb.greaterThan(root.<Instant>get("expiresAt"), now));
            case PAUSED -> cb.equal(root.get("status"), PromotionStatus.PAUSED);
            case EXPIRED -> cb.or(
                    cb.equal(root.get("status"), PromotionStatus.EXPIRED),
                    cb.and(cb.equal(root.get("status"), PromotionStatus.ACTIVE),
                            cb.lessThanOrEqualTo(root.<Instant>get("expiresAt"), now)));
        };
    }
}
