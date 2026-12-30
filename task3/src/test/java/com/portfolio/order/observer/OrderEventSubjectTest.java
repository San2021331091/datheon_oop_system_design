package com.portfolio.order.observer;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.portfolio.order.domain.OrderStatus;

class OrderEventSubjectTest {
    @Test
    void broadcastsToEveryRegisteredListener() {
        LogisticsListener logistics = new LogisticsListener();
        InvoicingListener invoicing = new InvoicingListener();
        EmailListener email = new EmailListener();
        OrderEventSubject subject = new OrderEventSubject(java.util.List.of(logistics, invoicing, email));

        UUID orderId = UUID.randomUUID();
        subject.broadcast(orderId, OrderStatus.SHIPPED);

        assertThat(logistics.getEvents()).hasSize(1);
        assertThat(invoicing.getEvents()).hasSize(1);
        assertThat(email.getEvents()).hasSize(1);
        assertThat(logistics.getEvents().getFirst().orderId()).isEqualTo(orderId);
        assertThat(logistics.getEvents().getFirst().status()).isEqualTo(OrderStatus.SHIPPED);
    }
}
