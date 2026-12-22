package minhtc.vn.supermarketposbackend.util;

import lombok.experimental.UtilityClass;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.security.Principal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@UtilityClass
public class SecurityContextUtils {
    public Authentication getAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    public Jwt getJwt() {
        Authentication auth = getAuthentication();
        if (auth == null || auth.getPrincipal() == null)
            return null;
        if (auth instanceof JwtAuthenticationToken jwtAuthToken)
            return (Jwt) jwtAuthToken.getPrincipal();
        return null;
    }

    public void setAuthentication(Authentication authentication) {
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    public List<GrantedAuthority> getAuthorities() {
        Authentication auth = getAuthentication();
        if (auth == null) {
            return Collections.emptyList();
        }
        // Tạo một ArrayList mới để có kiểu trả về cụ thể, không dùng wildcard.
        return auth.getAuthorities().stream().collect(Collectors.toUnmodifiableList());
    }

    public Optional<String> getUsername() {
        return Optional.ofNullable(getAuthentication())
                .map(Authentication::getName);
    }

    public boolean hasAuthority(String authority) {
        if (authority == null || authority.isBlank()) {
            return false;
        }
        return getAuthorities().stream()
                .anyMatch(a -> authority.equals(a.getAuthority()));
    }
}
