package com.example.DATN.config;

import com.example.DATN.security.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import jakarta.servlet.DispatcherType;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.web.SecurityFilterChain;
import com.example.DATN.repository.UserRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.http.SessionCreationPolicy;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private UserRepository userRepository;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.ignoringRequestMatchers("/api/i18n/translate"))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.ALWAYS))
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .addFilterBefore(new ActiveUserFilter(userRepository), AuthorizationFilter.class)
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                .requestMatchers("/error", "/error/**").permitAll()
                .requestMatchers("/", "/home", "/products/**", "/warranty", "/warranty/**", "/installation", "/installation/**", "/trade-in", "/trade-in/**", "/api/restock-alerts/**", "/api/live-sync/**", "/api/theme/**", "/api/i18n/**", "/loyalty", "/info/**", "/auth/**", "/support/**", "/api/customer/live-notifications", "/css/**", "/js/**", "/images/**", "/assets/**", "/uploads/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/reviews", "/reviews/live-signature").permitAll()
                .requestMatchers(
                        "/admin/users/**",
                        "/admin/system/**",
                        "/admin/store-settings/**",
                        "/admin/themes/**",
                        "/admin/revenue/**",
                        "/admin/agent-center/**",
                        "/admin/flash-sales/**",
                        "/admin/loyalty/**",
                        "/admin/orders/distribute",
                        "/admin/orders/auto-dispatch-config",
                        "/admin/orders/rebalance-now",
                        "/admin/orders/auto-agent-config",
                        "/admin/orders/agent-process-now",
                        "/admin/orders/*/assign",
                        "/admin/products/new",
                        "/admin/products/edit/**",
                        "/admin/products/delete/**",
                        "/admin/products/restore/**",
                        "/admin/products/*/images/**",
                        "/admin/categories/new",
                        "/admin/categories/edit/**",
                        "/admin/categories/delete/**",
                        "/admin/vouchers/new",
                        "/admin/vouchers/edit/**",
                        "/admin/vouchers/toggle/**",
                        "/admin/inventory/restock",
                        "/admin/inventory/export",
                        "/admin/attendance/admin-adjust/**",
                        "/admin/attendance/export-csv"
                ).hasRole("ADMIN")
                .requestMatchers("/admin/**").hasAnyRole("ADMIN", "STAFF")
                .requestMatchers("/cart/**", "/orders/**").hasAnyRole("CUSTOMER", "ADMIN", "STAFF")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/auth/login")
                // Chặn tuyệt đối đăng nhập mật khẩu trực tiếp qua POST /auth/login bỏ qua OTP
                .loginProcessingUrl("/auth/_disabled_direct_password_login")
                .defaultSuccessUrl("/home", true)
                .failureHandler((req, res, ex) -> res.sendRedirect(req.getContextPath()
                        + (ex instanceof LockedException ? "/auth/login?locked" : "/auth/login?error")))
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/auth/logout")
                .logoutSuccessUrl("/home")
                .permitAll()
            )
            .exceptionHandling(ex -> ex
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                    boolean isStaffOrAdmin = auth != null && auth.getAuthorities().stream()
                            .anyMatch(a -> "ROLE_STAFF".equals(a.getAuthority()) || "ROLE_ADMIN".equals(a.getAuthority()));
                    String uri = request.getRequestURI();
                    if (isStaffOrAdmin && uri != null && uri.startsWith(request.getContextPath() + "/admin")) {
                        String encodedUri = URLEncoder.encode(uri, StandardCharsets.UTF_8);
                        response.sendRedirect(request.getContextPath() + "/admin/access-denied?from=" + encodedUri);
                    } else {
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Bạn không có quyền truy cập chức năng này.");
                    }
                })
            );

        return http.build();
    }
}