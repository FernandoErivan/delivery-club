package com.clubedelivery.config;

import com.clubedelivery.dto.EstablishmentRequest;
import com.clubedelivery.dto.EstablishmentResponse;
import com.clubedelivery.dto.PromotionRequest;
import com.clubedelivery.model.Role;
import com.clubedelivery.repository.EstablishmentRepository;
import com.clubedelivery.service.EstablishmentService;
import com.clubedelivery.service.PromotionService;
import com.clubedelivery.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

// Cria estabelecimentos e promoções de demonstracao para o portfolio. As categorias precisam ser da lista oficial
// (EstablishmentCategory): o EstablishmentService recusa qualquer outra.
// Ativado apenas com SEED_DEMO_DATA=true (caso contrario, nao faz nada). Idempotente: pula estabelecimentos que já existem (por nome),
// então reiniciar a aplicação nao duplica nada. As promoções duram 1 ano a partir da criação.
@Slf4j
@Component
public class DemoDataInitializer implements CommandLineRunner {

    private record DemoPromotion(String title, String description, int discountPercent, Integer maxRedemptions) {
    }

    private record DemoEstablishment(String name, String description, String category,
                                     List<DemoPromotion> promotions) {
    }

    private static final List<DemoEstablishment> DEMO = List.of(
            new DemoEstablishment("Pizzaria Napoli", "Pizzas de forno a lenha com massa de fermentação natural.", "Pizzaria", List.of(
                    new DemoPromotion("Pizza grande com 30% OFF", "Válido para qualquer sabor tradicional.", 30, null),
                    new DemoPromotion("Borda recheada com 15% OFF", "Limitado aos primeiros 100 pedidos.", 15, 100))),
            new DemoEstablishment("Burger House", "Hambúrgueres artesanais com ingredientes frescos.", "Hambúrguer", List.of(
                    new DemoPromotion("Combo duplo com 20% OFF", "Dois burgers, batata e refrigerante.", 20, null),
                    new DemoPromotion("Primeira compra com 25% OFF", "Exclusivo para novos clientes.", 25, 200))),
            new DemoEstablishment("Sushi Kenzo", "Culinária japonesa tradicional e contemporânea.", "Japonesa", List.of(
                    new DemoPromotion("Combinado para 2 com 15% OFF", "Vinte peças variadas.", 15, 50))),
            new DemoEstablishment("Doce Tentação", "Bolos, tortas e sobremesas para todos os momentos.", "Doces e Bolos", List.of(
                    new DemoPromotion("Sobremesa com 50% OFF", "Metade do preço na segunda sobremesa.", 50, 30))),
            new DemoEstablishment("Empório Verde", "Refeições saudáveis, bowls e sucos naturais.", "Saudável", List.of(
                    new DemoPromotion("Bowl + suco com 10% OFF", "Combinação do dia.", 10, null))),
            new DemoEstablishment("Churrasco do Gaúcho", "Cortes selecionados na brasa.", "Carnes", List.of(
                    new DemoPromotion("Rodízio com 20% OFF", "Válido de segunda a quinta.", 20, 40)))
    );

    private final EstablishmentRepository establishmentRepository;
    private final EstablishmentService establishmentService;
    private final PromotionService promotionService;
    private final UserService userService;
    private final Clock clock;
    private final boolean enabled;
    private final String demoUserEmail;
    private final String demoUserPassword;

    public DemoDataInitializer(EstablishmentRepository establishmentRepository,
                               EstablishmentService establishmentService,
                               PromotionService promotionService,
                               UserService userService,
                               Clock clock,
                               @Value("${app.demo.enabled:false}") boolean enabled,
                               @Value("${app.demo.user-email}") String demoUserEmail,
                               @Value("${app.demo.user-password}") String demoUserPassword) {
        this.establishmentRepository = establishmentRepository;
        this.establishmentService = establishmentService;
        this.promotionService = promotionService;
        this.userService = userService;
        this.clock = clock;
        this.enabled = enabled;
        this.demoUserEmail = demoUserEmail;
        this.demoUserPassword = demoUserPassword;
    }

    @Override
    public void run(String... args) {
        if (!enabled) {
            return;
        }
        Instant now = Instant.now(clock);
        int created = 0;

        for (DemoEstablishment demo : DEMO) {
            if (establishmentRepository.existsByNameIgnoreCase(demo.name())) {
                continue;
            }
            EstablishmentResponse establishment = establishmentService.create(
                    new EstablishmentRequest(demo.name(), demo.description(), demo.category(), null));

            for (DemoPromotion promotion : demo.promotions()) {
                promotionService.create(new PromotionRequest(
                        establishment.id(), promotion.title(), promotion.description(),
                        promotion.discountPercent(),
                        now.minus(1, ChronoUnit.DAYS), now.plus(365, ChronoUnit.DAYS),
                        promotion.maxRedemptions(), null));
            }
            created++;
        }
        log.info("Dados de demonstração: {} estabelecimento(s) criado(s).", created);

        createDemoUserIfConfigured();
    }

    private void createDemoUserIfConfigured() {
        if (demoUserPassword == null || demoUserPassword.isBlank()) {
            log.info("DEMO_USER_PASSWORD não definida: usuário de demonstração não criado.");
            return;
        }
        if (userService.existsByEmail(demoUserEmail)) {
            return;
        }
        userService.create("Usuário Demo", demoUserEmail, "81999990000", demoUserPassword, Role.USER);
        log.info("Usuário de demonstração {} criado.", demoUserEmail);
    }
}
