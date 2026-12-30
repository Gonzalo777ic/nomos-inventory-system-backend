package com.valeerp.procurement;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.SoftDeletable;
import org.hibernate.annotations.SQLRestriction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.net.URI;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Set;

/** Documento del expediente del proveedor. */
@Entity
@SQLRestriction("deleted_at IS NULL")
@Table(name = "supplier_files", indexes = @Index(name = "ix_supplier_files_supplier", columnList = "supplier_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SupplierFile extends SoftDeletable {

    public static final int TITLE_MAX = 120;
    public static final int REFERENCE_MAX = 80;
    public static final int URL_MAX = 500;
    private static final Set<String> URL_SCHEMES = Set.of("http", "https");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "supplier_id", nullable = false)
    private Long supplierId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupplierFileKind kind;

    @Column(nullable = false, length = TITLE_MAX)
    private String title;

    @Column(length = REFERENCE_MAX)
    private String reference;

    @Column(name = "issued_on")
    private LocalDate issuedOn;

    @Column(name = "expires_on")
    private LocalDate expiresOn;

    @Column(length = URL_MAX)
    private String url;

    public static SupplierFile register(Long supplierId, SupplierFileKind kind, String title, String reference,
                                        LocalDate issuedOn, LocalDate expiresOn, String url) {
        if (supplierId == null || kind == null) {
            throw new DomainException("El proveedor y el tipo de documento son obligatorios");
        }
        String cleanTitle = clean(title, TITLE_MAX);
        if (cleanTitle == null) {
            throw new DomainException("El título del documento es obligatorio");
        }
        if (issuedOn != null && expiresOn != null && expiresOn.isBefore(issuedOn)) {
            throw new DomainException("El vencimiento no puede ser anterior a la emisión");
        }
        SupplierFile file = new SupplierFile();
        file.supplierId = supplierId;
        file.kind = kind;
        file.title = cleanTitle;
        file.reference = clean(reference, REFERENCE_MAX);
        file.issuedOn = issuedOn;
        file.expiresOn = expiresOn;
        file.url = cleanUrl(url);
        return file;
    }

    public boolean isExpiredOn(LocalDate day) {
        return expiresOn != null && expiresOn.isBefore(day);
    }

    private static String cleanUrl(String raw) {
        String url = clean(raw, URL_MAX);
        if (url == null) {
            return null;
        }
        try {
            URI uri = URI.create(url);
            if (uri.getScheme() != null && URL_SCHEMES.contains(uri.getScheme().toLowerCase(Locale.ROOT))
                    && uri.getHost() != null) {
                return url;
            }
        } catch (IllegalArgumentException ignored) {
            // Se informa abajo con el mismo mensaje.
        }
        throw new DomainException("El enlace del documento debe ser una URL http o https");
    }

    private static String clean(String raw, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim();
        if (value.length() > max) {
            throw new DomainException("Texto demasiado largo");
        }
        return value;
    }
}
