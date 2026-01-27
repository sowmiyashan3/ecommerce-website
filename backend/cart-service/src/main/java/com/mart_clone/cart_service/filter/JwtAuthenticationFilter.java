// package com.mart_clone.cart_service.filter;

// import com.mart_clone.cart_service.util.JwtUtil;
// import jakarta.servlet.FilterChain;
// import jakarta.servlet.http.HttpServletRequest;
// import jakarta.servlet.http.HttpServletResponse;
// import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
// import org.springframework.security.core.context.SecurityContextHolder;
// import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
// import org.springframework.stereotype.Component;
// import org.springframework.web.filter.OncePerRequestFilter;

// import java.util.List;

// @Component
// public class JwtAuthenticationFilter extends OncePerRequestFilter {

//     private final JwtUtil jwtUtil;

//     public JwtAuthenticationFilter(JwtUtil jwtUtil) {
//         this.jwtUtil = jwtUtil;
//     }

//     @Override
//     protected void doFilterInternal(HttpServletRequest request,
//                                     HttpServletResponse response,
//                                     FilterChain filterChain) throws java.io.IOException, jakarta.servlet.ServletException {

//         String requestPath = request.getRequestURI();
//         String method = request.getMethod();
        
//         System.out.println("=== JWT Filter Debug ===");
//         System.out.println("Path: " + requestPath);
//         System.out.println("Method: " + method);
        
//         // Skip JWT check for preflight requests
//         if ("OPTIONS".equalsIgnoreCase(method)) {
//             System.out.println("Skipping OPTIONS request");
//             filterChain.doFilter(request, response);
//             return;
//         }

//         String authHeader = request.getHeader("Authorization");
//         System.out.println("Authorization header: " + (authHeader != null ? "Present" : "Missing"));
        
//         if (authHeader != null && authHeader.startsWith("Bearer ")) {
//             String token = authHeader.substring(7);
//             System.out.println("Token extracted (first 20 chars): " + token.substring(0, Math.min(20, token.length())));
            
//             try {
//                 if (jwtUtil.validateToken(token)) {
//                     System.out.println("Token validation SUCCESSFUL");
//                     Long userId = jwtUtil.getUserId(token);
//                     System.out.println("User ID from token: " + userId);
                    
//                     UsernamePasswordAuthenticationToken authentication =
//                         new UsernamePasswordAuthenticationToken(
//                             userId, null, List.of()
//                         );
//                     authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
//                     SecurityContextHolder.getContext().setAuthentication(authentication);
//                 } else {
//                     System.out.println("Token validation FAILED");
//                 }
//             } catch (Exception e) {
//                 System.out.println("Token validation ERROR: " + e.getMessage());
//                 e.printStackTrace();
//             }
//         } else {
//             System.out.println("No valid Authorization header found");
//         }

//         System.out.println("=== End JWT Filter Debug ===");
//         filterChain.doFilter(request, response);
//     }
// }