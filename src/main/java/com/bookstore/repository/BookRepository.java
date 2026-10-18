package com.bookstore.repository;

import com.bookstore.model.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * 📚 BookRepository
 * Spring Data JPA auto-generates SQL for all these methods.
 * No need to write SQL — just define method names!
 */
@Repository
public interface BookRepository extends JpaRepository<Book, Long> {

    // Find books by genre
    Page<Book> findByGenreAndActiveTrue(String genre, Pageable pageable);

    // Find books by author
    Page<Book> findByAuthorContainingIgnoreCaseAndActiveTrue(String author, Pageable pageable);

    // Find by ISBN
    Optional<Book> findByIsbn(String isbn);

    // Search books by title, author, or genre (full-text search)
    @Query("SELECT b FROM Book b WHERE b.active = true AND " +
           "(LOWER(b.title) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(b.author) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(b.genre) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(b.isbn) LIKE LOWER(CONCAT('%', :query, '%')))")
    Page<Book> searchBooks(@Param("query") String query, Pageable pageable);

    // Featured books for homepage
    List<Book> findByFeaturedTrueAndActiveTrue();

    // New arrivals
    List<Book> findByNewArrivalTrueAndActiveTrueOrderByCreatedAtDesc();

    // Bestsellers
    List<Book> findByBestSellerTrueAndActiveTrueOrderBySoldCountDesc();

    // Filter by price range
    @Query("SELECT b FROM Book b WHERE b.active = true AND b.price BETWEEN :minPrice AND :maxPrice")
    Page<Book> findByPriceRange(@Param("minPrice") BigDecimal minPrice,
                                 @Param("maxPrice") BigDecimal maxPrice,
                                 Pageable pageable);

    // Advanced filter: genre + price range + rating
    @Query("SELECT b FROM Book b WHERE b.active = true " +
           "AND (:genre IS NULL OR b.genre = :genre) " +
           "AND (:minPrice IS NULL OR b.price >= :minPrice) " +
           "AND (:maxPrice IS NULL OR b.price <= :maxPrice) " +
           "AND (:minRating IS NULL OR b.rating >= :minRating)")
    Page<Book> findWithFilters(@Param("genre") String genre,
                                @Param("minPrice") BigDecimal minPrice,
                                @Param("maxPrice") BigDecimal maxPrice,
                                @Param("minRating") Double minRating,
                                Pageable pageable);

    // All distinct genres (for filter sidebar)
    @Query("SELECT DISTINCT b.genre FROM Book b WHERE b.active = true AND b.genre IS NOT NULL")
    List<String> findAllGenres();

    // Top rated books
    List<Book> findTop8ByActiveTrueOrderByRatingDesc();

    // In-stock books only
    Page<Book> findByActiveTrueAndStockQuantityGreaterThan(Integer stock, Pageable pageable);

    // Count books by genre
    Long countByGenreAndActiveTrue(String genre);
}
