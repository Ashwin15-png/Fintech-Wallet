package com.learning.projectone.entity;

import com.learning.projectone.enums.BillType;
import com.learning.projectone.enums.SavingsFrequency;
import com.learning.projectone.enums.TransactionCategory;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "recurring_payments",
        indexes = {
                @Index(name = "idx_recurring_user", columnList = "user_id"),
                @Index(name = "idx_recurring_due", columnList = "active, next_run_at")
        }
)
public class RecurringPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_recurring_user"))
    private User user;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 120)
    private String billerName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private BillType billType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TransactionCategory category = TransactionCategory.BILLS;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SavingsFrequency frequency = SavingsFrequency.MONTHLY;

    @Column(nullable = false)
    private boolean applyRoundUp = true;

    @Column(nullable = false)
    private boolean active = true;

    private Instant lastRunAt;

    @Column(name = "next_run_at", nullable = false)
    private Instant nextRunAt;

    @Column(nullable = false)
    private long runCount = 0L;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        if (this.category == null) {
            this.category = TransactionCategory.BILLS;
        }
        if (this.frequency == null) {
            this.frequency = SavingsFrequency.MONTHLY;
        }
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getBillerName() {
        return billerName;
    }

    public void setBillerName(String billerName) {
        this.billerName = billerName;
    }

    public BillType getBillType() {
        return billType;
    }

    public void setBillType(BillType billType) {
        this.billType = billType;
    }

    public TransactionCategory getCategory() {
        return category;
    }

    public void setCategory(TransactionCategory category) {
        this.category = category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public SavingsFrequency getFrequency() {
        return frequency;
    }

    public void setFrequency(SavingsFrequency frequency) {
        this.frequency = frequency;
    }

    public boolean isApplyRoundUp() {
        return applyRoundUp;
    }

    public void setApplyRoundUp(boolean applyRoundUp) {
        this.applyRoundUp = applyRoundUp;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getLastRunAt() {
        return lastRunAt;
    }

    public void setLastRunAt(Instant lastRunAt) {
        this.lastRunAt = lastRunAt;
    }

    public Instant getNextRunAt() {
        return nextRunAt;
    }

    public void setNextRunAt(Instant nextRunAt) {
        this.nextRunAt = nextRunAt;
    }

    public long getRunCount() {
        return runCount;
    }

    public void setRunCount(long runCount) {
        this.runCount = runCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

