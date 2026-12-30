package com.bookstore.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * Pure Java domain model for a User (persisted via UserJdbcDao).
 */
public class User {

    private Long id;

    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @JsonIgnore
    @NotBlank(message = "Password is required")
    private String password;

    private String phone;
    private String shippingAddress;
    private String role = "ROLE_USER";
    private Boolean mfaEnabled = true;
    private Boolean active = true;
    private Boolean emailVerified = false;
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;

    public User() {
    }

    public String getFullName() {
        return ((firstName != null ? firstName : "") + " " + (lastName != null ? lastName : "")).trim();
    }

    public boolean isAdmin() {
        return "ROLE_ADMIN".equals(role);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final User user = new User();

        public Builder id(Long id) { user.id = id; return this; }
        public Builder firstName(String firstName) { user.firstName = firstName; return this; }
        public Builder lastName(String lastName) { user.lastName = lastName; return this; }
        public Builder email(String email) { user.email = email; return this; }
        public Builder password(String password) { user.password = password; return this; }
        public Builder phone(String phone) { user.phone = phone; return this; }
        public Builder shippingAddress(String shippingAddress) { user.shippingAddress = shippingAddress; return this; }
        public Builder role(String role) { user.role = role; return this; }
        public Builder mfaEnabled(Boolean mfaEnabled) { user.mfaEnabled = mfaEnabled; return this; }
        public Builder active(Boolean active) { user.active = active; return this; }
        public Builder emailVerified(Boolean emailVerified) { user.emailVerified = emailVerified; return this; }
        public Builder createdAt(LocalDateTime createdAt) { user.createdAt = createdAt; return this; }
        public Builder lastLogin(LocalDateTime lastLogin) { user.lastLogin = lastLogin; return this; }

        public User build() { return user; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Boolean getMfaEnabled() { return mfaEnabled; }
    public void setMfaEnabled(Boolean mfaEnabled) { this.mfaEnabled = mfaEnabled; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Boolean getEmailVerified() { return emailVerified; }
    public void setEmailVerified(Boolean emailVerified) { this.emailVerified = emailVerified; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getLastLogin() { return lastLogin; }
    public void setLastLogin(LocalDateTime lastLogin) { this.lastLogin = lastLogin; }
}
