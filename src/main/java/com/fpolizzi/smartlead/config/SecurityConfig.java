package com.fpolizzi.smartlead.config;

import com.fpolizzi.smartlead.security.LoginAttemptFilter;
import com.fpolizzi.smartlead.security.LoginAttemptLimiter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.header.HeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import java.io.IOException;

/**
 * Two filter chains: the REST API uses HTTP Basic without sessions, the web UI a login form with CSRF protection.
 * Which database a request reaches is decided separately, by RoutingDataSource.
 */
@Configuration
public class SecurityConfig {

    private static final String ADMIN = "ADMIN";
    private static final String USER = "USER";
    private static final String DEMO = "DEMO";

    /** Scripts only from the application; styles also from the Bootstrap CDN, whose file has an integrity hash. */
    private static final String CONTENT_SECURITY_POLICY = "default-src 'self'; script-src 'self'; "
            + "style-src 'self' https://cdn.jsdelivr.net; img-src 'self' data:; object-src 'none'; "
            + "base-uri 'self'; form-action 'self'; frame-ancestors 'self'";

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurity(HttpSecurity http, LoginAttemptLimiter limiter) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, e) -> {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"smartlead\"");
            writeProblem(response, HttpStatus.UNAUTHORIZED, "Authentication is required");
        };
        AccessDeniedHandler forbidden = (request, response, e) ->
                writeProblem(response, HttpStatus.FORBIDDEN, "You are not allowed to do this");

        LoginAttemptFilter loginLimit = new LoginAttemptFilter(limiter, (request, response) ->
                writeProblem(response, HttpStatus.TOO_MANY_REQUESTS, "Too many failed logins. Try again later"));

        return http
                .addFilterBefore(loginLimit, BasicAuthenticationFilter.class)
                .securityMatcher("/messages/**", "/leads/**")
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/messages/**").hasAnyRole(ADMIN, USER, DEMO)
                        // One lead by id; TicketService limits users to leads from their own messages.
                        .requestMatchers(HttpMethod.GET, "/leads/{leadId}").hasAnyRole(ADMIN, USER, DEMO)
                        .anyRequest().hasAnyRole(ADMIN, DEMO))
                .httpBasic(basic -> basic.authenticationEntryPoint(unauthorized))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                // No cookie ever authenticates these requests, so there is nothing for CSRF to abuse.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain webSecurity(HttpSecurity http, SessionRegistry sessionRegistry,
                                    LoginAttemptLimiter limiter) throws Exception {
        LoginAttemptFilter loginLimit = new LoginAttemptFilter(limiter, (request, response) ->
                response.sendRedirect(request.getContextPath() + "/login?blocked"));

        return http
                .addFilterBefore(loginLimit, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/login", "/error", "/favicon.ico", "/css/**", "/js/**").permitAll()
                        // The console can open any database, including production, so demo accounts are excluded.
                        .requestMatchers("/h2-console/**").hasRole(ADMIN)
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                        .hasAnyRole(ADMIN, DEMO)
                        .requestMatchers(HttpMethod.GET, "/ui/leads/{leadId}").hasAnyRole(ADMIN, USER, DEMO)
                        .requestMatchers("/ui/leads/**", "/ui/admin/**").hasAnyRole(ADMIN, DEMO)
                        // The demo account is shared, so its password is not the visitor's to change.
                        .requestMatchers("/ui/account/**").hasAnyRole(ADMIN, USER)
                        .requestMatchers("/ui/**").hasAnyRole(ADMIN, USER, DEMO)
                        .anyRequest().denyAll())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/ui").permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .sessionManagement(session -> session.sessionConcurrency(concurrency -> concurrency
                        .maximumSessions(-1)
                        .sessionRegistry(sessionRegistry)
                        .expiredUrl("/login?expired")))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin)
                        .addHeaderWriter(contentSecurityPolicy()))
                .build();
    }

    /** For the application's own pages. Swagger UI and the H2 console need inline code, so they are left out. */
    private static HeaderWriter contentSecurityPolicy() {
        PathPatternRequestMatcher.Builder path = PathPatternRequestMatcher.withDefaults();
        RequestMatcher tools = new OrRequestMatcher(path.matcher("/swagger-ui/**"), path.matcher("/swagger-ui.html"),
                path.matcher("/h2-console/**"));
        return new DelegatingRequestMatcherHeaderWriter(new NegatedRequestMatcher(tools),
                new StaticHeadersWriter("Content-Security-Policy", CONTENT_SECURITY_POLICY));
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    /** The detail is always a constant from this class, so it needs no JSON escaping. */
    private static void writeProblem(HttpServletResponse response, HttpStatus status, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(OpenApiConfig.PROBLEM_JSON);
        response.getWriter().write("{\"title\":\"%s\",\"status\":%d,\"detail\":\"%s\"}"
                .formatted(status.getReasonPhrase(), status.value(), detail));
    }
}
