package ru.practicum.shareit.exception;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

@RestControllerAdvice
public class RequestErrorHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidBodyFields(MethodArgumentNotValidException error) {
        FieldError field = error.getBindingResult().getFieldError();
        if (field == null) {
            return Map.of("error", "Invalid request body");
        }
        String message = field.getDefaultMessage();
        return Map.of("error", field.getField() + " " + message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidConstraint(ConstraintViolationException error) {
        return Map.of("error", error.getMessage());
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Map<String, String>> invalidMethodArguments(HandlerMethodValidationException error) {
        String message = "Invalid request parameters";
        for (var result : error.getParameterValidationResults()) {
            if (!result.getResolvableErrors().isEmpty()) {
                message = result.getMethodParameter().getParameterName() + " "
                        + result.getResolvableErrors().getFirst().getDefaultMessage();
                break;
            }
        }
        return ResponseEntity.status(error.getStatusCode()).body(Map.of("error", message));
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> missingHeader(MissingRequestHeaderException error) {
        return Map.of("error", "Missing required header " + error.getHeaderName());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> missingParameter(MissingServletRequestParameterException error) {
        return Map.of("error", "Missing required parameter " + error.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidParameter(MethodArgumentTypeMismatchException error) {
        return Map.of("error", "Invalid format for " + error.getName());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidBody() {
        return Map.of("error", "Invalid or missing request body");
    }

    @ExceptionHandler(RestClientResponseException.class)
    public ResponseEntity<byte[]> serverResponseError(RestClientResponseException error) {
        ResponseEntity.BodyBuilder response = ResponseEntity.status(error.getStatusCode());
        HttpHeaders headers = error.getResponseHeaders();
        if (headers != null && headers.getContentType() != null) {
            response.contentType(headers.getContentType());
        }
        return response.body(error.getResponseBodyAsByteArray());
    }

    @ExceptionHandler(RestClientException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public Map<String, String> serverCommunicationError() {
        return Map.of("error", "Invalid response from ShareIt Server");
    }
}
