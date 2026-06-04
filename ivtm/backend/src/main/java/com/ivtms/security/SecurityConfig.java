package com.ivtms.security;

import com.ivtms.config.CustomAuthenticationSuccessHandler;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import com.ivtms.config.CustomAuthenticationFailureHandler;

import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.core.GrantedAuthority;
import java.util.Collection;

import java.util.Arrays;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private CustomAuthenticationFailureHandler failureHandler;

    @Autowired
    private CustomAuthenticationSuccessHandler successHandler;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private LoginSelectedRoleCaptureFilter loginSelectedRoleCaptureFilter;

    @Autowired
    private IvTmsAuthenticationDetailsSource ivTmsAuthenticationDetailsSource;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        authProvider.setHideUserNotFoundExceptions(false); // Throws distinct exception instead of generic BadCredentialsException
        return authProvider;
    }



    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf
                .ignoringRequestMatchers("/api/**")
                .ignoringRequestMatchers("/h2-console/**")
                .ignoringRequestMatchers("/login")
            )
            .headers(h -> h.frameOptions(f -> f.sameOrigin()))
            .addFilterBefore(loginSelectedRoleCaptureFilter, UsernamePasswordAuthenticationFilter.class)
            .authorizeHttpRequests(auth -> auth
                // Public routes - no login needed
                .requestMatchers(
                    "/", "/home", "/services", "/about", "/contact",
                    "/vehicle-registration", "/insurance-tracking", "/puc-eco-status", "/road-tax",
                    "/login", "/register", "/logout",
                    "/css/**", "/js/**", "/images/**",
                    "/webjars/**", "/static/**", "/h2-console/**",
                    "/api/applications/files/**", "/documents/*/preview"
                ).permitAll()
                
                // RTO Dashboard - allow RTO Officer, RTO, and Admin
                .requestMatchers("/dashboard/rto", "/dashboard/rto/**")
                    .hasAnyRole("RTO_OFFICER", "RTO", "ADMIN", "SUPER_ADMIN")
                
                // Citizen Dashboard
                .requestMatchers("/citizen/**", "/dashboard/citizen", "/dashboard/citizen/**", "/dashboard/user", "/dashboard/user/**")
                    .hasAnyRole("CITIZEN", "ADMIN", "SUPER_ADMIN")
                
                // Inspector Dashboard
                .requestMatchers("/dashboard/inspector", "/dashboard/inspector/**")
                    .hasAnyRole("PUC_INSPECTOR", "INSPECTOR", "ADMIN", "SUPER_ADMIN")
                
                // Management routes
                .requestMatchers("/management/**")
                    .hasAnyRole("ADMIN", "SUPER_ADMIN", "RTO_OFFICER", "RTO")
                
                // Application and document routes
                .requestMatchers(
                    "/applications/*/approve",
                    "/applications/*/reject"
                ).hasAnyRole("RTO_OFFICER", "RTO", "ADMIN", "SUPER_ADMIN")
                
                .requestMatchers(
                    "/applications/**",
                    "/documents/**",
                    "/insurance-verification/**",
                    "/puc-verification/**",
                    "/compliance/**",
                    "/fraud-claims/**",
                    "/aqi-monitoring/**",
                    "/fleet-registry/**",
                    "/reports/**",
                    "/user-management/**",
                    "/audit-logs/**",
                    "/system/**",
                    "/notifications/**",
                    "/search/**",
                    "/inspector/**"
                ).hasAnyRole("ADMIN", "SUPER_ADMIN", "RTO_OFFICER", "RTO",
                             "PUC_INSPECTOR", "INSPECTOR", "AUDITOR")
                
                // All other routes require authentication
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .authenticationDetailsSource(ivTmsAuthenticationDetailsSource)
                .successHandler(successHandler)
                .failureHandler(failureHandler)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID", "remember-me")
                .permitAll()
            )
            .rememberMe(remember -> remember
                .key("ivtms-remember-me-key")
                .tokenValiditySeconds(86400)
            )
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/access-denied")
            );
        return http.build();
    }


    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.asList(
                "http://localhost:3000",
                "http://127.0.0.1:3000",
                "http://localhost:5500",
                "http://127.0.0.1:5500",
                "http://localhost:8080",
                "http://localhost:8081",
                "http://127.0.0.1:8081"
        ));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
