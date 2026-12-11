package com.healthcare.healthcare_system.config;

import com.healthcare.healthcare_system.filter.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${app.security.enabled:true}")
    private boolean securityEnabled;

    @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000}")
    private String[] allowedOrigins;

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            // Development-only override: when app.security.enabled=false (e.g. dev profile)
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        } else {
            http.authorizeHttpRequests(auth -> auth
                // 1. Public Authentication Endpoints
                .requestMatchers("/auth/**").permitAll()

                // 2. Public Read Endpoints (GET doctors, hospitals, specializations)
                .requestMatchers(HttpMethod.GET, "/doctor/user/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/doctor", "/doctor/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/hospital", "/hospital/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/specialization", "/specialization/**").permitAll()

                // 3. Public Health & Swagger/OpenAPI Documentation
                .requestMatchers("/health", "/actuator/health").permitAll()
                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-resources/**").permitAll()

                // 4. Admin Only: Doctor CRUD/approval/activation, patient list, hospital/specialization CRUD, debug endpoints
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/debug/**", "/test").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/doctor").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/doctor/*/approve", "/doctor/*/reject", "/doctor/*/activate", "/doctor/*/deactivate").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/patient").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/hospital/**", "/specialization/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/hospital/**", "/specialization/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/hospital/**", "/specialization/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.GET, "/appointment").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/appointment/*/status").hasRole("ADMIN")

                // 5. Doctor Role: Profile edit, availability, slot management, clinical actions
                .requestMatchers(HttpMethod.PUT, "/doctor/*").hasAnyRole("DOCTOR", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/slot", "/slot/batch", "/slot/availability/**", "/slot/blocked-dates/**").hasAnyRole("DOCTOR", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/slot/**").hasAnyRole("DOCTOR", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/slot/**").hasAnyRole("DOCTOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/slot/availability/**", "/slot/blocked-dates/**").hasAnyRole("DOCTOR", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/appointment/doctor/**").hasAnyRole("DOCTOR", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/appointment/*/complete", "/appointment/*/summary", "/appointment/*/meeting").hasAnyRole("DOCTOR", "ADMIN")

                // 6. Patient Role: Booking, slot reservation, reviews
                .requestMatchers(HttpMethod.POST, "/appointment/book").hasAnyRole("PATIENT", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/slot/*/reserve", "/slot/*/release").hasAnyRole("PATIENT", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/review/add").hasAnyRole("PATIENT", "ADMIN")

                // 7. Admin/Doctor only manual notification dispatch
                .requestMatchers(HttpMethod.POST, "/integration/notify").hasAnyRole("DOCTOR", "ADMIN")

                // 8. All other endpoints require a valid authenticated JWT
                .anyRequest().authenticated()
            );
        }

        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> origins = allowedOrigins != null && allowedOrigins.length > 0
                ? Arrays.asList(allowedOrigins)
                : List.of("http://localhost:5173", "http://localhost:3000");
        configuration.setAllowedOrigins(origins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
