package com.valeerp.collaboration;

import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.error.ApiException;
import com.valeerp.kernel.error.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Tamaño máximo y tipos de contenido admitidos para los adjuntos. */
@Component
public class AttachmentPolicy {

    private final long maxBytes;
    private final Set<String> allowedTypes;

    public AttachmentPolicy(@Value("${valeerp.collaboration.max-file-size}") DataSize maxSize,
                            @Value("${valeerp.collaboration.allowed-content-types}") List<String> allowedTypes) {
        this.maxBytes = maxSize.toBytes();
        this.allowedTypes = allowedTypes.stream().map(AttachmentPolicy::normalize).collect(Collectors.toSet());
    }

    public String accept(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DomainException("El archivo adjunto está vacío");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(ErrorCode.PAYLOAD_TOO_LARGE,
                    "El archivo excede el tamaño máximo de " + maxBytes + " bytes");
        }
        String type = normalize(file.getContentType());
        if (!allowedTypes.contains(type) || type.length() > CollaborationAttachment.CONTENT_TYPE_MAX) {
            throw new ApiException(ErrorCode.UNSUPPORTED_MEDIA_TYPE, "Tipo de archivo no admitido: " + type);
        }
        return type;
    }

    public byte[] read(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new DomainException("No se pudo leer el archivo adjunto");
        }
    }

    private static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        int params = raw.indexOf(';');
        return (params < 0 ? raw : raw.substring(0, params)).trim().toLowerCase(Locale.ROOT);
    }
}
