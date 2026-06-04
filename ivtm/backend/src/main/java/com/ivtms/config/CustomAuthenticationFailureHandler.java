package com.ivtms.config;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationFailureHandler extends SimpleUrlAuthenticationFailureHandler {

    public CustomAuthenticationFailureHandler() {
        super("/login?error=true");
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) throws IOException, ServletException {
        
        String acceptHeader = request.getHeader("Accept");
        if (acceptHeader != null && acceptHeader.contains("application/json")) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            
            String errorCode = "LOGIN_FAILED";
            String message = "Invalid login credentials.";

            if (exception instanceof BadCredentialsException) {
                errorCode = "INVALID_PASSWORD";
                message = "Incorrect password. Please try again.";
            } else if (exception instanceof UsernameNotFoundException || exception.getCause() instanceof UsernameNotFoundException) {
                errorCode = "USER_NOT_FOUND";
                message = "Account not found with provided identifier.";
            } else {
                message = exception.getMessage();
            }

            String jsonResponse = String.format("{\"success\": false, \"message\": \"%s\", \"errorCode\": \"%s\"}", message, errorCode);
            response.getWriter().write(jsonResponse);
        } else {
            super.onAuthenticationFailure(request, response, exception);
        }
    }
}
