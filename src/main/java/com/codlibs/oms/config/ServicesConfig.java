package com.codlibs.oms.config;

import com.codlibs.oms.pricing.PriceCalculator;
import com.codlibs.oms.pricing.PricingProperties;
import com.codlibs.oms.repository.OrderRepository;
import com.codlibs.oms.service.OrderEnrichmentService;
import com.codlibs.oms.service.OrderService;
import com.codlibs.oms.service.OrderValidationService;
import com.codlibs.oms.service.S3Service;
import com.codlibs.oms.service.orkes.OrkesWorkflowService;
import com.netflix.conductor.client.http.WorkflowClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
@EnableConfigurationProperties(PricingProperties.class)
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
    public OrderValidationService orderValidationService(OrderService orderService, PricingProperties pricingProperties) {
        return new OrderValidationService(orderService, pricingProperties);
    }

    @Bean
    public PriceCalculator priceCalculator(PricingProperties pricingProperties) {
        return new PriceCalculator(pricingProperties);
    }

    @Bean
    public OrderEnrichmentService orderEnrichmentService(OrderService orderService, PriceCalculator priceCalculator) {
        return new OrderEnrichmentService(orderService, priceCalculator);
    }
}
