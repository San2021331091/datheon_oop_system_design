package com.parking.desktop;


import com.parking.application.dto.Dtos.EntryCommand;
import com.parking.application.dto.Dtos.ExitCommand;
import com.parking.application.service.ParkingFloorService;
import com.parking.application.service.ParkingService;
import com.parking.application.service.SettingsService;
import com.parking.application.service.TicketService;
import com.parking.desktop.config.ParkingDesktopConfig;
import com.parking.desktop.controller.DashboardController;
import com.parking.desktop.controller.ShellController;
import com.parking.domain.enums.AllocationStrategyType;
import com.parking.domain.enums.PaymentMethod;
import com.parking.domain.enums.VehicleType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ApplicationContext;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The desktop app runs with no web server and no port: screens are Spring
 * beans and call the application services directly in the same process.
 * H2 fallback is forced the same way as in the API integration test.
 */
@SpringBootTest(classes = ParkingDesktopConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
            "PARKING_ENV_FILE=/nonexistent/smart-parking-test.env",
            "PARKING_DB_SCHEMA=smart_parking"
        })
class NonWebDesktopTest {

    static {
        System.setProperty("PARKING_ENV_FILE", "/nonexistent/smart-parking-test.env");
        System.setProperty("PARKING_DB_SCHEMA", "smart_parking");
        System.setProperty("DATABASE_URL", "");
    }

    @Autowired ApplicationContext context;
    @Autowired ParkingService parkingService;
    @Autowired ParkingFloorService floorService;
    @Autowired TicketService ticketService;
    @Autowired SettingsService settingsService;

    @Test
    void noWebServerAndControllersAreBeans() {
        assertFalse(context instanceof WebServerApplicationContext,
            "desktop context must not start a web server");
        assertNotNull(context.getBean(ShellController.class));
        assertNotNull(context.getBean(DashboardController.class));
        // prototype scope: each screen load gets a fresh controller
        assertNotSame(context.getBean(DashboardController.class),
                      context.getBean(DashboardController.class));
    }

    @Test
    void entryAndExitThroughServicesDirectly() {
        assertTrue(floorService.overview(ticketService).totalCapacity() > 0);
        assertNotNull(settingsService.getSettings().lotName());

        String registration = "DHAKA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        var ticket = parkingService.parkVehicle(new EntryCommand(registration,
            VehicleType.COMPACT_CAR, AllocationStrategyType.NEAREST, "Test Owner"));
        assertNotNull(ticket.ticketNumber());
        assertEquals("ACTIVE", ticket.status().name());

        var estimate = parkingService.estimate(ticket.ticketNumber(), "");
        assertEquals(registration, estimate.registrationNumber());

        var receipt = parkingService.exitVehicle(new ExitCommand(ticket.ticketNumber(), "",
            PaymentMethod.CASH, UUID.randomUUID().toString()));
        assertEquals("COMPLETED", receipt.ticketStatus().name());
    }
}
