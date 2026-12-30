package com.bookstore.filter;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Writes X-Response-Time-Ms right before JSON serialization commits the HTTP response.
 */
@RestControllerAdvice
public class ResponseTimeAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body,
                                  MethodParameter returnType,
                                  MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request,
                                  ServerHttpResponse response) {
        if (request instanceof ServletServerHttpRequest servletReq) {
            HttpServletRequest rawReq = servletReq.getServletRequest();
            Object attr = rawReq.getAttribute(RateLimitAndTimingFilter.REQ_START_NS_ATTR);
            long startNs = attr instanceof Long l ? l : System.nanoTime();
            long elapsedMs = Math.max(0L, (System.nanoTime() - startNs) / 1_000_000L);
            response.getHeaders().set("X-Response-Time-Ms", String.valueOf(elapsedMs));
        }
        return body;
    }
}
