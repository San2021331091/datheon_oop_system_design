package com.parking.domain;

import com.parking.domain.enums.VehicleType;
import com.parking.domain.strategy.ParkingFeeCalculator;
import com.parking.domain.strategy.PeakHourPricingStrategy;
import com.parking.domain.strategy.PricingPolicy;
import com.parking.domain.strategy.StandardHourlyPricingStrategy;
import com.parking.domain.strategy.WeekendPricingStrategy;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class PricingStrategyTest {

    private static final BigDecimal RATE = new BigDecimal("50.00");
    private static final BigDecimal PEAK = new BigDecimal("1.5000");
    private static final BigDecimal WEEKEND = new BigDecimal("1.2500");

    private final ParkingFeeCalculator calculator = new ParkingFeeCalculator();
    private final StandardHourlyPricingStrategy standard = new StandardHourlyPricingStrategy(calculator);
    private final PeakHourPricingStrategy peak = new PeakHourPricingStrategy(calculator);
    private final WeekendPricingStrategy weekend = new WeekendPricingStrategy(calculator);

    private PricingPolicy policy(LocalDateTime entry, LocalDateTime exit) {
        return new PricingPolicy(VehicleType.COMPACT_CAR, RATE, PEAK, WEEKEND, true, entry, exit);
    }

    @Nested
    class CeilingHours {

        @ParameterizedTest(name = "{0} minutes bills {1} hour(s)")
        @CsvSource({
                "0,   1",
                "1,   1",
                "30,  1",
                "59,  1",
                "60,  1",
                "61,  2",
                "119, 2",
                "120, 2",
                "121, 3",
                "150, 3"
        })
        void billableHoursRoundsUpToWholeHours(long minutes, long expectedHours) {
            assertThat(calculator.billableHours(Duration.ofMinutes(minutes))).isEqualTo(expectedHours);
        }

        @ParameterizedTest(name = "{0} minutes at 50/hour costs {1}")
        @CsvSource({
                "30,  50.00",
                "60,  50.00",
                "61,  100.00",
                "120, 100.00",
                "150, 150.00"
        })
        void feeUsesCeilingHours(long minutes, String expectedFee) {
            BigDecimal fee = calculator.fee(Duration.ofMinutes(minutes), RATE, BigDecimal.ONE);

            assertThat(fee).isEqualByComparingTo(expectedFee);
            assertThat(fee.scale()).isEqualTo(2);
        }

        @Test
        void standardStrategyChargesPlainHourlyRate() {
            PricingPolicy policy = policy(LocalDateTime.of(2026, 12, 28, 12, 0),
                    LocalDateTime.of(2026, 12, 28, 13, 30));

            assertThat(standard.appliesTo(policy)).isTrue();
            assertThat(standard.multiplier(policy)).isEqualByComparingTo(BigDecimal.ONE);
            assertThat(standard.calculateFee(VehicleType.COMPACT_CAR, Duration.ofMinutes(90), policy))
                    .isEqualByComparingTo("100.00");
        }
    }

    @Nested
    class PeakHours {

        // Monday 2026-12-28, so the weekend strategy cannot interfere.
        @ParameterizedTest(name = "exit at {0}:{1} peak={2}")
        @CsvSource({
                "7,  59, false",
                "8,  0,  true",
                "9,  59, true",
                "10, 0,  false",
                "12, 0,  false",
                "16, 59, false",
                "17, 0,  true",
                "19, 59, true",
                "20, 0,  false"
        })
        void peakWindowsAreEightToTenAndSeventeenToTwenty(int hour, int minute, boolean expected) {
            LocalDateTime exit = LocalDateTime.of(2026, 12, 28, hour, minute);
            PricingPolicy policy = policy(exit.minusHours(1), exit);

            assertThat(peak.appliesTo(policy)).isEqualTo(expected);
            assertThat(peak.multiplier(policy))
                    .isEqualByComparingTo(expected ? PEAK : BigDecimal.ONE);
        }

        @Test
        void peakFeeAppliesMultiplierToHourlyRate() {
            LocalDateTime exit = LocalDateTime.of(2026, 12, 28, 18, 0);
            PricingPolicy policy = policy(exit.minusMinutes(61), exit);

            // 61 minutes -> 2 billable hours at 50 x 1.5 = 150.00.
            assertThat(peak.calculateFee(VehicleType.COMPACT_CAR, Duration.ofMinutes(61), policy))
                    .isEqualByComparingTo("150.00");
        }

        @Test
        void offPeakFeeHasNoMultiplier() {
            LocalDateTime exit = LocalDateTime.of(2026, 12, 28, 12, 0);
            PricingPolicy policy = policy(exit.minusMinutes(61), exit);

            assertThat(peak.calculateFee(VehicleType.COMPACT_CAR, Duration.ofMinutes(61), policy))
                    .isEqualByComparingTo("100.00");
        }

        @Test
        void entryTimeIsUsedWhenExitTimeIsMissing() {
            PricingPolicy policy = policy(LocalDateTime.of(2026, 12, 28, 8, 30), null);

            assertThat(peak.appliesTo(policy)).isTrue();
        }

        @Test
        void noTimesMeansNoPeakMultiplier() {
            PricingPolicy policy = policy(null, null);

            assertThat(peak.appliesTo(policy)).isFalse();
            assertThat(peak.multiplier(policy)).isEqualByComparingTo(BigDecimal.ONE);
        }
    }

    @Nested
    class Weekend {

        @ParameterizedTest(name = "exit on 2026-12-{0} weekend={1}")
        @CsvSource({
                "26, true",   // Saturday
                "27, true",   // Sunday
                "28, false",  // Monday
                "30, false"   // Wednesday
        })
        void weekendIsSaturdayAndSunday(int dayOfMonth, boolean expected) {
            LocalDateTime exit = LocalDateTime.of(2026, 12, dayOfMonth, 12, 0);
            PricingPolicy policy = policy(exit.minusHours(1), exit);

            assertThat(weekend.appliesTo(policy)).isEqualTo(expected);
            assertThat(weekend.multiplier(policy))
                    .isEqualByComparingTo(expected ? WEEKEND : BigDecimal.ONE);
        }

        @Test
        void weekendFeeAppliesMultiplierToHourlyRate() {
            LocalDateTime exit = LocalDateTime.of(2026, 12, 26, 12, 0); // Saturday
            PricingPolicy policy = policy(exit.minusMinutes(30), exit);

            // 30 minutes -> 1 billable hour at 50 x 1.25 = 62.50.
            assertThat(weekend.calculateFee(VehicleType.COMPACT_CAR, Duration.ofMinutes(30), policy))
                    .isEqualByComparingTo("62.50");
        }

        @Test
        void weekdayFeeHasNoMultiplier() {
            LocalDateTime exit = LocalDateTime.of(2026, 12, 28, 12, 0); // Monday
            PricingPolicy policy = policy(exit.minusMinutes(30), exit);

            assertThat(weekend.calculateFee(VehicleType.COMPACT_CAR, Duration.ofMinutes(30), policy))
                    .isEqualByComparingTo("50.00");
        }

        @Test
        void entryTimeIsUsedWhenExitTimeIsMissing() {
            PricingPolicy policy = policy(LocalDateTime.of(2026, 12, 27, 12, 0), null); // Sunday

            assertThat(weekend.appliesTo(policy)).isTrue();
        }

        @Test
        void noTimesMeansNoWeekendMultiplier() {
            PricingPolicy policy = policy(null, null);

            assertThat(weekend.appliesTo(policy)).isFalse();
            assertThat(weekend.multiplier(policy)).isEqualByComparingTo(BigDecimal.ONE);
        }
    }
}
