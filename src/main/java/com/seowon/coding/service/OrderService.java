package com.seowon.coding.service;

import com.seowon.coding.domain.model.Order;
import com.seowon.coding.domain.model.OrderItem;
import com.seowon.coding.domain.model.ProcessingStatus;
import com.seowon.coding.domain.model.Product;
import com.seowon.coding.domain.repository.OrderRepository;
import com.seowon.coding.domain.repository.ProcessingStatusRepository;
import com.seowon.coding.domain.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {
    
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProcessingStatusRepository processingStatusRepository;
    
    @Transactional(readOnly = true)
    public List<Order> getAllOrders() {
        return orderRepository.findAll();
    }
    
    @Transactional(readOnly = true)
    public Optional<Order> getOrderById(Long id) {
        return orderRepository.findById(id);
    }
    

    public Order updateOrder(Long id, Order order) {
        if (!orderRepository.existsById(id)) {
            throw new RuntimeException("Order not found with id: " + id);
        }
        order.setId(id);
        return orderRepository.save(order);
    }
    
    public void deleteOrder(Long id) {
        if (!orderRepository.existsById(id)) {
            throw new RuntimeException("Order not found with id: " + id);
        }
        orderRepository.deleteById(id);
    }



    public Order placeOrder(String customerName, String customerEmail, List<Long> productIds, List<Integer> quantities) {
        if (productIds == null || quantities == null || productIds.size() != quantities.size()) {
            throw new IllegalArgumentException("productIds and quantities must have the same size");
        }
        
        Order order = Order.builder()
                .customerName(customerName)
                .customerEmail(customerEmail)
                .status(Order.OrderStatus.PENDING)
                .orderDate(LocalDateTime.now())
                .items(new ArrayList<>())
                .totalAmount(BigDecimal.ZERO)
                .build();
        
        for (int i = 0; i < productIds.size(); i++) {
            Long productId = productIds.get(i);
            Integer quantity = quantities.get(i);
            
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
            
            if (quantity <= 0) {
                throw new IllegalArgumentException("Quantity must be positive: " + quantity);
            }
            
            if (product.getStockQuantity() < quantity) {
                throw new IllegalStateException("Insufficient stock for product " + productId);
            }
            
            OrderItem item = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(quantity)
                    .price(product.getPrice())
                    .build();
            
            order.addItem(item);
            product.decreaseStock(quantity);
        }
        
        return orderRepository.save(order);
    }

    /**
     * 리팩토링 완료: 도메인 로직을 Order 도메인 객체로 이동
     * - Repository 조회는 Service에서 수행하여 도메인 객체의 의존성을 차단
     * - 배송비, 할인, 총액 계산 로직은 Order.applyCheckout() 메소드로 이동
     */
    public Order checkoutOrder(String customerName,
                               String customerEmail,
                               List<OrderProduct> orderProducts,
                               String couponCode) {
        if (customerName == null || customerEmail == null) {
            throw new IllegalArgumentException("customer info required");
        }
        if (orderProducts == null || orderProducts.isEmpty()) {
            throw new IllegalArgumentException("orderReqs invalid");
        }

        Order order = Order.builder()
                .customerName(customerName)
                .customerEmail(customerEmail)
                .status(Order.OrderStatus.PENDING)
                .orderDate(LocalDateTime.now())
                .items(new ArrayList<>())
                .totalAmount(BigDecimal.ZERO)
                .build();

        // Repository 조회는 Service에서 수행
        for (OrderProduct req : orderProducts) {
            Long pid = req.getProductId();
            int qty = req.getQuantity();

            Product product = productRepository.findById(pid)
                    .orElseThrow(() -> new IllegalArgumentException("Product not found: " + pid));
            if (qty <= 0) {
                throw new IllegalArgumentException("quantity must be positive: " + qty);
            }
            if (product.getStockQuantity() < qty) {
                throw new IllegalStateException("insufficient stock for product " + pid);
            }

            OrderItem item = OrderItem.builder()
                    .order(order)
                    .product(product)
                    .quantity(qty)
                    .price(product.getPrice())
                    .build();
            
            order.addItem(item);
            product.decreaseStock(qty);
        }

        // 도메인 로직을 Order 객체로 이동
        order.applyCheckout(couponCode);
        return orderRepository.save(order);
    }

    /**
     * 코드 리뷰 완료
     * 
     * ## 발견된 문제점
     * 
     * ### 1. 트랜잭션 범위 문제
     * - `@Transactional`이 전체 메소드에 적용되어 있어, 장시간 작업 중 롤백 위험이 있습니다.
     * - 진행률 저장은 즉시 커밋되어야 다른 사용자가 조회할 수 있지만, 현재는 전체 작업이 끝날 때까지 커밋되지 않습니다.
     * 
     * ### 2. 자기 호출(Self-invocation) 문제
     * - `this.updateProgressRequiresNew()`는 프록시를 통하지 않아 `REQUIRES_NEW` 전파가 제대로 작동하지 않을 수 있습니다.
     * - Spring AOP는 프록시를 통한 호출에서만 동작하므로, 같은 클래스 내부에서 `this`로 호출하면 트랜잭션 전파가 무시됩니다.
     * 
     * ### 3. 예외 처리 부재
     * - `catch (Exception e) {}` 블록이 비어있어 모든 예외가 무시됩니다.
     * - 개별 주문 처리 실패가 전체 작업 실패로 이어지지 않아야 할 수도 있지만, 최소한 로깅이나 실패 추적은 필요합니다.
     * 
     * ### 4. 진행률 저장 로직 문제
     * - `updateProgressRequiresNew()`에서 새로 생성한 `ProcessingStatus`를 저장하지 않습니다.
     * - `orElseGet()`으로 새로 생성한 객체는 `save()`를 호출해야 DB에 저장됩니다.
     * 
     * ### 5. Null 안전성
     * - `orderIds.size()`를 여러 곳에서 호출하는데, null 체크가 일관되지 않습니다.
     * - `orderIds == null` 체크를 변수로 추출하여 가독성을 높일 수 있습니다.
     * 
     * ### 6. 상태 불일치 가능성
     * - 루프 종료 후 `findByJobId()`로 다시 조회하지만, 다른 트랜잭션에서 변경했을 수 있습니다.
     * - `REQUIRES_NEW`로 진행률을 저장했으므로, 부모 트랜잭션에서 조회한 객체와 불일치할 수 있습니다.
     * 
     * 
     * ## 요구사항 가정
     * - 일부 주문 처리 실패가 전체 작업을 중단시키지 않아야 함
     * - 진행률은 실시간으로 조회 가능해야 함
     * - 최종 상태는 성공/실패 여부와 함께 저장되어야 함
     */
    @Transactional
    public void bulkShipOrdersParent(String jobId, List<Long> orderIds) {
        ProcessingStatus ps = processingStatusRepository.findByJobId(jobId)
                .orElseGet(() -> processingStatusRepository.save(ProcessingStatus.builder().jobId(jobId).build()));
        ps.markRunning(orderIds == null ? 0 : orderIds.size());
        processingStatusRepository.save(ps);

        int processed = 0;
        for (Long orderId : (orderIds == null ? List.<Long>of() : orderIds)) {
            try {
                // 오래 걸리는 작업 이라는 가정 시뮬레이션 (예: 외부 시스템 연동, 대용량 계산 등)
                orderRepository.findById(orderId).ifPresent(o -> o.setStatus(Order.OrderStatus.PROCESSING));
                // 중간 진행률 저장
                this.updateProgressRequiresNew(jobId, ++processed, orderIds.size());
            } catch (Exception e) {
            }
        }
        ps = processingStatusRepository.findByJobId(jobId).orElse(ps);
        ps.markCompleted();
        processingStatusRepository.save(ps);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void updateProgressRequiresNew(String jobId, int processed, int total) {
        ProcessingStatus ps = processingStatusRepository.findByJobId(jobId)
                .orElseGet(() -> ProcessingStatus.builder().jobId(jobId).build());
        ps.updateProgress(processed, total);
        processingStatusRepository.save(ps);
    }

}