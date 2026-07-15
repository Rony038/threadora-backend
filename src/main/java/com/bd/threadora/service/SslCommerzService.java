package com.bd.threadora.service;


import com.bd.threadora.config.SslCommerzProperties;
import com.bd.threadora.entity.Order;
import com.bd.threadora.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Talks to SSLCommerz's session and validation APIs.
 * Docs: https://developer.sslcommerz.com/doc/v4/
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SslCommerzService {

    private final RestTemplate restTemplate;
    private final SslCommerzProperties props;

    /**
     * Creates a payment session with SSLCommerz and returns the GatewayPageURL
     * the frontend should redirect the customer to.
     */
    @SuppressWarnings("unchecked")
    public String initiateSession(Order order, User customer, String transactionId) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("store_id", props.getStoreId());
        form.add("store_passwd", props.getStorePassword());
        form.add("total_amount", order.getTotal().toString());
        form.add("currency", "BDT");
        form.add("tran_id", transactionId);

        // these must be backend endpoints - SSLCommerz POSTs results here
        form.add("success_url", props.getSuccessUrl());
        form.add("fail_url", props.getFailUrl());
        form.add("cancel_url", props.getCancelUrl());
        form.add("ipn_url", props.getIpnUrl());

        form.add("cus_name", customer.getName());
        form.add("cus_email", customer.getEmail());
        form.add("cus_phone", customer.getPhone() != null ? customer.getPhone() : "N/A");
        form.add("cus_add1", "N/A");
        form.add("cus_city", "Dhaka");
        form.add("cus_country", "Bangladesh");

        form.add("shipping_method", "Courier");
        form.add("product_name", "Order #" + order.getOrderNumber());
        form.add("product_category", "General");
        form.add("product_profile", "general");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        HttpEntity<MultiValueMap<String, String>> request = new HttpEntity<>(form, headers);

        Map<String, Object> response = restTemplate.postForObject(
                props.getSessionApiUrl(), request, Map.class);

        if (response == null || !"SUCCESS".equals(response.get("status"))) {
            log.error("SSLCommerz session init failed: {}", response);
            throw new IllegalStateException("Failed to initiate payment session with SSLCommerz");
        }

        return (String) response.get("GatewayPageURL");
    }

    /**
     * Validates a transaction after SSLCommerz redirects/IPNs back, to confirm
     * the payment is genuinely successful (never trust the callback status alone).
     */
    @SuppressWarnings("unchecked")
    public boolean validateTransaction(String valId) {
        String url = String.format("%s?val_id=%s&store_id=%s&store_passwd=%s&format=json",
                props.getValidationApiUrl(), valId, props.getStoreId(), props.getStorePassword());

        Map<String, Object> response = restTemplate.getForObject(url, Map.class);

        if (response == null) {
            return false;
        }

        String status = (String) response.get("status");
        return "VALID".equals(status) || "VALIDATED".equals(status);
    }
}
