package com.seowon.coding.domain.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders") // "order" is a reserved keyword in SQL
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    private String customerName;
    
    private String customerEmail;
    
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    
    private LocalDateTime orderDate;
    
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<OrderItem> items = new ArrayList<>();
    
    private BigDecimal totalAmount;
    
    // Business logic
    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
        recalculateTotalAmount();
    }
    
    public void removeItem(OrderItem item) {
        items.remove(item);
        item.setOrder(null);
        recalculateTotalAmount();
    }
    
    public void recalculateTotalAmount() {
        this.totalAmount = items.stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    /**
     * 배송비를 계산합니다.
     * 주문 금액이 100원 이상이면 무료배송, 그렇지 않으면 5원입니다.
     */
    public BigDecimal calculateShippingFee() {
        BigDecimal subtotal = getSubtotal();
        BigDecimal freeShippingThreshold = new BigDecimal("100.00");
        return subtotal.compareTo(freeShippingThreshold) >= 0 
                ? BigDecimal.ZERO 
                : new BigDecimal("5.00");
    }
    
    /**
     * 쿠폰 코드에 따른 할인 금액을 계산합니다.
     * SALE로 시작하는 쿠폰이면 10원 할인입니다.
     */
    public BigDecimal calculateDiscount(String couponCode) {
        if (couponCode != null && couponCode.startsWith("SALE")) {
            return new BigDecimal("10.00");
        }
        return BigDecimal.ZERO;
    }
    
    /**
     * 주문의 소계를 계산합니다.
     */
    public BigDecimal getSubtotal() {
        return items.stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
    
    /**
     * 체크아웃 처리를 수행합니다.
     * 배송비와 할인을 적용하여 최종 금액을 계산하고 상태를 PROCESSING으로 변경합니다.
     */
    public void applyCheckout(String couponCode) {
        BigDecimal subtotal = getSubtotal();
        BigDecimal shipping = calculateShippingFee();
        BigDecimal discount = calculateDiscount(couponCode);
        this.totalAmount = subtotal.add(shipping).subtract(discount);
        this.status = OrderStatus.PROCESSING;
    }
    
    public void markAsProcessing() {
        this.status = OrderStatus.PROCESSING;
    }
    
    public void markAsShipped() {
        this.status = OrderStatus.SHIPPED;
    }
    
    public void markAsDelivered() {
        this.status = OrderStatus.DELIVERED;
    }
    
    public void markAsCancelled() {
        this.status = OrderStatus.CANCELLED;
    }
    
    public enum OrderStatus {
        PENDING, PROCESSING, SHIPPED, DELIVERED, CANCELLED
    }
}