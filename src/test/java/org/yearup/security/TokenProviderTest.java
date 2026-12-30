package org.yearup.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.yearup.security.jwt.TokenProvider;

import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenProviderTest
{
    @Test
    void signedTokenRetainsPrincipalAndRoleWithoutKeepingTheTokenAsCredentials()
    {
        var key = Jwts.SIG.HS512.key().build();
        var provider = provider(key.getEncoded());
        var original = new UsernamePasswordAuthenticationToken("shopper", null,
                List.of(new SimpleGrantedAuthority("ROLE_USER")));

        var authenticated = provider.getAuthentication(provider.createToken(original));

        assertThat(authenticated.getName()).isEqualTo("shopper");
        assertThat(authenticated.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
        assertThat(authenticated.getCredentials()).isNull();
    }

    @Test
    void expiredTokenIsRejected()
    {
        byte[] key = Jwts.SIG.HS512.key().build().getEncoded();
        String token = Jwts.builder().subject("shopper").claim("auth", "ROLE_USER")
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(key), Jwts.SIG.HS512).compact();

        assertThatThrownBy(() -> provider(key).getAuthentication(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void compressedTokensAreOutsideTheSupportedTokenFormat()
    {
        var key = Jwts.SIG.HS512.key().build();
        String token = Jwts.builder().subject("shopper").claim("auth", "ROLE_USER")
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .compressWith(Jwts.ZIP.DEF).signWith(key, Jwts.SIG.HS512).compact();

        assertThatThrownBy(() -> provider(key.getEncoded()).getAuthentication(token)).isInstanceOf(JwtException.class);
    }

    private TokenProvider provider(byte[] key)
    {
        TokenProvider provider = new TokenProvider(Base64.getEncoder().encodeToString(key), 300);
        provider.afterPropertiesSet();
        return provider;
    }
}
