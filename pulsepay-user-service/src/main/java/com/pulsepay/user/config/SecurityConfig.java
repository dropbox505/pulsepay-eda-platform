package com.pulsepay.user.config;

import com.pulsepay.user.constants.ApiErrorCodes;
import com.pulsepay.user.constants.ApiMessages;
import com.pulsepay.user.constants.UserApiPaths;
import com.pulsepay.user.filter.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security configuration defining stateless JWT-based authentication and authorisation for the User Service.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final UserDetailsService userDetailsService;
    private final PasswordEncoder passwordEncoder;

    private static final String[] PUBLIC_PATHS = {
            UserApiPaths.BASE + UserApiPaths.REGISTER,
            UserApiPaths.BASE + UserApiPaths.LOGIN,
            UserApiPaths.BASE + UserApiPaths.VERIFY_OTP,
            UserApiPaths.BASE + UserApiPaths.SEND_OTP,
            UserApiPaths.BASE + UserApiPaths.SEND_EMAIL_OTP,
            UserApiPaths.BASE + UserApiPaths.RESEND_EMAIL_OTP,
            UserApiPaths.BASE + UserApiPaths.VERIFY_EMAIL_OTP,
            UserApiPaths.BASE + UserApiPaths.FORGOT_PASSWORD,
            UserApiPaths.BASE + UserApiPaths.RESET_PASSWORD,
            UserApiPaths.BASE + UserApiPaths.REFRESH_TOKEN,
            UserApiPaths.ACTUATOR_HEALTH,
            UserApiPaths.ACTUATOR_INFO,
            UserApiPaths.OPENAPI_DOCS,
            UserApiPaths.SWAGGER_UI,
            UserApiPaths.SWAGGER_UI_HTML
    };

    private static final String UNAUTHENTICATED_RESPONSE = "{\"success\":false,\"message\":\""
            + ApiMessages.AUTHENTICATION_REQUIRED + "\",\"errorCode\":\"" + ApiErrorCodes.UNAUTHENTICATED + "\"}";
    private static final String FORBIDDEN_RESPONSE = "{\"success\":false,\"message\":\""
            + ApiMessages.ACCESS_DENIED + "\",\"errorCode\":\"" + ApiErrorCodes.FORBIDDEN + "\"}";

    /** Configures the security filter chain with stateless session management, public paths, and JWT filter. */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, UserApiPaths.ALL_PATHS).permitAll()
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .anyRequest().authenticated()
                )
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> {
                            res.setStatus(HttpStatus.UNAUTHORIZED.value());
                            res.setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write(UNAUTHENTICATED_RESPONSE);
                        })
                        .accessDeniedHandler((req, res, e) -> {
                            res.setStatus(HttpStatus.FORBIDDEN.value());
                            res.setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write(FORBIDDEN_RESPONSE);
                        })
                )
                .build();
    }

    /** Creates a DAO-based authentication provider wired with the user details service and password encoder. */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return provider;
    }

    /** Exposes the Spring Security AuthenticationManager as a bean for use in authentication flows. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

}
