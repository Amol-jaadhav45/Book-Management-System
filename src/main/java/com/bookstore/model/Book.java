package com.bookstore.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Pure Java domain model for a Book (persisted via BookJdbcDao).
 */
public class Book {

    private Long id;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Author is required")
    private String author;

    private String isbn;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.0", message = "Price must be positive")
    private BigDecimal price;

    private BigDecimal discountedPrice;
    private Integer stockQuantity = 0;
    private String description;
    private String genre;
    private String language = "English";
    private Integer pages;
    private String publisher;
    private LocalDate publishedDate;
    private String coverImageUrl;
    private Double rating = 0.0;
    private Integer reviewCount = 0;
    private Integer soldCount = 0;
    private Boolean featured = false;
    private Boolean active = true;
    private Boolean newArrival = false;
    private Boolean bestSeller = false;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Book() {
    }

    public BigDecimal getEffectivePrice() {
        if (discountedPrice != null && discountedPrice.compareTo(BigDecimal.ZERO) > 0) {
            return discountedPrice;
        }
        return price;
    }

    public Integer getDiscountPercentage() {
        if (price != null && price.compareTo(BigDecimal.ZERO) > 0
                && discountedPrice != null && discountedPrice.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal discount = price.subtract(discountedPrice);
            return discount.multiply(BigDecimal.valueOf(100))
                    .divide(price, 0, RoundingMode.HALF_UP)
                    .intValue();
        }
        return 0;
    }

    public Boolean isInStock() {
        return stockQuantity != null && stockQuantity > 0;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final Book book = new Book();

        public Builder id(Long id) { book.id = id; return this; }
        public Builder title(String title) { book.title = title; return this; }
        public Builder author(String author) { book.author = author; return this; }
        public Builder isbn(String isbn) { book.isbn = isbn; return this; }
        public Builder price(BigDecimal price) { book.price = price; return this; }
        public Builder discountedPrice(BigDecimal discountedPrice) { book.discountedPrice = discountedPrice; return this; }
        public Builder stockQuantity(Integer stockQuantity) { book.stockQuantity = stockQuantity; return this; }
        public Builder description(String description) { book.description = description; return this; }
        public Builder genre(String genre) { book.genre = genre; return this; }
        public Builder language(String language) { book.language = language; return this; }
        public Builder pages(Integer pages) { book.pages = pages; return this; }
        public Builder publisher(String publisher) { book.publisher = publisher; return this; }
        public Builder publishedDate(LocalDate publishedDate) { book.publishedDate = publishedDate; return this; }
        public Builder coverImageUrl(String coverImageUrl) { book.coverImageUrl = coverImageUrl; return this; }
        public Builder rating(Double rating) { book.rating = rating; return this; }
        public Builder reviewCount(Integer reviewCount) { book.reviewCount = reviewCount; return this; }
        public Builder soldCount(Integer soldCount) { book.soldCount = soldCount; return this; }
        public Builder featured(Boolean featured) { book.featured = featured; return this; }
        public Builder active(Boolean active) { book.active = active; return this; }
        public Builder newArrival(Boolean newArrival) { book.newArrival = newArrival; return this; }
        public Builder bestSeller(Boolean bestSeller) { book.bestSeller = bestSeller; return this; }
        public Builder createdAt(LocalDateTime createdAt) { book.createdAt = createdAt; return this; }
        public Builder updatedAt(LocalDateTime updatedAt) { book.updatedAt = updatedAt; return this; }

        public Book build() { return book; }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getIsbn() { return isbn; }
    public void setIsbn(String isbn) { this.isbn = isbn; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public BigDecimal getDiscountedPrice() { return discountedPrice; }
    public void setDiscountedPrice(BigDecimal discountedPrice) { this.discountedPrice = discountedPrice; }
    public Integer getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(Integer stockQuantity) { this.stockQuantity = stockQuantity; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getGenre() { return genre; }
    public void setGenre(String genre) { this.genre = genre; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public Integer getPages() { return pages; }
    public void setPages(Integer pages) { this.pages = pages; }
    public String getPublisher() { return publisher; }
    public void setPublisher(String publisher) { this.publisher = publisher; }
    public LocalDate getPublishedDate() { return publishedDate; }
    public void setPublishedDate(LocalDate publishedDate) { this.publishedDate = publishedDate; }
    public String getCoverImageUrl() { return coverImageUrl; }
    public void setCoverImageUrl(String coverImageUrl) { this.coverImageUrl = coverImageUrl; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
    public Integer getReviewCount() { return reviewCount; }
    public void setReviewCount(Integer reviewCount) { this.reviewCount = reviewCount; }
    public Integer getSoldCount() { return soldCount; }
    public void setSoldCount(Integer soldCount) { this.soldCount = soldCount; }
    public Boolean getFeatured() { return featured; }
    public void setFeatured(Boolean featured) { this.featured = featured; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public Boolean getNewArrival() { return newArrival; }
    public void setNewArrival(Boolean newArrival) { this.newArrival = newArrival; }
    public Boolean getBestSeller() { return bestSeller; }
    public void setBestSeller(Boolean bestSeller) { this.bestSeller = bestSeller; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
