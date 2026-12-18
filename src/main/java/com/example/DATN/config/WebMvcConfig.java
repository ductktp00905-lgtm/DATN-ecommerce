package com.example.DATN.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Autowired(required = false)
    private VnPayAbandonedOrderInterceptor vnPayAbandonedOrderInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        if (vnPayAbandonedOrderInterceptor != null) {
            registry.addInterceptor(vnPayAbandonedOrderInterceptor)
                    .addPathPatterns("/**")
                    .excludePathPatterns(
                            "/payment/**",
                            "/orders/checkout",
                            "/orders/checkout/**",
                            "/orders/confirm/**",
                            "/orders/address/**",
                            "/support/**",
                            "/admin/support/poll",
                            "/admin/support/*/reply-ajax",
                            "/admin/orders/live-signature",
                            "/admin/reviews/live-signature",
                            "/admin/live-notifications",
                            "/api/customer/live-notifications",
                            "/orders/live-signature",
                            "/reviews/live-signature",
                            "/products/live-signature",
                            "/cart/add-ajax",
                            "/orders/lookup-customer",
                            "/orders/voucher/check",
                            "/css/**",
                            "/js/**",
                            "/images/**",
                            "/assets/**",
                            "/uploads/**",
                            "/error",
                            "/error/**",
                            "/favicon.ico"
                    );
        }
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadDir = Paths.get("uploads");
        String uploadPath = uploadDir.toFile().getAbsolutePath();

        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:///" + uploadPath.replace("\\", "/") + "/", "classpath:/static/uploads/");
    }

    /**
     * Tomcat 11 (Spring Boot 4.1) mặc định giới hạn số lượng part của form multipart rất thấp (FileCountLimitExceededException 413).
     * Form quản trị sản phẩm với nhiều biến thể (8 trường/biến thể × 10+ biến thể) dễ vượt ngưỡng mặc định này.
     */
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> tomcatMultipartLimitCustomizer() {
        return factory -> factory.addConnectorCustomizers(connector -> {
            connector.setMaxPartCount(1000);
            connector.setMaxParameterCount(2000);
        });
    }
}
