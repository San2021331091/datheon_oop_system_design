package com.finora.domain;

import com.finora.exception.BankingException;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.Objects;

/** A saved payee: another bank account, a mobile wallet, or a biller (demo data only). */
@Entity
@Table(name = "beneficiaries")
public class Beneficiary {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 100)
    private String name;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private BeneficiaryType type;
    @Column(nullable = false, length = 60)
    private String provider;
    @Column(nullable = false, length = 64)
    private String reference;
    @Column(nullable = false)
    private boolean active = true;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Version private long version;

    protected Beneficiary() {}

    public Beneficiary(String name, BeneficiaryType type, String provider, String reference, LocalDateTime createdAt) {
        this.name = required(name, 100, "Enter the beneficiary name.");
        this.type = Objects.requireNonNull(type, "Choose a beneficiary type.");
        this.provider = required(provider, 60, "Enter the bank, wallet or biller name.");
        this.reference = required(reference, 64, "Enter the demo account, wallet or bill reference.");
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    private static String required(String value, int max, String message) {
        if (value == null || value.isBlank() || value.strip().length() > max) throw new BankingException(message);
        return value.strip();
    }

    public void deactivate() {
        if (!active) throw new BankingException("Beneficiary is already inactive.");
        active = false;
    }

    public void ensurePayable() {
        if (!active) throw new BankingException("Beneficiary is inactive. Add the beneficiary again to pay them.");
    }

    /** Only the last four characters are ever shown, like real banking apps mask destinations. */
    public String maskedReference() {
        return reference.length() <= 4 ? "••••" : "••••" + reference.substring(reference.length() - 4);
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public BeneficiaryType getType() { return type; }
    public String getProvider() { return provider; }
    public String getReference() { return reference; }
    public boolean isActive() { return active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
}
