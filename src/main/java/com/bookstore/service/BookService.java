package com.bookstore.service;

import com.bookstore.jdbc.BookJdbcDao;
import com.bookstore.model.Book;
import com.bookstore.repository.BookRepository;
import com.bookstore.repository.ReviewRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * BookService
 * Delegates core CRUD, search, and filtering to BookJdbcDao (explicit JDBC + PreparedStatement)
 * and curated catalog sections to BookRepository.
 */
@Service
@Transactional
public class BookService {

    private final BookRepository bookRepository;
    private final ReviewRepository reviewRepository;
    private final BookJdbcDao bookJdbcDao;

    public BookService(BookRepository bookRepository,
                       ReviewRepository reviewRepository,
                       BookJdbcDao bookJdbcDao) {
        this.bookRepository = bookRepository;
        this.reviewRepository = reviewRepository;
        this.bookJdbcDao = bookJdbcDao;
    }

    public Book addBook(Book book) {
        return bookJdbcDao.insert(book);
    }

    public Optional<Book> findById(Long id) {
        return bookJdbcDao.findById(id);
    }

    public Optional<Book> findByIsbn(String isbn) {
        return bookRepository.findByIsbn(isbn);
    }

    public Page<Book> getAllBooks(int page, int size, String sortBy) {
        return bookJdbcDao.findAllActive(page, size, sortBy);
    }

    public Page<Book> searchBooks(String query, int page, int size) {
        return bookJdbcDao.search(query, page, size);
    }

    public Page<Book> filterBooks(String genre, BigDecimal minPrice,
                                  BigDecimal maxPrice, Double minRating,
                                  Boolean inStockOnly, Boolean onSaleOnly,
                                  int page, int size, String sortBy) {
        return bookJdbcDao.filter(genre, minPrice, maxPrice, minRating, inStockOnly, onSaleOnly, page, size, sortBy);
    }

    public List<Book> getFeaturedBooks() {
        return bookRepository.findByFeaturedTrueAndActiveTrue();
    }

    public List<Book> getNewArrivals() {
        return bookRepository.findByNewArrivalTrueAndActiveTrueOrderByCreatedAtDesc();
    }

    public List<Book> getBestSellers() {
        return bookRepository.findByBestSellerTrueAndActiveTrueOrderBySoldCountDesc();
    }

    public List<Book> getTopRatedBooks() {
        return bookRepository.findTop8ByActiveTrueOrderByRatingDesc();
    }

    public List<String> getAllGenres() {
        return bookJdbcDao.findAllGenres();
    }

    public Book updateBook(Book book) {
        return bookJdbcDao.update(book);
    }

    public void updateBookRating(Long bookId) {
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new RuntimeException("Book not found"));
        Double avg = reviewRepository.getAverageRating(bookId);
        Long count = reviewRepository.countByBookId(bookId);
        book.setRating(avg != null ? Math.round(avg * 10.0) / 10.0 : 0.0);
        book.setReviewCount(count.intValue());
        bookRepository.save(book);
    }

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

    public void deleteBook(Long id) {
        bookJdbcDao.softDelete(id);
    }

    public long getTotalBookCount() {
        return bookRepository.count();
    }
}
