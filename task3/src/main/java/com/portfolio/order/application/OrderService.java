package com.portfolio.order.application;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.portfolio.order.domain.Order;
import com.portfolio.order.domain.OrderRepository;
import com.portfolio.order.domain.OrderStatus;
import com.portfolio.order.domain.PaymentMethod;
import com.portfolio.order.observer.OrderEventSubject;
import com.portfolio.order.payment.PaymentHandler;
import com.portfolio.order.payment.PaymentHandlerFactory;
import com.portfolio.order.payment.PaymentResult;

@Service
public class OrderService {
    private final OrderRepository repository;
    private final PaymentHandlerFactory paymentFactory;
    private final OrderEventSubject eventSubject;

    public OrderService(OrderRepository repository, PaymentHandlerFactory paymentFactory,
                        OrderEventSubject eventSubject) {
        this.repository = repository;
        this.paymentFactory = paymentFactory;
        this.eventSubject = eventSubject;
    }

    @Transactional
    public Order createOrder(CreateOrderCommand command) {
        Order order = new Order(command.customerEmail(), command.amount(), command.paymentMethod());
        order = repository.save(order);
        eventSubject.broadcast(order.getId(), OrderStatus.PENDING);

        PaymentHandler handler = paymentFactory.create(command.paymentMethod());
        PaymentResult result = handler.pay(command.customerEmail(), command.amount());
        order.updateStatus(result.successful() ? OrderStatus.PAID : OrderStatus.PAYMENT_FAILED);
        order = repository.save(order);
        eventSubject.broadcast(order.getId(), order.getStatus());
        return order;
    }

    @Transactional
    public Order updateStatus(UUID orderId, OrderStatus status) {
        Order order = repository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
        order.updateStatus(status);
        order = repository.save(order);
        eventSubject.broadcast(order.getId(), status);
        return order;
    }

    @Transactional(readOnly = true)
    public Order getOrder(UUID orderId) {
        return repository.findById(orderId)
                .orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    @Transactional(readOnly = true)
    public List<Order> getOrders() {
        return repository.findAll();
    }
}
