package com.igcse.course.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentClientTest {

    private static final String BASE_URL = "http://localhost:8084";

    private RestTemplate restTemplate;
    private PaymentClient paymentClient;

    @BeforeEach
    void setUp() {
        restTemplate = mock(RestTemplate.class);
        paymentClient = new PaymentClient(restTemplate, BASE_URL);
    }

    @Test
    void useSlot_returnsTrueWhenPaymentServiceAccepts() {
        when(restTemplate.postForObject(BASE_URL + "/api/payment/teacher/21/use-slot", null, Map.class))
                .thenReturn(Map.of("success", true));

        assertTrue(paymentClient.useSlot(21L));
    }

    @Test
    void useSlot_returnsFalseWhenPaymentServiceFails() {
        when(restTemplate.postForObject(BASE_URL + "/api/payment/teacher/21/use-slot", null, Map.class))
                .thenThrow(new RuntimeException("payment down"));

        assertFalse(paymentClient.useSlot(21L));
    }

    @Test
    void returnSlot_returnsTrueWhenPaymentServiceAccepts() {
        when(restTemplate.postForObject(BASE_URL + "/api/payment/teacher/21/return-slot", null, Map.class))
                .thenReturn(Map.of("success", true));

        assertTrue(paymentClient.returnSlot(21L));
    }

    @Test
    void returnSlot_returnsFalseWhenPaymentServiceFails() {
        when(restTemplate.postForObject(BASE_URL + "/api/payment/teacher/21/return-slot", null, Map.class))
                .thenThrow(new RuntimeException("payment down"));

        assertFalse(paymentClient.returnSlot(21L));
    }
}
