package com.example.sqlsolver.service;

import com.example.sqlsolver.dto.FinalQueryRequest;
import com.example.sqlsolver.dto.GenerateWebhookRequest;
import com.example.sqlsolver.dto.GenerateWebhookResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Component
public class WebhookRunner implements ApplicationRunner {
    private static final Logger logger = LoggerFactory.getLogger(WebhookRunner.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${app.generate-webhook-url}")
    private String generateWebhookUrl;

    @Value("${app.name}")
    private String name;

    @Value("${app.regno}")
    private String regNo;

    @Value("${app.email}")
    private String email;

    @Value("${app.output-file:final_query.sql}")
    private String outputFile;

    @Value("${app.audit-file:solution_submission.json}")
    private String auditFile;

    public WebhookRunner(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        logger.info("Starting SQL Solver flow for regNo={}", regNo);

        // Step 1: Generate webhook
        GenerateWebhookRequest req = new GenerateWebhookRequest(name, regNo, email);
        GenerateWebhookResponse response;
        try {
            response = restTemplate.postForObject(generateWebhookUrl, req, GenerateWebhookResponse.class);
        } catch (RestClientException ex) {
            logger.error("Error calling generateWebhook API: {}", ex.getMessage(), ex);
            return;
        }

        if (response == null || response.getWebhook() == null || response.getAccessToken() == null) {
            logger.error("Invalid generateWebhook response: {}", response);
            return;
        }

        String webhookUrl = response.getWebhook();
        String accessToken = response.getAccessToken();
        logger.info("Webhook URL: {}", webhookUrl);
        logger.info("Access Token received (hidden for security)");

        // Step 2: Choose SQL (regNo ends with 03 → Question 1)
        String finalQuery = buildQueryForQuestion1();

        // Write query to output file
        try {
            Files.writeString(Path.of(outputFile), finalQuery);
            logger.info("Final query written to file: {}", outputFile);
        } catch (Exception e) {
            logger.warn("Failed to write query file: {}", e.getMessage());
        }

        // Step 3: Submit SQL
        FinalQueryRequest finalReq = new FinalQueryRequest(finalQuery);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        // Use plain token if Bearer token fails
        headers.set("Authorization", accessToken);

        HttpEntity<FinalQueryRequest> entity = new HttpEntity<>(finalReq, headers);

        try {
            ResponseEntity<String> submitResp = restTemplate.postForEntity(webhookUrl, entity, String.class);
            logger.info("Submission Response: {}", submitResp.getBody());

            // Step 4: Audit
            Map<String, Object> audit = new HashMap<>();
            audit.put("timestamp", LocalDateTime.now().toString());
            audit.put("finalQuery", finalQuery);
            audit.put("submissionResponse", submitResp.getBody());

            Files.writeString(Path.of(auditFile),
                    objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(audit));
            logger.info("Audit written to file: {}", auditFile);

        } catch (Exception e) {
            logger.error("Error submitting final query: {}", e.getMessage(), e);
        }
    }

    private String buildQueryForQuestion1() {
        return """
                SELECT 
                    p.AMOUNT AS SALARY,
                    CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) AS NAME,
                    TIMESTAMPDIFF(YEAR, e.DOB, CURDATE()) AS AGE,
                    d.DEPARTMENT_NAME
                FROM PAYMENTS p
                JOIN EMPLOYEE e ON p.EMP_ID = e.EMP_ID
                JOIN DEPARTMENT d ON e.DEPARTMENT = d.DEPARTMENT_ID
                WHERE DAY(p.PAYMENT_TIME) <> 1
                ORDER BY p.AMOUNT DESC
                LIMIT 1;
                """;
    }
}
