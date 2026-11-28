package ru.practicum.shareit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "shareit-server.url=http://test-server:9090")
class ShareItGatewayTests {

    @Test
    void startsWithHttpClientAndWithoutDataSource(@Autowired ApplicationContext context,
                                                 @Autowired RestTemplate client) {
        assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
        assertThat(client.getRequestFactory()).isInstanceOf(HttpComponentsClientHttpRequestFactory.class);
        assertThat(client.getUriTemplateHandler().expand("/bookings").toString())
                .isEqualTo("http://test-server:9090/bookings");
    }
}
