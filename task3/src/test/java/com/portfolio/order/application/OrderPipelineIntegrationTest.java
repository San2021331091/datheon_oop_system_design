package com.portfolio.order.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.portfolio.order.domain.OrderStatus;
import com.portfolio.order.domain.PaymentMethod;

@SpringBootTest
class OrderPipelineIntegrationTest {
    @Autowired
    OrderService orderService;

    @Test
    void createsAndUpdatesAnOrderInNonWebMode() {
        var created = orderService.createOrder(new CreateOrderCommand(
                "test@example.com", new BigDecimal("99.95"), PaymentMethod.UPI));

        assertThat(created.getStatus()).isEqualTo(OrderStatus.PAID);

        var updated = orderService.updateStatus(created.getId(), OrderStatus.SHIPPED);

        assertThat(updated.getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }
}
