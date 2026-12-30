package com.parking.domain;

import com.parking.domain.enums.SlotStatus;
import com.parking.domain.enums.SlotType;
import com.parking.domain.enums.TicketStatus;
import com.parking.domain.enums.VehicleType;
import com.parking.domain.exception.InvalidParkingSlotException;
import com.parking.domain.exception.TicketAlreadyCompletedException;
import com.parking.domain.factory.TicketFactory;
import com.parking.domain.factory.VehicleFactory;
import com.parking.domain.model.ParkingSlot;
import com.parking.domain.model.ParkingTicket;
import com.parking.domain.model.Vehicle;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParkingTicketTest {

    private static final LocalDateTime ENTRY = LocalDateTime.of(2026, 12, 28, 10, 0);

    private ParkingTicket activeTicket() {
        Vehicle vehicle = new VehicleFactory().createVehicle(VehicleType.COMPACT_CAR, "CAR-2001");
        ParkingSlot slot = new ParkingSlot(UUID.randomUUID(), UUID.randomUUID(), 1, "C-001",
                SlotType.COMPACT, SlotStatus.OCCUPIED, false, 0);
        return new TicketFactory().create("PKG-2026-000001", vehicle, slot, ENTRY, new BigDecimal("50.00"));
    }

    @Test
    void newTicketIsActiveWithEntryDetails() {
        ParkingTicket ticket = activeTicket();

        assertThat(ticket.isActive()).isTrue();
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.ACTIVE);
        assertThat(ticket.getTicketNumber()).isEqualTo("PKG-2026-000001");
        assertThat(ticket.getRegistrationNumber()).isEqualTo("CAR-2001");
        assertThat(ticket.getEntryTime()).isEqualTo(ENTRY);
        assertThat(ticket.getExitTime()).isNull();
        assertThat(ticket.getTotalAmount()).isNull();
    }

    @Test
    void ticketNumberFormatIsYearAndSixDigitSequence() {
        assertThat(TicketFactory.formatTicketNumber(2026, 1)).isEqualTo("PKG-2026-000001");
        assertThat(TicketFactory.formatTicketNumber(2026, 123456)).isEqualTo("PKG-2026-123456");
    }

    @Test
    void completingActiveTicketRecordsExitAndAmount() {
        ParkingTicket ticket = activeTicket();
        LocalDateTime exit = ENTRY.plusMinutes(90);

        ticket.complete(exit, new BigDecimal("100.00"));

        assertThat(ticket.isActive()).isFalse();
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.COMPLETED);
        assertThat(ticket.getExitTime()).isEqualTo(exit);
        assertThat(ticket.getTotalAmount()).isEqualByComparingTo("100.00");
        assertThat(ticket.durationMinutes(ENTRY.plusDays(1))).isEqualTo(90);
    }

    @Test
    void completingAlreadyCompletedTicketIsRejected() {
        ParkingTicket ticket = activeTicket();
        ticket.complete(ENTRY.plusHours(1), new BigDecimal("50.00"));

        assertThatThrownBy(() -> ticket.complete(ENTRY.plusHours(2), new BigDecimal("100.00")))
                .isInstanceOf(TicketAlreadyCompletedException.class);
        // The original completion is untouched.
        assertThat(ticket.getExitTime()).isEqualTo(ENTRY.plusHours(1));
        assertThat(ticket.getTotalAmount()).isEqualByComparingTo("50.00");
    }

    @Test
    void cancellingActiveTicketMarksItCancelled() {
        ParkingTicket ticket = activeTicket();

        ticket.cancel();

        assertThat(ticket.isActive()).isFalse();
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.CANCELLED);
    }

    @Test
    void cancellingCompletedTicketIsRejected() {
        ParkingTicket ticket = activeTicket();
        ticket.complete(ENTRY.plusHours(1), new BigDecimal("50.00"));

        assertThatThrownBy(ticket::cancel).isInstanceOf(TicketAlreadyCompletedException.class);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.COMPLETED);
    }

    @Test
    void cancellingCancelledTicketIsRejected() {
        ParkingTicket ticket = activeTicket();
        ticket.cancel();

        assertThatThrownBy(ticket::cancel).isInstanceOf(TicketAlreadyCompletedException.class);
    }

    @Test
    void completingCancelledTicketIsRejected() {
        ParkingTicket ticket = activeTicket();
        ticket.cancel();

        assertThatThrownBy(() -> ticket.complete(ENTRY.plusHours(1), new BigDecimal("50.00")))
                .isInstanceOf(TicketAlreadyCompletedException.class);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.CANCELLED);
        assertThat(ticket.getExitTime()).isNull();
    }

    @Test
    void durationOfActiveTicketRunsUntilGivenTime() {
        ParkingTicket ticket = activeTicket();

        assertThat(ticket.durationMinutes(ENTRY.plusMinutes(45))).isEqualTo(45);
        assertThat(ticket.durationMinutes(ENTRY.minusMinutes(5))).isZero();
    }

    @Nested
    class SlotTransitions {

        private ParkingSlot slot(SlotStatus status) {
            return new ParkingSlot(UUID.randomUUID(), UUID.randomUUID(), 1, "C-001",
                    SlotType.COMPACT, status, false, 0);
        }

        @Test
        void occupyThenReleaseReturnsSlotToAvailable() {
            ParkingSlot slot = slot(SlotStatus.AVAILABLE);

            slot.occupy();
            assertThat(slot.getStatus()).isEqualTo(SlotStatus.OCCUPIED);
            assertThat(slot.isAvailable()).isFalse();

            slot.release();
            assertThat(slot.getStatus()).isEqualTo(SlotStatus.AVAILABLE);
            assertThat(slot.isAvailable()).isTrue();
        }

        @Test
        void occupyingNonAvailableSlotIsRejected() {
            assertThatThrownBy(() -> slot(SlotStatus.OCCUPIED).occupy())
                    .isInstanceOf(InvalidParkingSlotException.class);
            assertThatThrownBy(() -> slot(SlotStatus.OUT_OF_SERVICE).occupy())
                    .isInstanceOf(InvalidParkingSlotException.class);
        }

        @Test
        void releasingAvailableSlotIsRejected() {
            assertThatThrownBy(() -> slot(SlotStatus.AVAILABLE).release())
                    .isInstanceOf(InvalidParkingSlotException.class);
        }

        @Test
        void occupiedSlotCannotBeTakenOutOfService() {
            ParkingSlot slot = slot(SlotStatus.OCCUPIED);

            assertThatThrownBy(() -> slot.setOutOfService(true))
                    .isInstanceOf(InvalidParkingSlotException.class);
            assertThat(slot.getStatus()).isEqualTo(SlotStatus.OCCUPIED);
        }

        @Test
        void outOfServiceTogglesBackToAvailable() {
            ParkingSlot slot = slot(SlotStatus.AVAILABLE);

            slot.setOutOfService(true);
            assertThat(slot.getStatus()).isEqualTo(SlotStatus.OUT_OF_SERVICE);

            slot.setOutOfService(false);
            assertThat(slot.getStatus()).isEqualTo(SlotStatus.AVAILABLE);
        }
    }
}
