package com.bookstore.service;

import com.bookstore.model.Book;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * 📚 BookService
 * Contains ALL business logic related to books.
 * Controllers call this service; service uses the repository.
 *
 * FLOW: Controller → Service → Repository → Database
 */
@Service
@RequiredArgsConstructor
@Transactional
public class BookService {

    private final BookRepository bookRepository;
    private final ReviewRepository reviewRepository;

    // ── CREATE ──────────────────────────────────────────

    public Book addBook(Book book) {
        return bookRepository.save(book);
    }

    // ── READ ────────────────────────────────────────────

    public Optional<Book> findById(Long id) {
        return bookRepository.findById(id);
    }

    public Optional<Book> findByIsbn(String isbn) {
        return bookRepository.findByIsbn(isbn);
    }

    /** Get all books with pagination */
    public Page<Book> getAllBooks(int page, int size, String sortBy) {
        Sort sort = switch (sortBy) {
            case "price_asc"  -> Sort.by("price").ascending();
            case "price_desc" -> Sort.by("price").descending();
            case "rating"     -> Sort.by("rating").descending();
            case "newest"     -> Sort.by("createdAt").descending();
            case "bestseller" -> Sort.by("soldCount").descending();
            default           -> Sort.by("title").ascending();
        };
        Pageable pageable = PageRequest.of(page, size, sort);
        return bookRepository.findByActiveTrueAndStockQuantityGreaterThan(0, pageable);
    }

    /** Search books by keyword */
    public Page<Book> searchBooks(String query, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return bookRepository.searchBooks(query, pageable);
    }

    /** Filter books by multiple criteria */
    public Page<Book> filterBooks(String genre, BigDecimal minPrice,
                                   BigDecimal maxPrice, Double minRating,
                                   int page, int size, String sortBy) {
        Sort sort = switch (sortBy) {
            case "price_asc"  -> Sort.by("price").ascending();
            case "price_desc" -> Sort.by("price").descending();
            case "rating"     -> Sort.by("rating").descending();
            default           -> Sort.by("soldCount").descending();
        };
        Pageable pageable = PageRequest.of(page, size, sort);
        return bookRepository.findWithFilters(genre, minPrice, maxPrice, minRating, pageable);
    }

    public List<Book> getFeaturedBooks()   { return bookRepository.findByFeaturedTrueAndActiveTrue(); }
    public List<Book> getNewArrivals()     { return bookRepository.findByNewArrivalTrueAndActiveTrueOrderByCreatedAtDesc(); }
    public List<Book> getBestSellers()     { return bookRepository.findByBestSellerTrueAndActiveTrueOrderBySoldCountDesc(); }
    public List<Book> getTopRatedBooks()   { return bookRepository.findTop8ByActiveTrueOrderByRatingDesc(); }
    public List<String> getAllGenres()     { return bookRepository.findAllGenres(); }

    // ── UPDATE ──────────────────────────────────────────

    public Book updateBook(Book book) {
        return bookRepository.save(book);
    }

    /** Update the book's average rating after a new review */
    public void updateBookRating(Long bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));
        Double avg = reviewRepository.getAverageRating(bookId);
        Long count = reviewRepository.countByBookId(bookId);
        book.setRating(avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0);
        book.setReviewCount(count.intValue());
        bookRepository.save(book);
    }

    /** Reduce stock after order placed */
    public void reduceStock(Long bookId, int quantity) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found: " + bookId));
        if (book.getStockQuantity() < quantity) {
            throw new RuntimeException("Insufficient stock for: " + book.getTitle());
        }
        book.setStockQuantity(book.getStockQuantity() - quantity);
        book.setSoldCount(book.getSoldCount() + quantity);
        bookRepository.save(book);
    }

    // ── DELETE ──────────────────────────────────────────

    /** Soft delete — just mark as inactive */
    public void deleteBook(Long id) {
        bookRepository.findById(id).ifPresent(book -> {
            book.setActive(false);
            bookRepository.save(book);
        });
    }

    public long getTotalBookCount() {
        return bookRepository.countByGenreAndActiveTrue(null) > 0
               ? bookRepository.count() : 0;
    }
}
