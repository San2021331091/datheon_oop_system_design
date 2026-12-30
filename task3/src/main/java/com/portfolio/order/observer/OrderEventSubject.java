package com.portfolio.order.observer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;

import com.portfolio.order.domain.OrderStatus;

@Component
public class OrderEventSubject {
    private final List<OrderObserver> observers = new CopyOnWriteArrayList<>();

    public OrderEventSubject(List<OrderObserver> observers) {
        this.observers.addAll(observers);
    }

    public void broadcast(UUID orderId, OrderStatus status) {
        OrderEvent event = new OrderEvent(orderId, status, Instant.now());
        for (OrderObserver observer : observers) {
            observer.onOrderStatusChanged(event);
        }
    }
}
