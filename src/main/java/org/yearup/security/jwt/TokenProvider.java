package org.yearup.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.util.StringUtils;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.stream.Collectors;

@Component
public class TokenProvider implements InitializingBean
{

    private static final String AUTHORITIES_KEY = "auth";

    private final String secret;
    private final long tokenTimeout;

    private SecretKey key;
    private JwtParser parser;


    public TokenProvider(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.token-timeout-seconds}") long tokenTimeoutSeconds)
    {
        this.secret = secret;
        if (tokenTimeoutSeconds <= 0)
        {
            throw new IllegalArgumentException("JWT lifetime must be positive");
        }
        this.tokenTimeout = Math.multiplyExact(tokenTimeoutSeconds, 1000);
    }

    @Override
    public void afterPropertiesSet()
    {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        if (keyBytes.length < 64)
        {
            throw new IllegalArgumentException("JWT_SECRET must encode at least 64 bytes for HS512");
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.parser = Jwts.parser()
                .verifyWith(key)
                .sig().clear().add(Jwts.SIG.HS512).and()
                .zip().clear().and()
                .build();
    }

    public String createToken(Authentication authentication)
    {
        String authorities = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.joining(","));

        long now = (new Date()).getTime();
        Date expirationDate = new Date(now + this.tokenTimeout);

        return Jwts.builder()
                .subject(authentication.getName())
                .claim(AUTHORITIES_KEY, authorities)
                .signWith(key, Jwts.SIG.HS512)
                .expiration(expirationDate)
                .compact();
    }

    public Authentication getAuthentication(String token)
    {
        // The API issues only compact signed tokens. Reject encrypted or oversized inputs up front.
        if (token.length() > 8192 || token.chars().filter(character -> character == '.').count() != 2)
        {
            throw new IllegalArgumentException("Invalid bearer token format");
        }
        Claims claims = parser.parseSignedClaims(token).getPayload();
        String roles = claims.get(AUTHORITIES_KEY, String.class);
        if (claims.getExpiration() == null || !StringUtils.hasText(claims.getSubject())
                || !StringUtils.hasText(roles))
        {
            throw new IllegalArgumentException("Incomplete bearer token");
        }

        Collection<? extends GrantedAuthority> authorities =
                Arrays.stream(roles.split(","))
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());

        User principal = new User(claims.getSubject(), "", authorities);

        return new UsernamePasswordAuthenticationToken(principal, null, authorities);
    }
}
