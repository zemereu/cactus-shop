package com.cactusshop.backend.security;

import com.cactusshop.backend.exception.NotFoundPage;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private JwtFilter jwtFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(
                        org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/", "/*.html", "/dist/**", "/images/**",
                                "/favicon.ico", "/sitemap.xml", "/robots.txt").permitAll()

                        .requestMatchers(HttpMethod.GET, "/api/auth/me").hasRole("ADMIN")
                        .requestMatchers("/api/auth/login").permitAll()
                        .requestMatchers("/api/auth/logout").permitAll()
                        .requestMatchers("/api/customers/register", "/api/customers/login").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/customers/forgot-password",
                                "/api/customers/reset-password").permitAll()
                        .requestMatchers("/api/customers/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/customers/verify").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/customers/resend-verification").hasRole("CUSTOMER")

                        .requestMatchers(HttpMethod.GET, "/api/cacti").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/cacti/all").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/cacti/{id}").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/orders").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/orders/withdrawal").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/orders/lookup").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/orders/attempt/{key}").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/config").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/orders/my").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.GET, "/api/categories").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/reviews/general").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/reviews/product/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/images/**").permitAll()

                        .requestMatchers(HttpMethod.GET, "/api/customers/me").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.PUT, "/api/customers/me").hasRole("CUSTOMER")
                        .requestMatchers(HttpMethod.POST, "/api/reviews").hasRole("CUSTOMER")

                        .requestMatchers(HttpMethod.POST, "/api/cacti").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/images/upload").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/cacti/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/cacti/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/categories").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/categories/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/orders").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/orders/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/reviews/pending").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/reviews/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/reviews/**").hasRole("ADMIN")

                        .anyRequest().authenticated()
                )
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, ex) -> {
                            // Dispatch-ul intern de eroare păstrează statusul deja setat.
                            if (request.getDispatcherType() == DispatcherType.ERROR) return;

                            if (NotFoundPage.isPageRequest(request)) NotFoundPage.write(response);
                            else response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        })
                        .accessDeniedHandler((request, response, ex) ->
                                response.setStatus(HttpServletResponse.SC_FORBIDDEN)))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}