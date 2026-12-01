package ru.practicum.shareit.client;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import ru.practicum.shareit.booking.BookingClient;
import ru.practicum.shareit.item.ItemClient;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.request.ItemRequestClient;
import ru.practicum.shareit.request.dto.ItemRequestCreateDto;
import ru.practicum.shareit.user.UserClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class RestClientTests {
    private static final String HOST = "http://shareit.test";
    private static final String HEADER = "X-Sharer-User-Id";
    private RestTemplate rest;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        rest = template(HOST);
        server = MockRestServiceServer.bindTo(rest).build();
    }

    private RestTemplate template(String serverUrl) {
        return new ClientConfiguration().shareItRestTemplate(new RestTemplateBuilder(), serverUrl);
    }

    @Test
    void searchEncodesEachVariableOnce() {
        server.expect(requestTo(HOST + "/items/search?text=%D1%8F%20%2B%26%25"))
                .andExpect(method(HttpMethod.GET)).andExpect(headerDoesNotExist(HEADER))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));
        ResponseEntity<Object> result = new ItemClient(rest).search("я +&%");
        assertThat(result.getBody()).isEqualTo("[]".getBytes(StandardCharsets.UTF_8));
        server.verify();
    }

    @Test
    void postCarriesItemRequestAndOwner() {
        String body = "{\"description\":\"Saw\"}";
        server.expect(requestTo(HOST + "/requests")).andExpect(method(HttpMethod.POST))
                .andExpect(header(HEADER, "5")).andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json(body))
                .andRespond(withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON).body(body));
        ResponseEntity<Object> result = new ItemRequestClient(rest).create(5, new ItemRequestCreateDto("Saw"));
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(result.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(result.getHeaders().containsKey(HttpHeaders.CONTENT_LENGTH)).isFalse();
        server.verify();
    }

    @Test
    void patchOmitsAbsentFields() {
        server.expect(requestTo(HOST + "/items/42")).andExpect(method(HttpMethod.PATCH))
                .andExpect(header(HEADER, "5")).andExpect(content().string("{\"name\":\"Saw\"}"))
                .andRespond(withSuccess());
        new ItemClient(rest).update(5, 42, new ItemDto(null, "Saw", null, null, null));
        server.verify();
    }

    @Test
    void approvalUsesBooleanQueryAndOwner() {
        server.expect(requestTo(HOST + "/bookings/42?approved=false")).andExpect(method(HttpMethod.PATCH))
                .andExpect(header(HEADER, "5")).andExpect(content().string("")).andRespond(withSuccess());
        new BookingClient(rest).approve(5, 42, false);
        server.verify();
    }

    @Test
    void passesOffsetAndSizeForBothBookingLists() {
        server.expect(requestTo(HOST + "/bookings?state=FUTURE&from=3&size=2"))
                .andExpect(method(HttpMethod.GET)).andExpect(header(HEADER, "7")).andRespond(withSuccess());
        server.expect(requestTo(HOST + "/bookings/owner?state=WAITING&from=1&size=3"))
                .andExpect(method(HttpMethod.GET)).andExpect(header(HEADER, "5")).andRespond(withSuccess());

        BookingClient client = new BookingClient(rest);
        client.getAllByBooker(7, "FUTURE", 3, 2);
        client.getAllByOwner(5, "WAITING", 1, 3);
        server.verify();
    }

    @Test
    void deletePreservesEmptyResponse() {
        server.expect(requestTo(HOST + "/users/42")).andExpect(method(HttpMethod.DELETE))
                .andExpect(headerDoesNotExist(HEADER)).andRespond(withNoContent());
        ResponseEntity<Object> result = new UserClient(rest).delete(42);
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(result.hasBody()).isFalse();
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 403, 404, 409, 500})
    void preservesServerError(int status) {
        String body = "{\"error\":\"Ошибка\"}";
        server.expect(requestTo(HOST + "/users/42"))
                .andRespond(withStatus(HttpStatus.valueOf(status)).contentType(MediaType.APPLICATION_JSON)
                        .body(body.getBytes(StandardCharsets.UTF_8)));
        ResponseEntity<Object> result = new UserClient(rest).getById(42);
        assertThat(result.getStatusCode().value()).isEqualTo(status);
        assertThat(result.getBody()).isEqualTo(body.getBytes(StandardCharsets.UTF_8));
        assertThat(result.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        server.verify();
    }

    @Test
    void transportFailureReturns503() {
        server.expect(requestTo(HOST + "/users")).andRespond(withException(new IOException("Connection refused")));
        ResponseEntity<Object> result = new UserClient(rest).getAll();
        assertThat(result.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(result.getBody()).isEqualTo(java.util.Map.of("error", "ShareIt Server is unavailable"));
        server.verify();
    }

    @Test
    void apacheClientSendsPatchOverHttp() throws IOException {
        HttpServer receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        receiver.createContext("/bookings/42", exchange -> {
            boolean matches = "PATCH".equals(exchange.getRequestMethod())
                    && "approved=true".equals(exchange.getRequestURI().getRawQuery())
                    && "5".equals(exchange.getRequestHeaders().getFirst(HEADER));
            exchange.sendResponseHeaders(matches ? 204 : 400, -1);
            exchange.close();
        });
        receiver.start();
        try {
            RestTemplate network = template("http://127.0.0.1:" + receiver.getAddress().getPort());
            assertThat(new BookingClient(network).approve(5, 42, true).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        } finally {
            receiver.stop(0);
        }
    }
}
