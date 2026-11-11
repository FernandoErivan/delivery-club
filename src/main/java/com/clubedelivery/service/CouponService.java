package com.clubedelivery.service;

import com.clubedelivery.dto.CouponResponse;
import com.clubedelivery.exception.BusinessException;
import com.clubedelivery.exception.ConflictException;
import com.clubedelivery.exception.ResourceNotFoundException;
import com.clubedelivery.model.Coupon;
import com.clubedelivery.model.CouponStatus;
import com.clubedelivery.model.CouponUsage;
import com.clubedelivery.model.Promotion;
import com.clubedelivery.model.PromotionStatus;
import com.clubedelivery.model.User;
import com.clubedelivery.repository.CouponRepository;
import com.clubedelivery.repository.CouponUsageRepository;
import com.clubedelivery.repository.PromotionRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CouponService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "createdAt", "status");

    // Sem caracteres ambiguos (I, O, 0, 1): facil de ler e digitar.
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CouponRepository couponRepository;
    private final CouponUsageRepository couponUsageRepository;
    private final PromotionRepository promotionRepository;
    private final UserService userService;
    private final Clock clock;


     // Resgata uma promocao gerando um cupom para o usuario logado.
     // Regras (todas no servidor): promocao disponivel, uma vez por usuario e controle de saldo atomico.

    @Transactional
    public CouponResponse redeem(String userEmail, Long promotionId) {
        Instant now = Instant.now(clock);
        User user = getUserOrThrow(userEmail);

        Promotion promotion = promotionRepository.findById(promotionId)
                .orElseThrow(() -> promotionNotFound(promotionId));

        // Mesma visibilidade do detalhe publico: pausada ou ainda nao iniciada "nao existe" para o cliente
        if (promotion.getStatus() == PromotionStatus.PAUSED || promotion.getStartsAt().isAfter(now)) {
            throw promotionNotFound(promotionId);
        }
        if (!promotion.isAvailableAt(now)) {
            throw new BusinessException("Promoção indisponível: encerrada ou com resgates esgotados");
        }
        if (couponRepository.existsByUserIdAndPromotionId(user.getId(), promotionId)) {
            throw new ConflictException("Você já resgatou esta promoção");
        }

        // Reserva o resgate em UMA instrucao SQL: nunca passa do limite, mesmo com requisicoes simultaneas
        if (promotionRepository.tryIncrementRedeemed(promotionId, now) == 0) {
            throw new BusinessException("Promoção esgotada ou indisponível");
        }

        Coupon coupon = new Coupon();
        coupon.setCode(generateCode());
        coupon.setUser(user);
        coupon.setPromotion(promotion);
        coupon.setStatus(CouponStatus.AVAILABLE);

        try {
            couponRepository.saveAndFlush(coupon);
        } catch (DataIntegrityViolationException e) {
            // Duplo clique/requisicoes simultaneas: a UNIQUE (user, promotion) do banco barrou a segunda.
            // A excecao desfaz a transacao inteira, inclusive a reserva do resgate acima.
            throw new ConflictException("Você já resgatou esta promoção");
        }
        return CouponResponse.from(coupon, null, now);
    }

    // Historico do usuario logado, com filtro opcional por status efetivo.
    @Transactional(readOnly = true)
    public Page<CouponResponse> findMine(String userEmail, CouponStatus status, Pageable pageable) {
        SortValidator.validate(pageable, SORTABLE_FIELDS);
        Instant now = Instant.now(clock);
        Long userId = getUserOrThrow(userEmail).getId();

        Specification<Coupon> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (status != null) {
                Join<Coupon, Promotion> promotion = root.join("promotion");
                switch (status) {
                    case AVAILABLE -> predicates.add(cb.and(
                            cb.equal(root.get("status"), CouponStatus.AVAILABLE),
                            cb.greaterThan(promotion.<Instant>get("expiresAt"), now)));
                    case USED -> predicates.add(cb.equal(root.get("status"), CouponStatus.USED));
                    case EXPIRED -> predicates.add(cb.or(
                            cb.equal(root.get("status"), CouponStatus.EXPIRED),
                            cb.and(cb.equal(root.get("status"), CouponStatus.AVAILABLE),
                                    cb.lessThanOrEqualTo(promotion.<Instant>get("expiresAt"), now))));
                }
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<Coupon> page = couponRepository.findAll(spec, pageable);

        // Uma unica consulta traz a data de uso de todos os cupons usados da pagina
        List<Long> usedIds = page.getContent().stream()
                .filter(c -> c.getStatus() == CouponStatus.USED)
                .map(Coupon::getId)
                .toList();
        Map<Long, Instant> usedAtByCoupon = usedIds.isEmpty()
                ? Map.of()
                : couponUsageRepository.findByCouponIdIn(usedIds).stream()
                        .collect(Collectors.toMap(u -> u.getCoupon().getId(), CouponUsage::getUsedAt));

        return page.map(c -> CouponResponse.from(c, usedAtByCoupon.get(c.getId()), now));
    }


     // Utiliza o cupom (no sistema real, quem chama é o serviço de pedidos; aqui simula o pedido).
     // Somente o dono pode usar, uma unica vez, e apenas com a promocao ativa.

    @Transactional
    public CouponResponse use(String userEmail, String rawCode) {
        Instant now = Instant.now(clock);
        User user = getUserOrThrow(userEmail);
        String code = rawCode.trim().toUpperCase(Locale.ROOT);

        // Cupom de outro usuario responde como inexistente (nao revela que o codigo existe)
        Coupon coupon = couponRepository.findByCode(code)
                .filter(c -> c.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Cupom não encontrado"));

        if (coupon.getStatus() == CouponStatus.USED) {
            throw new BusinessException("Cupom já utilizado");
        }
        PromotionStatus promotionStatus = coupon.getPromotion().effectiveStatus(now);
        if (promotionStatus == PromotionStatus.EXPIRED) {
            throw new BusinessException("Cupom expirado");
        }
        if (promotionStatus == PromotionStatus.PAUSED) {
            throw new BusinessException("A promoção está pausada: o cupom está temporariamente indisponível");
        }

        // Atualizacao atomica: se outra requisicao usou o cupom no mesmo instante, retorna 0
        if (couponRepository.markAsUsed(coupon.getId()) == 0) {
            throw new BusinessException("Cupom já utilizado");
        }
        coupon.setStatus(CouponStatus.USED);

        CouponUsage usage = new CouponUsage();
        usage.setCoupon(coupon);
        usage.setUsedAt(now);
        couponUsageRepository.save(usage);

        return CouponResponse.from(coupon, now, now);
    }

    // ---------------------------------------------------------------- helpers

    private User getUserOrThrow(String email) {
        return userService.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado"));
    }

    private ResourceNotFoundException promotionNotFound(Long id) {
        return new ResourceNotFoundException("Promoção " + id + " não encontrada");
    }

    // Formato XXXXX-XXXXX, gerado com SecureRandom (imprevisivel).
    static String generateCode() {
        StringBuilder sb = new StringBuilder(11);
        for (int i = 0; i < 10; i++) {
            if (i == 5) {
                sb.append('-');
            }
            sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return sb.toString();
    }
}
