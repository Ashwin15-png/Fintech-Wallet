package com.learning.projectone.entity;

import com.learning.projectone.enums.RiskLevel;
import com.learning.projectone.enums.TransactionCategory;
import com.learning.projectone.enums.TransactionStatus;
import com.learning.projectone.enums.TransactionType;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "wallet_transactions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_txn_reference", columnNames = {"transaction_reference"}),
                @UniqueConstraint(name = "uk_txn_user_idempotency", columnNames = {"initiator_user_id", "idempotency_key"})
        },
        indexes = {
                @Index(name = "idx_txn_initiator", columnList = "initiator_user_id"),
                @Index(name = "idx_txn_sender_wallet", columnList = "sender_wallet_id"),
                @Index(name = "idx_txn_receiver_wallet", columnList = "receiver_wallet_id"),
                @Index(name = "idx_txn_status", columnList = "status"),
                @Index(name = "idx_txn_type", columnList = "transaction_type"),
                @Index(name = "idx_txn_created_at", columnList = "created_at")
        }
)
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_reference", nullable = false, length = 64)
    private String transactionReference;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "initiator_user_id", foreignKey = @ForeignKey(name = "fk_txn_initiator_user"))
    private User initiatorUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_wallet_id", foreignKey = @ForeignKey(name = "fk_txn_sender_wallet"))
    private Wallet senderWallet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receiver_wallet_id", foreignKey = @ForeignKey(name = "fk_txn_receiver_wallet"))
    private Wallet receiverWallet;

    @Column(nullable = false, length = 150)
    private String senderLabel;

    @Column(nullable = false, length = 150)
    private String receiverLabel;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal roundUpAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalDebitedAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 10)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 30)
    private TransactionType transactionType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TransactionCategory category = TransactionCategory.OTHER;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private RiskLevel riskLevel = RiskLevel.LOW;

    @Column(length = 255)
    private String riskReason;

    @Column(nullable = false)
    private boolean flagged = false;

    @Column(nullable = false)
    private boolean reviewedByAdmin = false;

    @Column(length = 255)
    private String description;

    @Column(length = 64)
    private String merchantCode;

    @Column(length = 80)
    private String qrReference;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.currency == null) {
            this.currency = "INR";
        }
        if (this.roundUpAmount == null) {
            this.roundUpAmount = BigDecimal.ZERO;
        }
        if (this.totalDebitedAmount == null) {
            this.totalDebitedAmount = BigDecimal.ZERO;
        }
        if (this.category == null) {
            this.category = TransactionCategory.OTHER;
        }
        if (this.riskLevel == null) {
            this.riskLevel = RiskLevel.LOW;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public void setIdempotencyKey(String idempotencyKey) {
        this.idempotencyKey = idempotencyKey;
    }

    public User getInitiatorUser() {
        return initiatorUser;
    }

    public void setInitiatorUser(User initiatorUser) {
        this.initiatorUser = initiatorUser;
    }

    public Wallet getSenderWallet() {
        return senderWallet;
    }

    public void setSenderWallet(Wallet senderWallet) {
        this.senderWallet = senderWallet;
    }

    public Wallet getReceiverWallet() {
        return receiverWallet;
    }

    public void setReceiverWallet(Wallet receiverWallet) {
        this.receiverWallet = receiverWallet;
    }

    public String getSenderLabel() {
        return senderLabel;
    }

    public void setSenderLabel(String senderLabel) {
        this.senderLabel = senderLabel;
    }

    public String getReceiverLabel() {
        return receiverLabel;
    }

    public void setReceiverLabel(String receiverLabel) {
        this.receiverLabel = receiverLabel;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public BigDecimal getRoundUpAmount() {
        return roundUpAmount;
    }

    public void setRoundUpAmount(BigDecimal roundUpAmount) {
        this.roundUpAmount = roundUpAmount;
    }

    public BigDecimal getTotalDebitedAmount() {
        return totalDebitedAmount;
    }

    public void setTotalDebitedAmount(BigDecimal totalDebitedAmount) {
        this.totalDebitedAmount = totalDebitedAmount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public TransactionType getTransactionType() {
        return transactionType;
    }

    public void setTransactionType(TransactionType transactionType) {
        this.transactionType = transactionType;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public void setStatus(TransactionStatus status) {
        this.status = status;
    }

    public TransactionCategory getCategory() {
        return category;
    }

    public void setCategory(TransactionCategory category) {
        this.category = category;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getRiskReason() {
        return riskReason;
    }

    public void setRiskReason(String riskReason) {
        this.riskReason = riskReason;
    }

    public boolean isFlagged() {
        return flagged;
    }

    public void setFlagged(boolean flagged) {
        this.flagged = flagged;
    }

    public boolean isReviewedByAdmin() {
        return reviewedByAdmin;
    }

    public void setReviewedByAdmin(boolean reviewedByAdmin) {
        this.reviewedByAdmin = reviewedByAdmin;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getMerchantCode() {
        return merchantCode;
    }

    public void setMerchantCode(String merchantCode) {
        this.merchantCode = merchantCode;
    }

    public String getQrReference() {
        return qrReference;
    }

    public void setQrReference(String qrReference) {
        this.qrReference = qrReference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}

