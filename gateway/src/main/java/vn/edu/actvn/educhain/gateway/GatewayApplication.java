package vn.edu.actvn.educhain.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * API Gateway - diem vao duy nhat cua he thong (muc 2.3.4).
 * - Dinh tuyen /api/** toi tung service (cau hinh trong application.yml);
 * - Khong co route nao toi /internal/** nen cac endpoint noi bo khong the goi tu ben ngoai;
 * - Gioi han tan suat trang xac minh cong khai theo dia chi IP (UC16, UC17).
 * Viec kiem tra JWT duoc thuc hien lai o tung service (resource server).
 */
@SpringBootApplication
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }

    /** Khoa gioi han tan suat = IP client (uu tien X-Forwarded-For khi di qua reverse proxy). */
    @Bean
    public KeyResolver clientIpKeyResolver() {
        return exchange -> {
            String fwd = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
            if (fwd != null && !fwd.isBlank()) return Mono.just(fwd.split(",")[0].trim());
            return Mono.just(Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                    .map(InetSocketAddress::getAddress).map(a -> a.getHostAddress()).orElse("unknown"));
        };
    }
}
