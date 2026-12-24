package com.learning.projectone.entity;

import com.learning.projectone.enums.SavingsFrequency;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "savings_rules",
        uniqueConstraints = @UniqueConstraint(name = "uk_savings_rule_user", columnNames = {"user_id"})
)
public class SavingsRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_savings_rule_user"))
    private User user;

    @Column(nullable = false)
    private boolean autoRoundUpEnabled = true;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal roundUpIncrement = new BigDecimal("10.00");

    @Column(nullable = false)
    private boolean fixedSavingsEnabled = false;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal fixedSavingsAmount = new BigDecimal("100.00");

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SavingsFrequency frequency = SavingsFrequency.WEEKLY;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAutoSaved = BigDecimal.ZERO;

    private Instant lastExecutedAt;

    private Instant nextExecutionAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.roundUpIncrement == null) {
            this.roundUpIncrement = new BigDecimal("10.00");
        }
        if (this.fixedSavingsAmount == null) {
            this.fixedSavingsAmount = new BigDecimal("100.00");
        }
        if (this.frequency == null) {
            this.frequency = SavingsFrequency.WEEKLY;
        }
        if (this.totalAutoSaved == null) {
            this.totalAutoSaved = BigDecimal.ZERO;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public boolean isAutoRoundUpEnabled() {
        return autoRoundUpEnabled;
    }

    public void setAutoRoundUpEnabled(boolean autoRoundUpEnabled) {
        this.autoRoundUpEnabled = autoRoundUpEnabled;
    }

    public BigDecimal getRoundUpIncrement() {
        return roundUpIncrement;
    }

    public void setRoundUpIncrement(BigDecimal roundUpIncrement) {
        this.roundUpIncrement = roundUpIncrement;
    }

    public boolean isFixedSavingsEnabled() {
        return fixedSavingsEnabled;
    }

    public void setFixedSavingsEnabled(boolean fixedSavingsEnabled) {
        this.fixedSavingsEnabled = fixedSavingsEnabled;
    }

    public BigDecimal getFixedSavingsAmount() {
        return fixedSavingsAmount;
    }

    public void setFixedSavingsAmount(BigDecimal fixedSavingsAmount) {
        this.fixedSavingsAmount = fixedSavingsAmount;
    }

    public SavingsFrequency getFrequency() {
        return frequency;
    }

    public void setFrequency(SavingsFrequency frequency) {
        this.frequency = frequency;
    }

    public BigDecimal getTotalAutoSaved() {
        return totalAutoSaved;
    }

    public void setTotalAutoSaved(BigDecimal totalAutoSaved) {
        this.totalAutoSaved = totalAutoSaved;
    }

    public Instant getLastExecutedAt() {
        return lastExecutedAt;
    }

    public void setLastExecutedAt(Instant lastExecutedAt) {
        this.lastExecutedAt = lastExecutedAt;
    }

    public Instant getNextExecutionAt() {
        return nextExecutionAt;
    }

    public void setNextExecutionAt(Instant nextExecutionAt) {
        this.nextExecutionAt = nextExecutionAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

