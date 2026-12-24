package com.example.relicv2.configuration;

import com.example.relicv2.security.JwtAuthenticationFilter;
import com.example.relicv2.security.JwtAccessDeniedHandler;
import com.example.relicv2.security.JwtAuthenticationPoint;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity(prePostEnabled = true)
@SecurityScheme(
        name = "Bearer Authentication",
        type = SecuritySchemeType.HTTP,
        bearerFormat = "JWT",
        scheme = "bearer"
)
public class  SecurityConfig {
    private UserDetailsService userDetailsService;
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    private JwtAuthenticationPoint jwtAuthenticationPoint;
    private JwtAccessDeniedHandler jwtAccessDeniedHandler;

    public SecurityConfig(UserDetailsService userDetailsService, JwtAuthenticationFilter jwtAuthenticationFilter, JwtAuthenticationPoint jwtAuthenticationPoint, JwtAccessDeniedHandler jwtAccessDeniedHandler) {
        this.userDetailsService = userDetailsService;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.jwtAuthenticationPoint = jwtAuthenticationPoint;
        this.jwtAccessDeniedHandler = jwtAccessDeniedHandler;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception{
        return configuration.getAuthenticationManager();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                // Uses the @CrossOrigin settings on the controllers, so browser preflight requests get through.
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(authorize->
                        authorize
                                // Signed-in users: their own analytics, which share the admin prefix
                                .requestMatchers(HttpMethod.GET,
                                        "/api/v1/admin/analytics/user-orders",
                                        "/api/v1/admin/analytics/user-top-selling-products").authenticated()

                                // Admins only
                                .requestMatchers(
                                        "/api/v1/admin/**",
                                        "/api/v1/audit/**",
                                        "/api/v1/auctions/admin/**",
                                        "/api/v1/bid/admin/**",
                                        "/api/v1/categories/admin/**",
                                        "/api/v1/notifications/admin/**",
                                        "/api/v1/notifications/send",
                                        "/api/v1/notifications/send-admin",
                                        "/api/v1/orders/all",
                                        "/api/v1/orders/total",
                                        "/api/v1/orders/mark-payment-received/*",
                                        "/api/v1/orders/mark-vendor-payment-sent/*",
                                        "/api/v1/suspensions/all",
                                        "/api/v1/transactions/all",
                                        "/api/v1/transactions/disbursement").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST,
                                        "/api/v1/auctions/username/create",
                                        "/api/v1/categories",
                                        "/api/v1/orders").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.PUT, "/api/v1/auctions/**").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.PATCH, "/api/v1/categories/*").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.DELETE,
                                        "/api/v1/categories/*",
                                        "/api/v1/transactions/*").hasRole("ADMIN")

                                // Public
                                .requestMatchers(HttpMethod.POST,
                                        "/api/v1/auth/register/*",
                                        "/api/v1/auth/login",
                                        "/api/v1/auth/verify-email",
                                        "/api/v1/auth/resend-otp").permitAll()
                                .requestMatchers(HttpMethod.GET,
                                        "/api/v1/auctions/all",
                                        "/api/v1/auctions/{id:\\d+}",
                                        "/api/v1/categories",
                                        "/api/v1/categories/top-five-active",
                                        "/api/v1/bid/list/*",
                                        "/api/v1/bid/winning-bid/*",
                                        "/api/v1/reviews/**").permitAll()
                                .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()

                                // Everything else needs a signed-in user
                                .anyRequest().authenticated()
                ).exceptionHandling(exception ->exception
                        .authenticationEntryPoint(jwtAuthenticationPoint)
                        .accessDeniedHandler(jwtAccessDeniedHandler)
                ).sessionManagement(session->session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                );
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    private static PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }
}
