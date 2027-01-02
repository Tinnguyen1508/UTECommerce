package vn.ute.utecommerce.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import vn.ute.utecommerce.security.AuditAccessDeniedHandler;

@Configuration
public class SecurityConfig {
    @Bean
    org.springframework.security.core.session.SessionRegistry sessions() {
        return new org.springframework.security.core.session.SessionRegistryImpl();
    }

    @Bean
    org.springframework.security.web.session.HttpSessionEventPublisher sessionEvents() {
        return new org.springframework.security.web.session.HttpSessionEventPublisher();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuditAccessDeniedHandler auditAccessDeniedHandler) throws Exception {
        return http
            .sessionManagement(s -> s.maximumSessions(-1).sessionRegistry(sessions()))
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/track", "/api/payment/vnpay-ipn", "/api/payment/sepay-webhook", "/api/licenses/verify"))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/products/*/feedback").authenticated()
                .requestMatchers("/", "/login", "/register", "/verify-email", "/verify-email/**", "/forgot-password", "/reset-password", "/products/**", "/a/**", "/media/**", "/payment/vnpay-return", "/api/payment/vnpay-ipn", "/api/payment/sepay-webhook", "/api/licenses/verify", "/api/licenses/public-key", "/css/**", "/js/**", "/robots.txt", "/sitemap.xml", "/error", "/api/track").permitAll()
                .requestMatchers("/account/roles").access(new org.springframework.security.web.access.expression.WebExpressionAuthorizationManager(
                    "isAuthenticated() and !hasRole('ADMIN')"))
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/manager", "/manager/**").hasRole("MANAGER")
                .requestMatchers("/shipper", "/shipper/**").hasRole("SHIPPER")
                .requestMatchers("/affiliate/**").hasRole("AFFILIATE")
                .requestMatchers("/ws", "/ws/**").authenticated()
                .requestMatchers("/author/**").hasRole("AUTHOR")
                .requestMatchers("/cart/**", "/checkout/**", "/payment/**", "/orders/**", "/licenses/**", "/wishlist/**", "/account/**").authenticated()
                .anyRequest().permitAll())
            .formLogin(form -> form.loginPage("/login").successHandler((request, response, authentication) -> {
                boolean admin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
                response.sendRedirect(request.getContextPath() + (admin ? "/admin/reviews" : "/"));
            }).permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/").permitAll())
            .exceptionHandling(errors -> errors.accessDeniedHandler(auditAccessDeniedHandler))
            .httpBasic(Customizer.withDefaults())
            .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
