# Order Management Pipeline

A Java 21 / Spring Boot order pipeline demonstrating:

- **Singleton:** `DatabaseConfigManager`
- **Factory:** `PaymentHandlerFactory` creates Credit Card, UPI, PayPal, or Crypto handlers
- **Observer:** order events broadcast to logistics, invoicing, and email listeners

## Screenshot

![Order Management Pipeline](screenshots/order-pipeline.png)

## Run

```powershell
.\mvnw.cmd javafx:run
```

This launches the JavaFX desktop GUI with Spring Boot running in non-web mode in
the same process. No separate API terminal is needed. Use **Close App** or the
window close control to exit the GUI and shut down the Spring context.

Run tests:

```powershell
.\mvnw.cmd test
```
