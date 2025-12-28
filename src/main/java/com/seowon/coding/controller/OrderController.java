package com.seowon.coding.controller;

import com.seowon.coding.controller.dto.CreateOrderRequest;
import com.seowon.coding.domain.model.Order;
import com.seowon.coding.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    
    private final OrderService orderService;
    
    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long id) {
        return orderService.getOrderById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<Order> updateOrder(@PathVariable Long id, @RequestBody Order order) {
        try {
            Order updatedOrder = orderService.updateOrder(id, order);
            return ResponseEntity.ok(updatedOrder);
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOrder(@PathVariable Long id) {
        try {
            orderService.deleteOrder(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.notFound().build();
        }
    }
    
    @PostMapping
    public ResponseEntity<Order> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        List<Long> productIds = request.getProducts().stream()
                .map(com.seowon.coding.service.OrderProduct::getProductId)
                .collect(Collectors.toList());
        
        List<Integer> quantities = request.getProducts().stream()
                .map(com.seowon.coding.service.OrderProduct::getQuantity)
                .collect(Collectors.toList());
        
        Order createdOrder = orderService.placeOrder(
                request.getCustomerName(),
                request.getCustomerEmail(),
                productIds,
                quantities
        );
        
        return ResponseEntity.status(HttpStatus.CREATED).body(createdOrder);
    }
}