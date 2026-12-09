package org.uam.sistemahorarios.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.uam.sistemahorarios.entity.Usuario;

@Service
@RequiredArgsConstructor
public class JwtService {
    private final ObjectMapper objectMapper;

    @Value("${app.security.jwt.secret}")
    private String secret;

    @Value("${app.security.jwt.expiration-minutes}")
    private long expirationMinutes;

    public String generarToken(Usuario usuario) {
        Instant ahora = Instant.now();
        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", usuario.getId().toString());
        payload.put("correo", usuario.getCorreo());
        payload.put("rol", usuario.getRol().name());
        payload.put("iat", ahora.getEpochSecond());
        payload.put("exp", ahora.plusSeconds(expirationMinutes * 60).getEpochSecond());
        String unsigned = base64Json(header) + "." + base64Json(payload);
        return unsigned + "." + firmar(unsigned);
    }

    public Map<String, Object> validar(String token) {
        try {
            String[] partes = token.split("\\.");
            if (partes.length != 3) {
                throw new IllegalArgumentException("Token invalido");
            }
            String unsigned = partes[0] + "." + partes[1];
            byte[] firmaEsperada = firmar(unsigned).getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(firmaEsperada, partes[2].getBytes(StandardCharsets.UTF_8))) {
                throw new IllegalArgumentException("Firma JWT invalida");
            }
            byte[] payloadBytes = Base64.getUrlDecoder().decode(partes[1]);
            Map<String, Object> payload = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
            long exp = ((Number) payload.get("exp")).longValue();
            if (Instant.now().getEpochSecond() > exp) {
                throw new IllegalArgumentException("Token expirado");
            }
            return payload;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Token invalido");
        }
    }

    private String base64Json(Map<String, Object> data) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(objectMapper.writeValueAsBytes(data));
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo generar JWT", exception);
        }
    }

    private String firmar(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo firmar JWT", exception);
        }
    }
}
