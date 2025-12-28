package com.seowon.coding.service;

import com.seowon.coding.domain.model.Product;
import com.seowon.coding.domain.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductService {
    
    private final ProductRepository productRepository;
    
    @Transactional(readOnly = true)
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }
    
    @Transactional(readOnly = true)
    public Optional<Product> getProductById(Long id) {
        return productRepository.findById(id);
    }
    
    public Product createProduct(Product product) {
        return productRepository.save(product);
    }
    
    public Product updateProduct(Long id, Product product) {
        if (!productRepository.existsById(id)) {
            throw new RuntimeException("Product not found with id: " + id);
        }
        product.setId(id);
        return productRepository.save(product);
    }
    
    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new RuntimeException("Product not found with id: " + id);
        }
        productRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<Product> findProductsByCategory(String category) {
        return productRepository.findByCategory(category);
    }

    /**
     * 리팩토링 완료: 대량 가격 변경 로직을 도메인 객체로 이동 및 최적화
     * - double 대신 BigDecimal 사용으로 부동소수점 오류 방지
     * - 배치 조회 및 저장으로 성능 개선
     * - 세금/반올림 규칙을 Product 도메인 객체로 이동
     */
    public void applyBulkPriceChange(List<Long> productIds, double percentage, boolean includeTax) {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("empty productIds");
        }
        
        // 배치 조회로 성능 개선
        List<Product> products = productRepository.findAllById(productIds);
        
        if (products.size() != productIds.size()) {
            throw new IllegalArgumentException("Some products not found");
        }
        
        // BigDecimal로 변환하여 부동소수점 오류 방지
        BigDecimal percentageDecimal = BigDecimal.valueOf(percentage);
        
        // 도메인 로직을 Product 객체로 이동
        for (Product product : products) {
            product.applyPriceChange(percentageDecimal, includeTax);
        }
        
        // 배치 저장으로 성능 개선
        productRepository.saveAll(products);
    }
}
