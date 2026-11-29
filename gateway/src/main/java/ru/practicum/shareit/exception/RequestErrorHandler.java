package ru.practicum.shareit.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

@RestControllerAdvice
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class RequestErrorHandler {
    @ExceptionHandler(MissingRequestHeaderException.class)
    public Map<String, String> missingHeader(MissingRequestHeaderException error) {
        return Map.of("error", "Missing required header " + error.getHeaderName());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Map<String, String> missingParameter(MissingServletRequestParameterException error) {
        return Map.of("error", "Missing required parameter " + error.getParameterName());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Map<String, String> invalidParameter(MethodArgumentTypeMismatchException error) {
        return Map.of("error", "Invalid format for " + error.getName());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Map<String, String> invalidBody() {
        return Map.of("error", "Invalid or missing request body");
    }
}
