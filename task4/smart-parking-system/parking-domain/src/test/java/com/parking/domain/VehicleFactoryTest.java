package com.parking.domain;

import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.InvalidVehicleException;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.CompactCar;
import com.parking.domain.model.ElectricVehicle;
import com.parking.domain.model.LargeSUV;
import com.parking.domain.model.Motorcycle;
import com.parking.domain.model.Vehicle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VehicleFactoryTest {

    private final VehicleFactory factory = new VehicleFactory();

    static Stream<Arguments> vehicleTypes() {
        return Stream.of(
                Arguments.of(VehicleType.MOTORCYCLE, Motorcycle.class),
                Arguments.of(VehicleType.COMPACT_CAR, CompactCar.class),
                Arguments.of(VehicleType.LARGE_SUV, LargeSUV.class),
                Arguments.of(VehicleType.ELECTRIC_VEHICLE, ElectricVehicle.class));
    }

    @ParameterizedTest(name = "{0} creates {1}")
    @MethodSource("vehicleTypes")
    void createsEachVehicleType(VehicleType type, Class<? extends Vehicle> expectedClass) {
        Vehicle vehicle = factory.createVehicle(type, "DHA-1234");

        assertThat(vehicle).isInstanceOf(expectedClass);
        assertThat(vehicle.getVehicleType()).isEqualTo(type);
        assertThat(vehicle.getRegistrationNumber()).isEqualTo("DHA-1234");
        assertThat(vehicle.getId()).isNotNull();
        assertThat(vehicle.getCreatedAt()).isNotNull();
    }

    @Test
    void registrationIsTrimmedAndUpperCased() {
        Vehicle vehicle = factory.createVehicle(VehicleType.COMPACT_CAR, "  dha-5678 ");

        assertThat(vehicle.getRegistrationNumber()).isEqualTo("DHA-5678");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "AB", "-ABC", "AB CD", "AB!23", "AB_123"})
    void invalidRegistrationIsRejected(String registration) {
        assertThatThrownBy(() -> factory.createVehicle(VehicleType.COMPACT_CAR, registration))
                .isInstanceOf(InvalidVehicleException.class);
    }

    @Test
    void registrationLongerThan32CharactersIsRejected() {
        String tooLong = "A".repeat(33);

        assertThatThrownBy(() -> factory.createVehicle(VehicleType.MOTORCYCLE, tooLong))
                .isInstanceOf(InvalidVehicleException.class)
                .hasMessageContaining("3-32");
    }

    @Test
    void nullVehicleTypeIsRejected() {
        assertThatThrownBy(() -> factory.createVehicle(null, "DHA-1234"))
                .isInstanceOf(NullPointerException.class);
    }
}
