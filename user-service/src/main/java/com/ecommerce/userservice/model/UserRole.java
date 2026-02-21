package com.ecommerce.userservice.model;

import lombok.Getter;

/**
 * Énumération des rôles d'utilisateur
 */
@Getter
public enum UserRole {
    CLIENT("CLIENT"),
    SELLER("SELLER");
    
    private final String value;
    
    UserRole(String value) {
        this.value = value;
    }

    @Override
    public String toString() {
        return value;
    }
}