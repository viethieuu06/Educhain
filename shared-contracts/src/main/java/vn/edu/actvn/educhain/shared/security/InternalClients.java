package vn.edu.actvn.educhain.shared.security;

import org.springframework.web.client.RestClient;

/** Tao RestClient goi endpoint /internal/** cua service khac, tu dong gan X-Internal-Token. */
public class InternalClients {
    private final RestClient.Builder builder;
    private final String token;

    public InternalClients(RestClient.Builder builder, String token) {
        this.builder = builder;
        this.token = token;
    }

    public RestClient forBaseUrl(String baseUrl) {
        return builder.clone()
                .baseUrl(baseUrl)
                .defaultHeader(InternalTokenFilter.HEADER, token)
                .build();
    }
}
