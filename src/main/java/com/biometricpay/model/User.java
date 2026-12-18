package com.biometricpay.model;

import java.time.LocalDateTime;

/**
 * Represents a registered user with a simulated biometric identity.
 * Sensitive authentication values (salt and hash) are excluded from {@link #toString()}.
 */
public class User {

    private int userId;
    private String name;
    private String email;
    private String biometricSalt;
    private String biometricHash;
    private LocalDateTime createdAt;

    public User() {
    }

    public User(int userId, String name, String email, LocalDateTime createdAt) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.createdAt = createdAt;
    }

    public User(int userId, String name, String email, String biometricSalt,
                String biometricHash, LocalDateTime createdAt) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.biometricSalt = biometricSalt;
        this.biometricHash = biometricHash;
        this.createdAt = createdAt;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getBiometricSalt() {
        return biometricSalt;
    }

    public void setBiometricSalt(String biometricSalt) {
        this.biometricSalt = biometricSalt;
    }

    public String getBiometricHash() {
        return biometricHash;
    }

    public void setBiometricHash(String biometricHash) {
        this.biometricHash = biometricHash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "User{userId=" + userId
                + ", name='" + name + '\''
                + ", email='" + email + '\''
                + ", createdAt=" + createdAt + '}';
    }
}
