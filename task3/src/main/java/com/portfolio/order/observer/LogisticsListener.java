package com.portfolio.order.observer;

import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.Deque;

import org.springframework.stereotype.Component;

@Component
public class LogisticsListener implements OrderObserver {
    private final Deque<OrderEvent> events = new ConcurrentLinkedDeque<>();

    @Override
    public void onOrderStatusChanged(OrderEvent event) {
        events.addFirst(event);
    }

    public Deque<OrderEvent> getEvents() {
        return events;
    }
}
