package com.kishkinda.smartattend.entity;

import com.kishkinda.smartattend.entity.Enums.AccountAuditAction;
import com.kishkinda.smartattend.entity.Enums.EmailDeliveryStatus;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "account_audit_logs", indexes = {
    @Index(name = "idx_account_audit_created", columnList = "created_at"),
    @Index(name = "idx_account_audit_target", columnList = "target_user_code")
})
public class AccountAuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_user_id")
    private User targetUser;

    @Column(name = "target_user_code", nullable = false, length = 32)
    private String targetUserCode;

    @Column(name = "target_email", nullable = false, length = 150)
    private String targetEmail;

    @Column(name = "target_role", nullable = false, length = 24)
    private String targetRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AccountAuditAction action;

    @Column(name = "actor_user_code", nullable = false, length = 32)
    private String actorUserCode;

    @Column(length = 500)
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_delivery_status", length = 24)
    private EmailDeliveryStatus emailDeliveryStatus;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getTargetUser() { return targetUser; }
    public void setTargetUser(User targetUser) { this.targetUser = targetUser; }
    public String getTargetUserCode() { return targetUserCode; }
    public void setTargetUserCode(String targetUserCode) { this.targetUserCode = targetUserCode; }
    public String getTargetEmail() { return targetEmail; }
    public void setTargetEmail(String targetEmail) { this.targetEmail = targetEmail; }
    public String getTargetRole() { return targetRole; }
    public void setTargetRole(String targetRole) { this.targetRole = targetRole; }
    public AccountAuditAction getAction() { return action; }
    public void setAction(AccountAuditAction action) { this.action = action; }
    public String getActorUserCode() { return actorUserCode; }
    public void setActorUserCode(String actorUserCode) { this.actorUserCode = actorUserCode; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public EmailDeliveryStatus getEmailDeliveryStatus() { return emailDeliveryStatus; }
    public void setEmailDeliveryStatus(EmailDeliveryStatus emailDeliveryStatus) { this.emailDeliveryStatus = emailDeliveryStatus; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
