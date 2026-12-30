package com.portfolio.order.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import com.portfolio.order.domain.PaymentMethod;

class PaymentHandlerFactoryTest {
    static Stream<Arguments> handlerTypes() {
        return Stream.of(
                Arguments.of(PaymentMethod.CREDIT_CARD, CreditCardPaymentHandler.class),
                Arguments.of(PaymentMethod.UPI, UpiPaymentHandler.class),
                Arguments.of(PaymentMethod.PAYPAL, PayPalPaymentHandler.class),
                Arguments.of(PaymentMethod.CRYPTO, CryptoPaymentHandler.class)
        );
    }

    @ParameterizedTest
    @MethodSource("handlerTypes")
    void createsThePolymorphicHandler(PaymentMethod method, Class<?> expectedType) {
        PaymentHandler handler = new PaymentHandlerFactory().create(method);

        assertThat(handler).isInstanceOf(expectedType);
    }
}
