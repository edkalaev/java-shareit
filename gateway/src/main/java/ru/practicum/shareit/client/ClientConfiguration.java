package ru.practicum.shareit.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.NoOpResponseErrorHandler;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;

import java.time.Duration;

@Configuration
public class ClientConfiguration {

    @Bean
    RestTemplate shareItRestTemplate(RestTemplateBuilder builder,
                                     @Value("${shareit-server.url}") String serverUrl) {
        return builder.uriTemplateHandler(new DefaultUriBuilderFactory(serverUrl))
                .errorHandler(new NoOpResponseErrorHandler())
                .connectTimeout(Duration.ofSeconds(3))
                .readTimeout(Duration.ofSeconds(10))
                .requestFactory(HttpComponentsClientHttpRequestFactory.class)
                .build();
    }
}
