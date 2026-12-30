package com.valeerp.procurement;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Direcciones de las consultas públicas de RUC y DNI. La llave no tiene valor por defecto.
 */
@ConfigurationProperties(prefix = "valeerp.procurement.identity")
public class IdentityLookupProperties {

    private String openrucBaseUrl;
    private String apiintiBaseUrl;
    private String apiintiApiKey = "";
    private int rateLimitRequests;
    private Duration rateLimitWindow;

    public int getRateLimitRequests() {
        return rateLimitRequests;
    }

    public void setRateLimitRequests(int rateLimitRequests) {
        this.rateLimitRequests = rateLimitRequests;
    }

    public Duration getRateLimitWindow() {
        return rateLimitWindow;
    }

    public void setRateLimitWindow(Duration rateLimitWindow) {
        this.rateLimitWindow = rateLimitWindow;
    }

    public String getOpenrucBaseUrl() {
        return openrucBaseUrl;
    }

    public void setOpenrucBaseUrl(String openrucBaseUrl) {
        this.openrucBaseUrl = openrucBaseUrl;
    }

    public String getApiintiBaseUrl() {
        return apiintiBaseUrl;
    }

    public void setApiintiBaseUrl(String apiintiBaseUrl) {
        this.apiintiBaseUrl = apiintiBaseUrl;
    }

    public String getApiintiApiKey() {
        return apiintiApiKey;
    }

    public void setApiintiApiKey(String apiintiApiKey) {
        this.apiintiApiKey = apiintiApiKey;
    }
}
