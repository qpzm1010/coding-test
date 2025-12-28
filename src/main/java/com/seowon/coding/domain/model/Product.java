package com.seowon.coding.domain.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Product {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotBlank(message = "Product name is required")
    private String name;
    
    private String description;
    
    @Positive(message = "Price must be positive")
    private BigDecimal price;
    
    private int stockQuantity;
    
    private String category;
    
    // 상수: VAT 세율 (10%)
    private static final BigDecimal VAT_RATE = new BigDecimal("0.10");
    private static final int PRICE_SCALE = 2;
    private static final RoundingMode PRICE_ROUNDING_MODE = RoundingMode.HALF_UP;
    
    // Business logic
    public boolean isInStock() {
        return stockQuantity > 0;
    }
    
    public void decreaseStock(int quantity) {
        if (quantity > stockQuantity) {
            throw new IllegalArgumentException("Not enough stock available");
        }
        stockQuantity -= quantity;
    }
    
    public void increaseStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be positive");
        }
        stockQuantity += quantity;
    }
    
    /**
     * 가격을 비율로 변경합니다.
     * 
     * @param percentage 변경 비율 (예: 10.0은 10% 증가, -5.0은 5% 감소)
     * @param includeTax 세금 포함 여부
     */
    public void applyPriceChange(BigDecimal percentage, boolean includeTax) {
        if (this.price == null) {
            throw new IllegalStateException("Product price is null");
        }
        
        // 비율을 BigDecimal로 변환 (예: 10.0 -> 0.10)
        BigDecimal percentageDecimal = percentage.divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
        
        // 가격 변경: base * (1 + percentage/100)
        BigDecimal newPrice = this.price.multiply(BigDecimal.ONE.add(percentageDecimal));
        
        // 세금 포함 시 VAT 적용
        if (includeTax) {
            newPrice = newPrice.multiply(BigDecimal.ONE.add(VAT_RATE));
        }
        
        // 반올림 처리
        this.price = newPrice.setScale(PRICE_SCALE, PRICE_ROUNDING_MODE);
    }
}