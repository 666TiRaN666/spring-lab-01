package kz.iitu.springlab.reviews;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The permission the handout asks for — /api/slow open for the load generator — lives only in the perf profile.
 * In every other profile there is neither the endpoint nor this rule, so the merged code permits nothing new.
 */
@Profile("perf")
@Configuration
public class PerfSecurityConfiguration {
    @Bean
    @Order(0)
    SecurityFilterChain slowEndpointChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/api/slow")
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
