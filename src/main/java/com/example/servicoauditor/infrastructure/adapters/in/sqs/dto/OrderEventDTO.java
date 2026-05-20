package com.example.servicoauditor.infrastructure.adapters.in.sqs.dto;

import lombok.Data;
import java.util.List;

@Data
public class OrderEventDTO {

    private String zipCode;
    private Long customerId;
    private List<OrderItemDTO> orderItems;
    private String origin;
    private String occurredAt;
}