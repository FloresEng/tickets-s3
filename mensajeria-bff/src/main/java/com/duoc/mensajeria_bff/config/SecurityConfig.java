package com.duoc.mensajeria_bff.config;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers(HttpMethod.GET, "/bff/eventos")
                    .hasAnyRole("ADMIN", "USER")
                .requestMatchers(HttpMethod.POST, "/bff/eventos")
                    .hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/bff/tickets/generar")
                    .hasAnyRole("ADMIN", "USER")
                .requestMatchers(HttpMethod.PUT, "/bff/tickets/*")
                    .hasRole("ADMIN")
                .requestMatchers("/bff/boletas/**")
                    .hasRole("ADMIN")
                .anyRequest().authenticated())
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter scopesConverter = new JwtGrantedAuthoritiesConverter();
        Converter<Jwt, Collection<GrantedAuthority>> authoritiesConverter = jwt -> {
            Set<GrantedAuthority> authorities = new HashSet<>(scopesConverter.convert(jwt));
            addClaimAuthorities(jwt.getClaim("extension_role"), authorities);
            addClaimAuthorities(jwt.getClaim("role"), authorities);
            addClaimAuthorities(jwt.getClaim("roles"), authorities);
            return authorities;
        };

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }

    private void addClaimAuthorities(Object claimValue, Set<GrantedAuthority> authorities) {
        if (claimValue instanceof String role) {
            addRole(role, authorities);
        } else if (claimValue instanceof Collection<?> roles) {
            for (Object role : roles) {
                if (role instanceof String roleValue) {
                    addRole(roleValue, authorities);
                }
            }
        }
    }

    private void addRole(String role, Set<GrantedAuthority> authorities) {
        String normalized = role.trim().toUpperCase();
        if (!normalized.isEmpty()) {
            authorities.add(new SimpleGrantedAuthority(
                    normalized.startsWith("ROLE_") ? normalized : "ROLE_" + normalized));
        }
    }
}
