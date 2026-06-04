package com.ivtms.config;

import com.ivtms.entity.User;
import com.ivtms.repository.UserRepository;
import com.ivtms.security.IvTmsWebAuthenticationDetails;
import com.ivtms.security.LoginSelectedRoleCaptureFilter;
import com.ivtms.security.RoleUtils;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class CustomAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    private void handleResponse(HttpServletRequest request, HttpServletResponse response, boolean success, String targetUrl, String errorMessage, String errorCode) throws IOException {
        String acceptHeader = request.getHeader("Accept");
        boolean isAjax = acceptHeader != null && acceptHeader.contains("application/json");

        if (isAjax) {
            response.setContentType("application/json;charset=UTF-8");
            if (success) {
                response.setStatus(HttpServletResponse.SC_OK);
                response.getWriter().write(String.format("{\"success\": true, \"redirectUrl\": \"%s\"}", targetUrl));
            } else {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write(String.format("{\"success\": false, \"message\": \"%s\", \"errorCode\": \"%s\"}", errorMessage, errorCode));
            }
        } else {
            if (success) {
                response.sendRedirect(targetUrl);
            } else {
                response.sendRedirect(targetUrl); // Fallback url handles error params
            }
        }
    }

    private static final Logger logger = LoggerFactory.getLogger(CustomAuthenticationSuccessHandler.class);

    private final SecurityContextLogoutHandler logoutHandler = new SecurityContextLogoutHandler();

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {

        String username = authentication.getName();
        Set<String> authorities = AuthorityUtils.authorityListToSet(authentication.getAuthorities());
        
        logger.info("User '{}' authenticated successfully. Authorities: {}", username, authorities);

        // 1. Capture the selected role from various possible sources
        String selectedRole = request.getParameter("role");
        
        if (selectedRole == null || selectedRole.isBlank()) {
            if (authentication.getDetails() instanceof IvTmsWebAuthenticationDetails d) {
                selectedRole = d.getLoginAsRole();
                if (selectedRole != null) logger.info("Found role in AuthenticationDetails: {}", selectedRole);
            }
        }
        
        if (selectedRole == null || selectedRole.isBlank()) {
            selectedRole = consumeStoredLoginRole(request);
            if (selectedRole != null) logger.info("Found role in Session: {}", selectedRole);
        }

        // 2. Validate the selected role against actual user authorities
        if (selectedRole != null && !selectedRole.isBlank()) {
            String canonicalSelected = RoleUtils.canonicalize(selectedRole);
            String requiredAuth = RoleUtils.toAuthority(canonicalSelected);

            logger.info("Verifying role: Selected='{}', Canonical='{}', RequiredAuth='{}', UserAuths={}", 
                         selectedRole, canonicalSelected, requiredAuth, authorities);

            boolean isAuthorized = authorities.contains(requiredAuth) || 
                                   authorities.contains(canonicalSelected) ||
                                   authorities.stream().anyMatch(a -> a.equalsIgnoreCase(requiredAuth) || a.equalsIgnoreCase(canonicalSelected));

            if (isAuthorized) {
                String target = "/dashboard/" + RoleUtils.toPathSegment(canonicalSelected);
                logger.info("Authorization successful for user '{}'. Redirecting to: {}", username, target);
                handleResponse(request, response, true, target, null, null);
                return;
            } else {
                logger.warn("Authorization failed for user '{}'. Selected role '{}' does not match authorities {}.", 
                            username, selectedRole, authorities);
                logoutHandler.logout(request, response, authentication);
                handleResponse(request, response, false, "/login?roleMismatch=1", "The selected role does not match your account.", "INVALID_ROLE");
                return;
            }
        } else {
            logger.warn("No role selected for user '{}'. Checking for default access.", username);
            if (authorities.contains("ROLE_CITIZEN") || authorities.contains("CITIZEN")) {
                handleResponse(request, response, true, "/dashboard/user", null, null);
            } else {
                logger.error("No selected role and no default citizen role for user '{}'. Denying access.", username);
                logoutHandler.logout(request, response, authentication);
                handleResponse(request, response, false, "/login?error=roleMissing", "Please select a role before signing in.", "ROLE_MISSING");
            }
        }
    }

    private static String consumeStoredLoginRole(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object raw = session.getAttribute(LoginSelectedRoleCaptureFilter.SESSION_KEY);
        session.removeAttribute(LoginSelectedRoleCaptureFilter.SESSION_KEY);
        return raw instanceof String s ? s : null;
    }
}
