package com.bookstore.controller;

import com.bookstore.model.Book;
import com.bookstore.service.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 📚 BookController
 * REST API endpoints for books.
 * The HTML frontend calls these via JavaScript fetch().
 *
 * Base URL: /api/books
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class BookController {

    private final BookService bookService;

    /** GET /api/books?page=0&size=12&sort=bestseller
     *  Returns paginated list of all books */
    @GetMapping
    public ResponseEntity<Map<String, Object>> getAllBooks(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "bestseller") String sort) {

        Page<Book> bookPage = bookService.getAllBooks(page, size, sort);
        Map<String, Object> response = new HashMap<>();
        response.put("books", bookPage.getContent());
        response.put("totalPages", bookPage.getTotalPages());
        response.put("totalElements", bookPage.getTotalElements());
        response.put("currentPage", page);
        return ResponseEntity.ok(response);
    }

    /** GET /api/books/{id} — Get single book by ID */
    @GetMapping("/{id}")
    public ResponseEntity<?> getBook(@PathVariable Long id) {
        return bookService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /api/books/search?q=harry+potter */
    @GetMapping("/search")
    public ResponseEntity<Map<String, Object>> searchBooks(
            @RequestParam String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {

        Page<Book> result = bookService.searchBooks(q, page, size);
        Map<String, Object> response = new HashMap<>();
        response.put("books", result.getContent());
        response.put("totalPages", result.getTotalPages());
        response.put("totalElements", result.getTotalElements());
        response.put("query", q);
        return ResponseEntity.ok(response);
    }

    /** GET /api/books/filter?genre=Fiction&minPrice=100&maxPrice=500 */
    @GetMapping("/filter")
    public ResponseEntity<Map<String, Object>> filterBooks(
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Double minRating,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(defaultValue = "rating") String sort) {

        Page<Book> result = bookService.filterBooks(genre, minPrice, maxPrice, minRating, page, size, sort);
        Map<String, Object> response = new HashMap<>();
        response.put("books", result.getContent());
        response.put("totalPages", result.getTotalPages());
        response.put("totalElements", result.getTotalElements());
        return ResponseEntity.ok(response);
    }

    /** GET /api/books/featured — Homepage featured books */
    @GetMapping("/featured")
    public ResponseEntity<List<Book>> getFeatured() {
        return ResponseEntity.ok(bookService.getFeaturedBooks());
    }

    /** GET /api/books/new-arrivals */
    @GetMapping("/new-arrivals")
    public ResponseEntity<List<Book>> getNewArrivals() {
        return ResponseEntity.ok(bookService.getNewArrivals());
    }

    /** GET /api/books/bestsellers */
    @GetMapping("/bestsellers")
    public ResponseEntity<List<Book>> getBestSellers() {
        return ResponseEntity.ok(bookService.getBestSellers());
    }

    /** GET /api/books/top-rated */
    @GetMapping("/top-rated")
    public ResponseEntity<List<Book>> getTopRated() {
        return ResponseEntity.ok(bookService.getTopRatedBooks());
    }

    /** GET /api/books/genres — List of all genres */
    @GetMapping("/genres")
    public ResponseEntity<List<String>> getGenres() {
        return ResponseEntity.ok(bookService.getAllGenres());
    }

    // ── ADMIN ENDPOINTS ─────────────────────────────────

    /** POST /api/admin/books — Add new book (Admin only) */
    @PostMapping("/admin")
    public ResponseEntity<Book> addBook(@RequestBody Book book) {
        return ResponseEntity.ok(bookService.addBook(book));
    }

    /** PUT /api/admin/books/{id} — Update book (Admin only) */
    @PutMapping("/admin/{id}")
    public ResponseEntity<?> updateBook(@PathVariable Long id, @RequestBody Book updatedBook) {
        return bookService.findById(id).map(existingBook -> {
            updatedBook.setId(id);
            return ResponseEntity.ok(bookService.updateBook(updatedBook));
        }).orElse(ResponseEntity.notFound().build());
    }

    /** DELETE /api/admin/books/{id} — Soft delete (Admin only) */
    @DeleteMapping("/admin/{id}")
    public ResponseEntity<String> deleteBook(@PathVariable Long id) {
        bookService.deleteBook(id);
        return ResponseEntity.ok("Book deleted successfully");
    }
}
