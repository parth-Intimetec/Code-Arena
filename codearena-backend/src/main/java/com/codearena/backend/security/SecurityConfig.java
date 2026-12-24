package com.codearena.backend.security;

import com.codearena.contracts.ApiRoutes;
import com.codearena.contracts.identity.UserRole;
import com.codearena.domain.port.TokenProviderPort;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] PUBLIC_DOCS = {
        "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/actuator/health"
    };

    private static final String[] PUBLIC_STATIC = {
        "/", "/index.html", "/css/**", "/js/**", "/favicon.svg"
    };

    private final TokenProviderPort tokenProvider;
    private final EndpointSecurityFilter endpointSecurityFilter;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public SecurityConfig(
            TokenProviderPort tokenProvider,
            EndpointSecurityFilter endpointSecurityFilter,
            RestAuthenticationEntryPoint authenticationEntryPoint,
            RestAccessDeniedHandler accessDeniedHandler) {
        this.tokenProvider = tokenProvider;
        this.endpointSecurityFilter = endpointSecurityFilter;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    FilterRegistrationBean<EndpointSecurityFilter> disableEndpointFilterAutoRegistration() {
        FilterRegistrationBean<EndpointSecurityFilter> registration =
                new FilterRegistrationBean<>(endpointSecurityFilter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(tokenProvider);
        return http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors ->
                        errors.authenticationEntryPoint(authenticationEntryPoint)
                                .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(this::configureAuthorization)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(endpointSecurityFilter, JwtAuthenticationFilter.class)
                .build();
    }

    private void configureAuthorization(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
                    auth) {
        configurePublicRoutes(auth);
        configureProtectedRoutes(auth);
    }

    private void configurePublicRoutes(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
                    auth) {
        auth.requestMatchers(HttpMethod.GET, PUBLIC_STATIC)
                .permitAll()
                .requestMatchers(HttpMethod.GET, ApiRoutes.HEALTH)
                .permitAll()
                .requestMatchers(
                        HttpMethod.POST,
                        ApiRoutes.AUTH_REGISTER,
                        ApiRoutes.AUTH_LOGIN,
                        ApiRoutes.AUTH_REFRESH)
                .permitAll()
                .requestMatchers(PUBLIC_DOCS)
                .permitAll();
    }

    private void configureProtectedRoutes(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry
                    auth) {
        String[] catalogRoles = {
            UserRole.LEARNER.name(), UserRole.PROBLEM_AUTHOR.name(), UserRole.ADMIN.name()
        };
        auth.requestMatchers(ApiRoutes.ADMIN + "/**")
                .hasRole(UserRole.ADMIN.name())
                .requestMatchers(ApiRoutes.AUTHOR + "/**")
                .hasAnyRole(UserRole.PROBLEM_AUTHOR.name(), UserRole.ADMIN.name())
                .requestMatchers(
                        HttpMethod.GET,
                        ApiRoutes.TOPICS,
                        ApiRoutes.PROBLEMS,
                        ApiRoutes.PROBLEMS + "/**",
                        ApiRoutes.LEADERBOARD)
                .hasAnyRole(catalogRoles)
                .requestMatchers(HttpMethod.POST, ApiRoutes.PROBLEMS + "/**")
                .hasAnyRole(catalogRoles)
                .requestMatchers(ApiRoutes.SUBMISSIONS, ApiRoutes.SUBMISSIONS + "/**")
                .hasAnyRole(catalogRoles)
                .anyRequest()
                .authenticated();
    }
}
