// package com.mart_clone.cart_service.util;

// import io.jsonwebtoken.Claims;
// import io.jsonwebtoken.Jwts;
// import io.jsonwebtoken.SignatureException;
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.stereotype.Component;
// import io.jsonwebtoken.security.Keys;
// import java.nio.charset.StandardCharsets;
// import java.security.Key;

// @Component
// public class JwtUtil {

//     @Value("${jwt.secret}")
//     private String secretKey;  // Shared secret from auth service

//     // Validate token
//     public boolean validateToken(String token) {
//         try {
//             System.out.println("this is user" + secretKey);
//             Key key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
//             Jwts.parser()
//                 .setSigningKey(key)
//                 .build()
//                 .parseClaimsJws(token);
//             return true;
//         } catch (Exception e) {
//             // Print full stack trace to see exact reason
//             e.printStackTrace();
//             return false;
//         }
//     }

//     // Extract userId claim
//     public Integer getUserId(String token) {
//         Key key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));

//         Claims claims = Jwts.parser()
//             .setSigningKey(key)
//             .build()
//             .parseClaimsJws(token)
//             .getBody();
//         return claims.get("userId", Integer.class);
//     }
// }
