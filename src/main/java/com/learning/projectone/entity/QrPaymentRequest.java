package com.learning.projectone.entity;

import com.learning.projectone.enums.QrPaymentStatus;
import com.learning.projectone.enums.TransactionCategory;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
        name = "qr_payment_requests",
        uniqueConstraints = @UniqueConstraint(name = "uk_qr_reference", columnNames = {"qr_reference"}),
        indexes = @Index(name = "idx_qr_status", columnList = "status")
)
public class QrPaymentRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "qr_reference", nullable = false, length = 80)
    private String qrReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "merchant_id", nullable = false, foreignKey = @ForeignKey(name = "fk_qr_merchant"))
    private Merchant merchant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", foreignKey = @ForeignKey(name = "fk_qr_user"))
    private User createdByUser;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private TransactionCategory category;

    @Column(length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QrPaymentStatus status = QrPaymentStatus.PENDING;

    @Column(nullable = false, length = 400)
    private String qrPayload;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGTEXT")
    private String qrSvg;

    @Column(length = 64)
    private String transactionReference;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        if (this.status == null) {
            this.status = QrPaymentStatus.PENDING;
        }
    }

    public Long getId() {
        return id;
    }

    public String getQrReference() {
        return qrReference;
    }

    public void setQrReference(String qrReference) {
        this.qrReference = qrReference;
    }

    public Merchant getMerchant() {
        return merchant;
    }

    public void setMerchant(Merchant merchant) {
        this.merchant = merchant;
    }

    public User getCreatedByUser() {
        return createdByUser;
    }

    public void setCreatedByUser(User createdByUser) {
        this.createdByUser = createdByUser;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public TransactionCategory getCategory() {
        return category;
    }

    public void setCategory(TransactionCategory category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public QrPaymentStatus getStatus() {
        return status;
    }

    public void setStatus(QrPaymentStatus status) {
        this.status = status;
    }

    public String getQrPayload() {
        return qrPayload;
    }

    public void setQrPayload(String qrPayload) {
        this.qrPayload = qrPayload;
    }

    public String getQrSvg() {
        return qrSvg;
    }

    public void setQrSvg(String qrSvg) {
        this.qrSvg = qrSvg;
    }

    public String getTransactionReference() {
        return transactionReference;
    }

    public void setTransactionReference(String transactionReference) {
        this.transactionReference = transactionReference;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

