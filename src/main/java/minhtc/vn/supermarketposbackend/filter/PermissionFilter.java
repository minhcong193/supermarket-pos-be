package minhtc.vn.supermarketposbackend.filter;


import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import minhtc.vn.supermarketposbackend.dto.response.PermissionDto;
import minhtc.vn.supermarketposbackend.service.EmployeeService;
import minhtc.vn.supermarketposbackend.util.SecurityContextUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class PermissionFilter extends OncePerRequestFilter {
    private final EmployeeService employeeService;

    private final String USERNAME_KEY = "preferred_username";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {

        try {
            log.info("start permission filter");

            // Lấy JWT từ JwtAuthenicationToken (do oauth2ResourceServer().jwt() set)
            Jwt jwt = SecurityContextUtils.getJwt();
            if (jwt == null) {
                filterChain.doFilter(request, response);
                return;
            }
            log.info("jwt: {}", jwt.getTokenValue());

            String username = jwt.getClaimAsString(USERNAME_KEY);
            if (username == null) {
                filterChain.doFilter(request, response);
                return;
            }
            log.info("current username: {}", username);
            List<SimpleGrantedAuthority> permissions = employeeService.getPermissions(username).stream()
                    .map(SimpleGrantedAuthority::new).toList();

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(username, null,
                    permissions);
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextUtils.setAuthentication(authentication);
        } catch (Exception e) {
            // Nếu có lỗi (ví dụ token hết hạn), nhớ xóa context để đảm bảo an toàn
            log.error("Permission filter error", e);
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }
}
