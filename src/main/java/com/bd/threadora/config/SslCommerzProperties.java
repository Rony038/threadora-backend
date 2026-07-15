package com.bd.threadora.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "sslcommerz")
@Data
public class SslCommerzProperties {

    private String storeId;
    private String storePassword;
    private boolean sandbox = true;

    // backend callback URLs (SSLCommerz posts back to these)
    private String successUrl;
    private String failUrl;
    private String cancelUrl;
    private String ipnUrl;

    public String getSessionApiUrl() {
        return sandbox
                ? "https://sandbox.sslcommerz.com/gwprocess/v4/api.php"
                : "https://securepay.sslcommerz.com/gwprocess/v4/api.php";
    }

    public String getValidationApiUrl() {
        return sandbox
                ? "https://sandbox.sslcommerz.com/validator/api/validationserverAPI.php"
                : "https://securepay.sslcommerz.com/validator/api/validationserverAPI.php";
    }
}
