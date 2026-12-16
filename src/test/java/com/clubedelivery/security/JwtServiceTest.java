package com.clubedelivery.security;

import com.clubedelivery.model.Role;
import com.clubedelivery.model.User;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** Teste de ida e volta: gera um token e valida com o mesmo segredo, sem subir o Spring. */
class JwtServiceTest {

    private static final String SECRET = "segredo-de-teste-com-mais-de-32-caracteres!!";

    private JwtService jwtService;
    private JwtDecoder decoder;

    @BeforeEach
    void setUp() {
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        jwtService = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(key)), 120);
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static User admin() {
        User u = new User();
        u.setId(7L);
        u.setEmail("admin@exemplo.com");
        u.setRole(Role.ADMIN);
        return u;
    }

    @Test
    void generatedTokenShouldCarrySubjectRoleAndExpiration() {
        String token = jwtService.generateToken(admin());

        Jwt jwt = decoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo("admin@exemplo.com");
        assertThat(jwt.getClaimAsStringList("roles")).containsExactly("ADMIN");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(120));
    }

    @Test
    void expirationSecondsShouldMatchConfiguredMinutes() {
        assertThat(jwtService.getExpirationSeconds()).isEqualTo(7200L);
    }

    @Test
    void everyTokenShouldHaveItsOwnUniqueId() {
        Jwt first = decoder.decode(jwtService.generateToken(admin()));
        Jwt second = decoder.decode(jwtService.generateToken(admin()));

        assertThat(first.getId()).isNotBlank();
        assertThat(second.getId()).isNotBlank().isNotEqualTo(first.getId());
    }

    @Test
    void tokenShouldCarryThePasswordVersionOfTheUser() {
        User user = admin();
        user.setPasswordVersion(2);

        Jwt jwt = decoder.decode(jwtService.generateToken(user));

        Number version = jwt.getClaim("pv");
        assertThat(version.intValue()).isEqualTo(2);
    }
}
