package com.codlibs.oms.config;

import com.codlibs.oms.repository.OrderRepository;
import com.codlibs.oms.service.OrderEnrichmentService;
import com.codlibs.oms.service.OrderService;
import com.codlibs.oms.service.OrderValidationService;
import com.codlibs.oms.service.S3Service;
import com.codlibs.oms.service.orkes.OrkesWorkflowService;
import com.netflix.conductor.client.http.WorkflowClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class ServicesConfig {

    @Bean
    public S3Service s3Service(S3Client s3Client, @Value("${oms.bucket.name}") String bucket) {
        return new S3Service(s3Client, bucket);
    }

    @Bean
    public OrkesWorkflowService orkesWorkflowService(WorkflowClient workflowClient) {
        return new OrkesWorkflowService(workflowClient);
    }

    @Bean
    public OrderService orderService(OrderRepository orderRepository) {
        return new OrderService(orderRepository);
    }

    @Bean
    public OrderValidationService orderValidationService(OrderService orderService) {
        return new OrderValidationService(orderService);
    }

    @Bean
    public OrderEnrichmentService orderEnrichmentService(OrderService orderService) {
        return new OrderEnrichmentService(orderService);
    }
}
