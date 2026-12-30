package com.bookstore.dao;

import com.bookstore.model.Book;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Explicit JDBC Data Access Object (DAO) for the 'books' table.
 * Uses PreparedStatement, ResultSet mapping, parameterized filtering, and generated key retrieval.
 */
@Repository
public class BookJdbcDao {

    public record PagedBooks(List<Book> content, long totalElements, int totalPages) {
        public static PagedBooks of(List<Book> content, long total, int size) {
            int pages = size > 0 ? (int) ((total + size - 1) / size) : 1;
            return new PagedBooks(content, total, pages);
        }
    }

    private final JdbcConnectionManager connectionManager;

    public BookJdbcDao(JdbcConnectionManager connectionManager) {
        this.connectionManager = connectionManager;
    }

    public PagedBooks findAllActive(int page, int size, String sortBy) {
        String orderBy = resolveOrderBy(sortBy);
        String countSql = "SELECT COUNT(*) FROM books WHERE active = 1";
        String sql = "SELECT * FROM books WHERE active = 1 ORDER BY " + orderBy + " LIMIT ? OFFSET ?";

        try (Connection conn = connectionManager.getConnection()) {
            long total = executeCount(conn, countSql, List.of());
            List<Book> books = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, size);
                ps.setInt(2, page * size);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        books.add(mapBookRow(rs));
                    }
                }
            }
            return PagedBooks.of(books, total, size);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching books: " + ex.getMessage(), ex);
        }
    }

    public List<Book> findFeatured() {
        return queryBookList("SELECT * FROM books WHERE featured = 1 AND active = 1 ORDER BY sold_count DESC", "BookJdbcDao.findFeatured");
    }

    public List<Book> findNewArrivals() {
        return queryBookList("SELECT * FROM books WHERE new_arrival = 1 AND active = 1 ORDER BY created_at DESC", "BookJdbcDao.findNewArrivals");
    }

    public List<Book> findBestSellers() {
        return queryBookList("SELECT * FROM books WHERE best_seller = 1 AND active = 1 ORDER BY sold_count DESC", "BookJdbcDao.findBestSellers");
    }

    public List<Book> findTopRated() {
        return queryBookList("SELECT * FROM books WHERE active = 1 ORDER BY rating DESC LIMIT 8", "BookJdbcDao.findTopRated");
    }

    public List<Book> findAllActiveSummary() {
        return queryBookList("SELECT * FROM books WHERE active = 1 ORDER BY sold_count DESC", "BookJdbcDao.findAllActiveSummary");
    }

    private List<Book> queryBookList(String sql, String op) {
        List<Book> books = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                books.add(mapBookRow(rs));
            }
            return books;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error in " + op + ": " + ex.getMessage(), ex);
        }
    }

    public Optional<Book> findById(Long id) {
        String sql = "SELECT * FROM books WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                Book found = rs.next() ? mapBookRow(rs) : null;
                return Optional.ofNullable(found);
            }
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching book by id: " + ex.getMessage(), ex);
        }
    }

    public PagedBooks search(String query, int page, int size) {
        String pattern = "%" + query.trim().toLowerCase() + "%";
        String where = "WHERE active = 1 AND (LOWER(title) LIKE ? OR LOWER(author) LIKE ? OR LOWER(genre) LIKE ? OR LOWER(COALESCE(isbn, '')) LIKE ?)";
        String countSql = "SELECT COUNT(*) FROM books " + where;
        String sql = "SELECT * FROM books " + where + " ORDER BY sold_count DESC LIMIT ? OFFSET ?";

        try (Connection conn = connectionManager.getConnection()) {
            List<Object> params = List.of(pattern, pattern, pattern, pattern);
            long total = executeCount(conn, countSql, params);
            List<Book> books = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, pattern);
                ps.setString(2, pattern);
                ps.setString(3, pattern);
                ps.setString(4, pattern);
                ps.setInt(5, size);
                ps.setInt(6, page * size);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        books.add(mapBookRow(rs));
                    }
                }
            }
            return PagedBooks.of(books, total, size);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error searching books: " + ex.getMessage(), ex);
        }
    }

    public PagedBooks filter(String genre, BigDecimal minPrice, BigDecimal maxPrice,
                             Double minRating, Boolean inStockOnly, Boolean onSaleOnly,
                             int page, int size, String sortBy) {
        StringBuilder where = new StringBuilder("WHERE active = 1");
        List<Object> params = new ArrayList<>();

        if (genre != null && !genre.isBlank()) {
            where.append(" AND genre = ?");
            params.add(genre.trim());
        }
        if (minPrice != null) {
            where.append(" AND COALESCE(NULLIF(discounted_price, 0), price) >= ?");
            params.add(minPrice);
        }
        if (maxPrice != null) {
            where.append(" AND COALESCE(NULLIF(discounted_price, 0), price) <= ?");
            params.add(maxPrice);
        }
        if (minRating != null) {
            where.append(" AND rating >= ?");
            params.add(minRating);
        }
        if (Boolean.TRUE.equals(inStockOnly)) {
            where.append(" AND stock_quantity > 0");
        }
        if (Boolean.TRUE.equals(onSaleOnly)) {
            where.append(" AND discounted_price IS NOT NULL AND discounted_price > 0 AND discounted_price < price");
        }

        String orderBy = resolveOrderBy(sortBy);
        String countSql = "SELECT COUNT(*) FROM books " + where;
        String sql = "SELECT * FROM books " + where + " ORDER BY " + orderBy + " LIMIT ? OFFSET ?";

        try (Connection conn = connectionManager.getConnection()) {
            long total = executeCount(conn, countSql, params);
            List<Book> books = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                int idx = 1;
                for (Object param : params) {
                    ps.setObject(idx++, param);
                }
                ps.setInt(idx++, size);
                ps.setInt(idx, page * size);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        books.add(mapBookRow(rs));
                    }
                }
            }
            return PagedBooks.of(books, total, size);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error filtering books: " + ex.getMessage(), ex);
        }
    }

    public List<String> findAllGenres() {
        String sql = "SELECT DISTINCT genre FROM books WHERE active = 1 AND genre IS NOT NULL ORDER BY genre ASC";
        List<String> genres = new ArrayList<>();
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                genres.add(rs.getString("genre"));
            }
            return genres;
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error fetching genres: " + ex.getMessage(), ex);
        }
    }

    public Book insert(Book book) {
        String sql = """
            INSERT INTO books (
                title, author, isbn, price, discounted_price, stock_quantity,
                description, genre, language, pages, publisher, published_date,
                cover_image_url, rating, review_count, sold_count,
                featured, active, new_arrival, best_seller
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindBookParams(ps, book);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    book.setId(keys.getLong(1));
                }
            }
            return findById(book.getId()).orElse(book);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error inserting book: " + ex.getMessage(), ex);
        }
    }

    public Book update(Book book) {
        String sql = """
            UPDATE books SET
                title = ?, author = ?, isbn = ?, price = ?, discounted_price = ?, stock_quantity = ?,
                description = ?, genre = ?, language = ?, pages = ?, publisher = ?, published_date = ?,
                cover_image_url = ?, rating = ?, review_count = ?, sold_count = ?,
                featured = ?, active = ?, new_arrival = ?, best_seller = ?, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """;
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindBookParams(ps, book);
            ps.setLong(21, book.getId());
            int affected = ps.executeUpdate();
            if (affected == 0) {
                throw new RuntimeException("Book not found for update: " + book.getId());
            }
            return findById(book.getId()).orElse(book);
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error updating book: " + ex.getMessage(), ex);
        }
    }

    public Book restock(long id, int addQty) {
        if (addQty <= 0) throw new IllegalArgumentException("Restock quantity must be positive");
        String sql = "UPDATE books SET stock_quantity = stock_quantity + ?, updated_at = CURRENT_TIMESTAMP WHERE id = ? AND active = 1";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, addQty);
            ps.setLong(2, id);
            if (ps.executeUpdate() == 0) {
                throw new RuntimeException("Active book not found: " + id);
            }
            return findById(id).orElseThrow();
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error restocking book: " + ex.getMessage(), ex);
        }
    }

    public void softDelete(Long id) {
        String sql = "UPDATE books SET active = 0, updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection conn = connectionManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new RuntimeException("JDBC error deleting book: " + ex.getMessage(), ex);
        }
    }

    private void bindBookParams(PreparedStatement ps, Book book) throws SQLException {
        ps.setString(1, book.getTitle());
        ps.setString(2, book.getAuthor());
        if (book.getIsbn() != null && !book.getIsbn().isBlank()) {
            ps.setString(3, book.getIsbn().trim());
        } else {
            ps.setNull(3, Types.VARCHAR);
        }
        ps.setBigDecimal(4, book.getPrice());
        if (book.getDiscountedPrice() != null) {
            ps.setBigDecimal(5, book.getDiscountedPrice());
        } else {
            ps.setNull(5, Types.DECIMAL);
        }
        ps.setInt(6, book.getStockQuantity() != null ? book.getStockQuantity() : 0);
        ps.setString(7, book.getDescription());
        ps.setString(8, book.getGenre());
        ps.setString(9, book.getLanguage() != null ? book.getLanguage() : "English");
        if (book.getPages() != null) ps.setInt(10, book.getPages()); else ps.setNull(10, Types.INTEGER);
        ps.setString(11, book.getPublisher());
        if (book.getPublishedDate() != null) {
            ps.setDate(12, Date.valueOf(book.getPublishedDate()));
        } else {
            ps.setNull(12, Types.DATE);
        }
        ps.setString(13, book.getCoverImageUrl());
        ps.setDouble(14, book.getRating() != null ? book.getRating() : 0.0);
        ps.setInt(15, book.getReviewCount() != null ? book.getReviewCount() : 0);
        ps.setInt(16, book.getSoldCount() != null ? book.getSoldCount() : 0);
        ps.setBoolean(17, Boolean.TRUE.equals(book.getFeatured()));
        ps.setBoolean(18, book.getActive() == null || Boolean.TRUE.equals(book.getActive()));
        ps.setBoolean(19, Boolean.TRUE.equals(book.getNewArrival()));
        ps.setBoolean(20, Boolean.TRUE.equals(book.getBestSeller()));
    }

    private long executeCount(Connection conn, String countSql, List<Object> params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(countSql)) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    private String resolveOrderBy(String sortBy) {
        if (sortBy == null) return "sold_count DESC";
        return switch (sortBy) {
            case "price_asc" -> "COALESCE(NULLIF(discounted_price, 0), price) ASC";
            case "price_desc" -> "COALESCE(NULLIF(discounted_price, 0), price) DESC";
            case "rating" -> "rating DESC";
            case "newest" -> "created_at DESC";
            case "title" -> "title ASC";
            case "bestseller" -> "sold_count DESC";
            default -> "sold_count DESC";
        };
    }

    public static Book mapBookRow(ResultSet rs) throws SQLException {
        Date pubDate = rs.getDate("published_date");
        Timestamp createdTs = rs.getTimestamp("created_at");
        Timestamp updatedTs = rs.getTimestamp("updated_at");
        int pagesVal = rs.getInt("pages");
        Integer pages = rs.wasNull() ? null : pagesVal;

        return Book.builder()
                .id(rs.getLong("id"))
                .title(rs.getString("title"))
                .author(rs.getString("author"))
                .isbn(rs.getString("isbn"))
                .price(rs.getBigDecimal("price"))
                .discountedPrice(rs.getBigDecimal("discounted_price"))
                .stockQuantity(rs.getInt("stock_quantity"))
                .description(rs.getString("description"))
                .genre(rs.getString("genre"))
                .language(rs.getString("language"))
                .pages(pages)
                .publisher(rs.getString("publisher"))
                .publishedDate(pubDate != null ? pubDate.toLocalDate() : null)
                .coverImageUrl(rs.getString("cover_image_url"))
                .rating(rs.getDouble("rating"))
                .reviewCount(rs.getInt("review_count"))
                .soldCount(rs.getInt("sold_count"))
                .featured(rs.getBoolean("featured"))
                .active(rs.getBoolean("active"))
                .newArrival(rs.getBoolean("new_arrival"))
                .bestSeller(rs.getBoolean("best_seller"))
                .createdAt(createdTs != null ? createdTs.toLocalDateTime() : null)
                .updatedAt(updatedTs != null ? updatedTs.toLocalDateTime() : null)
                .build();
    }
}
