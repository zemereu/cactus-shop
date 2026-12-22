package com.cactusshop.backend.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

// Vizitatorii primesc o pagină 404; API-ul păstrează răspunsurile lui.
public final class NotFoundPage {

    public static final String CONTENT_TYPE = "text/html;charset=UTF-8";
    public static final ClassPathResource PAGE = new ClassPathResource("static/404.html");

    private NotFoundPage() {}

    public static boolean isPageRequest(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return "GET".equals(request.getMethod())
                && !request.getRequestURI().startsWith("/api/")
                && accept != null && accept.contains("text/html");
    }

    public static void write(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType(CONTENT_TYPE);
        try (var page = PAGE.getInputStream()) {
            page.transferTo(response.getOutputStream());
        }
    }
}
