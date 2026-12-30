package com.portfolio.order.ui;

import java.math.BigDecimal;
import java.util.UUID;

import com.portfolio.order.domain.Order;
import com.portfolio.order.domain.OrderStatus;
import com.portfolio.order.domain.PaymentMethod;

public class OrderView {
    private UUID id;
    private String customerEmail;
    private BigDecimal amount;
    private PaymentMethod paymentMethod;
    private OrderStatus status;

    public static OrderView from(Order order) {
        OrderView view = new OrderView();
        view.id = order.getId();
        view.customerEmail = order.getCustomerEmail();
        view.amount = order.getAmount();
        view.paymentMethod = order.getPaymentMethod();
        view.status = order.getStatus();
        return view;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }
}
