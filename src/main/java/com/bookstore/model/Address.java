package com.bookstore.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

/**
 * Address Entity mapped to 'addresses' table in MySQL.
 */
@Entity
@Table(name = "addresses")
public class Address {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "address_line1", nullable = false)
    private String addressLine1;

    @Column(name = "address_line2")
    private String addressLine2;

    @Column(name = "city", nullable = false)
    private String city;

    @Column(name = "state", nullable = false)
    private String state;

    @Column(name = "pincode", nullable = false)
    private String pincode;

    @Column(name = "country", nullable = false)
    private String country = "India";

    @Column(name = "is_default", nullable = false)
    private Boolean isDefault = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private AddressType type = AddressType.HOME;

    public enum AddressType {
        HOME, WORK, OTHER
    }

    public Address() {
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final Address address = new Address();

        public Builder id(Long id) { address.id = id; return this; }
        public Builder user(User user) { address.user = user; return this; }
        public Builder fullName(String fullName) { address.fullName = fullName; return this; }
        public Builder phone(String phone) { address.phone = phone; return this; }
        public Builder addressLine1(String addressLine1) { address.addressLine1 = addressLine1; return this; }
        public Builder addressLine2(String addressLine2) { address.addressLine2 = addressLine2; return this; }
        public Builder city(String city) { address.city = city; return this; }
        public Builder state(String state) { address.state = state; return this; }
        public Builder pincode(String pincode) { address.pincode = pincode; return this; }
        public Builder country(String country) { address.country = country; return this; }
        public Builder isDefault(Boolean isDefault) { address.isDefault = isDefault; return this; }
        public Builder type(AddressType type) { address.type = type; return this; }

        public Address build() { return address; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddressLine1() { return addressLine1; }
    public void setAddressLine1(String addressLine1) { this.addressLine1 = addressLine1; }

    public String getAddressLine2() { return addressLine2; }
    public void setAddressLine2(String addressLine2) { this.addressLine2 = addressLine2; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }

    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }

    public Boolean getIsDefault() { return isDefault; }
    public void setIsDefault(Boolean isDefault) { this.isDefault = isDefault; }

    public AddressType getType() { return type; }
    public void setType(AddressType type) { this.type = type; }
}
