package com.jmi.pdm.config;

import com.jmi.pdm.security.JwtAuthFilter;
import com.jmi.pdm.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * One filter chain serves both clients:
 *  - REST clients/devices: stateless "Authorization: Bearer <jwt>" (CSRF not applicable),
 *  - the Thymeleaf dashboard: classic form login + session cookie (CSRF token required on writes).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    static final String OPERATOR = "OPERATOR";
    static final String ENGINEER = "MAINTENANCE_ENGINEER";

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        // Requests that authenticate with a bearer token (or the token-issuing login call) are CSRF-exempt.
        RequestMatcher csrfExempt = request -> {
            String auth = request.getHeader("Authorization");
            return (auth != null && auth.startsWith("Bearer ")) || "/api/auth/login".equals(request.getRequestURI());
        };
        RequestMatcher apiRequest = request -> request.getRequestURI().startsWith("/api/");

        http
            .csrf(csrf -> csrf.ignoringRequestMatchers(csrfExempt))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/error", "/css/**", "/js/**", "/vendor/**",
                                 "/actuator/health", "/actuator/health/**", "/api/auth/login").permitAll()
                // --- maintenance engineers only
                .requestMatchers(HttpMethod.POST, "/api/alerts/*/resolve").hasRole(ENGINEER)
                .requestMatchers(HttpMethod.POST, "/api/machines/**", "/api/maintenance/**",
                                 "/api/users/**", "/api/simulator/**").hasRole(ENGINEER)
                .requestMatchers(HttpMethod.PUT, "/api/machines/**", "/api/users/**").hasRole(ENGINEER)
                .requestMatchers(HttpMethod.DELETE, "/api/machines/**", "/api/users/**").hasRole(ENGINEER)
                .requestMatchers("/api/users/**").hasRole(ENGINEER)
                // --- everything else in the API: any signed-in role
                .requestMatchers("/api/**").hasAnyRole(OPERATOR, ENGINEER)
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/dashboard", true)
                .permitAll())
            .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll())
            // API callers get a plain 401 instead of a redirect to the login page
            .exceptionHandling(ex -> ex.defaultAuthenticationEntryPointFor(
                new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED), apiRequest))
            .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
