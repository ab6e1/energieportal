package de.energieportal.meetings;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Erzeugt Raum-Links mit JWT für Jitsi Meet (Prosody-Modul "token", Shared-Secret-Validierung, HS256).
 * Claims nach lib-jitsi-meet doc/tokens.md: iss = App-ID, aud, sub (Domain/Tenant), room, exp, nbf, context.user.
 * https://github.com/jitsi/lib-jitsi-meet/blob/master/doc/tokens.md
 */
@Component
class JitsiTokens {
    private final ObjectMapper json = new ObjectMapper();
    private final String baseUrl;
    private final String appId;
    private final byte[] secret;
    private final String audience;
    private final String subject;

    JitsiTokens(@Value("${energieportal.jitsi.base-url}") String baseUrl,
                @Value("${energieportal.jitsi.app-id}") String appId,
                @Value("${energieportal.jitsi.app-secret}") String secret,
                @Value("${energieportal.jitsi.audience:jitsi}") String audience,
                @Value("${energieportal.jitsi.subject}") String subject) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("energieportal.jitsi.app-secret muss mindestens 32 Byte lang sein.");
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.appId = appId;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.audience = audience;
        this.subject = subject;
    }

    String joinUrl(String room, String name, String email, String userId, boolean moderator, Instant nbf, Instant exp) {
        return baseUrl + "/" + room + "?jwt=" + token(room, name, email, userId, moderator, nbf, exp);
    }

    String token(String room, String name, String email, String userId, boolean moderator, Instant nbf, Instant exp) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id", userId);
        user.put("name", name);
        user.put("email", email);
        user.put("moderator", moderator ? "true" : "false"); // Strings, vgl. Hinweis in tokens.md
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("iss", appId);
        claims.put("aud", audience);
        claims.put("sub", subject);
        claims.put("room", room);
        claims.put("nbf", nbf.getEpochSecond());
        claims.put("exp", exp.getEpochSecond());
        claims.put("context", Map.of("user", user));
        String h = b64(json.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
        String p = b64(json.writeValueAsBytes(claims));
        return h + "." + p + "." + b64(hmac((h + "." + p).getBytes(StandardCharsets.US_ASCII)));
    }

    private byte[] hmac(byte[] data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(data);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static String b64(byte[] b) { return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
}
