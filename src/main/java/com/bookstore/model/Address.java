package com.bookstore.model;

import jakarta.persistence.*;
import lombok.*;

/**
 * 🏠 Address Entity
 * Delivery address saved by a user.
 * A user can save multiple addresses.
 */
@Entity
@Table(name = "addresses")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @ToString.Exclude
    private User user;

    private String fullName;       // Recipient name
    private String phone;
    private String addressLine1;   // Street/Flat
    private String addressLine2;   // Landmark (optional)
    private String city;
    private String state;
    private String pincode;
    private String country = "India";

    private Boolean isDefault = false; // Mark as default address?

    @Enumerated(EnumType.STRING)
    private AddressType type = AddressType.HOME;

    public enum AddressType {
        HOME, WORK, OTHER
    }
}
