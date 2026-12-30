package com.valeerp.catalog.pricing;

import com.valeerp.kernel.Actors;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;

/** Usuario autenticado que modifica un precio. */
public record PriceActor(String id, String name) {

    private static final List<String> DISPLAY_CLAIMS = List.of("name", "email", "preferred_username");

    public static PriceActor current() {
        String id = Actors.current();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            for (String claim : DISPLAY_CLAIMS) {
                Object value = jwt.getClaims().get(claim);
                if (value instanceof String text && !text.isBlank()) {
                    return new PriceActor(id, text.trim());
                }
            }
        }
        return new PriceActor(id, id);
    }
}
