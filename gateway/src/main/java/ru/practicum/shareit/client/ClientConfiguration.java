package ru.practicum.shareit.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

@Configuration
public class ClientConfiguration {

    @Bean
    RestTemplate shareItRestTemplate(RestTemplateBuilder builder,
                                     @Value("${shareit-server.url}") String serverUrl) {
        return builder.rootUri(serverUrl)
                .requestFactory(HttpComponentsClientHttpRequestFactory.class)
                .build();
    }
}
