package com.quizarena.security;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
@Configuration
public class SecurityConfig {
    @Bean
    JwtDecoder jwtDecoder(@Value("${QUIZ_ISSUER}") String issuer,@Value("${QUIZ_CLIENT_ID}") String clientId) {
        var decoder=NimbusJwtDecoder.withJwkSetUri(issuer+"/.well-known/jwks.json").build();
        OAuth2TokenValidator<Jwt> claims=jwt -> {
            if ("access".equals(jwt.getClaimAsString("token_use")) && clientId.equals(jwt.getClaimAsString("client_id"))
                && jwt.getSubject()!=null && !jwt.getSubject().isBlank())
                return OAuth2TokenValidatorResult.success();
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Unexpected token claims",null));
        };
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),claims));
        return decoder;
    }
    @Bean
    SecurityFilterChain api(HttpSecurity http) throws Exception {
        return http.csrf(c->c.disable()).requestCache(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a->a.requestMatchers("/api/health").permitAll().anyRequest().hasAuthority("SCOPE_quizarena/play"))
            .oauth2ResourceServer(o->o.jwt(j->{})).build();
    }
}
