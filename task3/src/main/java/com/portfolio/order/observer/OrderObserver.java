package com.portfolio.order.observer;

public interface OrderObserver {
    void onOrderStatusChanged(OrderEvent event);
}
