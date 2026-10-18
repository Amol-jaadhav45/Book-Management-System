/**
 * 📚 BookStore - Global JavaScript Utilities
 * Shared functions used across all pages:
 * - API calls
 * - Toast notifications
 * - Cart badge
 * - Auth state
 * - Utility helpers
 */

// ── API Base URL ──────────────────────────────────────────────
const API = {
    base: '/api',

    // Books
    books: '/api/books',
    search: '/api/books/search',
    filter: '/api/books/filter',
    featured: '/api/books/featured',
    newArrivals: '/api/books/new-arrivals',
    bestsellers: '/api/books/bestsellers',
    topRated: '/api/books/top-rated',
    genres: '/api/books/genres',

    // Cart
    cart: '/api/cart',
    cartAdd: '/api/cart/add',
    cartUpdate: '/api/cart/update',
    cartRemove: '/api/cart/remove',
    cartClear: '/api/cart/clear',

    // Orders
    orders: '/api/orders',
    placeOrder: '/api/orders/place',

    // Auth
    register: '/api/auth/register',
    login: '/api/auth/login',
    logout: '/api/auth/logout',
    me: '/api/auth/me',
};

// ── HTTP Helper ───────────────────────────────────────────────
async function apiFetch(url, options = {}) {
    try {
        const defaultHeaders = { 'Content-Type': 'application/json' };
        const response = await fetch(url, {
            ...options,
            headers: { ...defaultHeaders, ...options.headers },
            credentials: 'include', // Send session cookies
        });

        if (!response.ok) {
            const err = await response.json().catch(() => ({ error: response.statusText }));
            throw new Error(err.error || 'Request failed');
        }

        const text = await response.text();
        return text ? JSON.parse(text) : {};
    } catch (error) {
        console.error('API Error:', error);
        throw error;
    }
}

// ── Toast Notification System ─────────────────────────────────
function showToast(message, type = 'info', duration = 3500) {
    let container = document.querySelector('.toast-container');
    if (!container) {
        container = document.createElement('div');
        container.className = 'toast-container';
        document.body.appendChild(container);
    }

    const icons = { success: '✅', error: '❌', info: 'ℹ️', warning: '⚠️' };

    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.innerHTML = `
    <span class="toast-icon">${icons[type] || icons.info}</span>
    <span class="toast-message">${message}</span>
    <span class="toast-close" onclick="this.parentElement.remove()">✕</span>
  `;

    container.appendChild(toast);

    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateX(40px)';
        toast.style.transition = 'all 0.3s ease';
        setTimeout(() => toast.remove(), 300);
    }, duration);
}

// ── Star Rating Renderer ──────────────────────────────────────
function renderStars(rating, maxStars = 5) {
    let stars = '';
    const full = Math.floor(rating);
    const half = rating % 1 >= 0.5 ? 1 : 0;
    const empty = maxStars - full - half;

    stars += '★'.repeat(full);
    if (half) stars += '⯨'; // half star fallback
    stars += '☆'.repeat(empty);
    return `<span class="stars">${stars}</span>`;
}

// ── Price Formatter ────────────────────────────────────────────
function formatPrice(price) {
    return new Intl.NumberFormat('en-IN', {
        style: 'currency',
        currency: 'INR',
        minimumFractionDigits: 0,
    }).format(price);
}

// ── Book Card HTML Builder ─────────────────────────────────────
function buildBookCard(book) {
    const discount = book.discountedPrice
        ? Math.round((1 - book.discountedPrice / book.price) * 100)
        : 0;
    const effectivePrice = book.discountedPrice || book.price;

    let badge = '';
    if (book.bestSeller) badge = `<span class="book-badge badge-bestseller">🏆 Bestseller</span>`;
    else if (book.newArrival) badge = `<span class="book-badge badge-new">✨ New</span>`;
    else if (discount > 0) badge = `<span class="book-badge badge-sale">🔥 ${discount}% Off</span>`;

    const wishlistActive = isInWishlist(book.id) ? 'active' : '';

    return `
    <div class="book-card" onclick="goToBook(${book.id})">
      <div class="book-cover">
        <img
          src="${book.coverImageUrl || `https://via.placeholder.com/300x400/1E1E2E/7C3AED?text=${encodeURIComponent(book.title)}`}"
          alt="${book.title}"
          loading="lazy"
          onerror="this.src='https://via.placeholder.com/300x400/1E1E2E/7C3AED?text=📚'"
        />
        ${badge}
        <button
          class="book-wishlist-btn ${wishlistActive}"
          onclick="event.stopPropagation(); toggleWishlist(${book.id}, this)"
          title="Wishlist"
        >♡</button>
        <div class="book-overlay">
          <button class="btn btn-primary btn-sm" style="flex:1"
            onclick="event.stopPropagation(); addToCart(${book.id})">
            🛒 Add to Cart
          </button>
          <button class="btn btn-ghost btn-sm"
            onclick="event.stopPropagation(); goToBook(${book.id})">
            👁
          </button>
        </div>
      </div>
      <div class="book-info">
        <div class="book-genre">${book.genre || 'General'}</div>
        <div class="book-title">${book.title}</div>
        <div class="book-author">by ${book.author}</div>
        <div class="book-rating">
          ${renderStars(book.rating)}
          <span class="rating-count">(${book.reviewCount?.toLocaleString() || 0})</span>
        </div>
        <div class="book-price">
          <span class="price-current">${formatPrice(effectivePrice)}</span>
          ${book.discountedPrice ? `
            <span class="price-original">${formatPrice(book.price)}</span>
            <span class="price-discount">${discount}% off</span>
          ` : ''}
        </div>
      </div>
    </div>
  `;
}

// ── Navigation ─────────────────────────────────────────────────
function goToBook(id) {
    window.location.href = `/book-detail.html?id=${id}`;
}

// ── Cart Operations ────────────────────────────────────────────
async function addToCart(bookId, qty = 1) {
    try {
        const data = await apiFetch(API.cartAdd, {
            method: 'POST',
            body: JSON.stringify({ bookId, quantity: qty }),
        });
        showToast('Added to cart! 🛒', 'success');
        updateCartBadge(data.totalItems);
    } catch (e) {
        if (e.message.includes('401') || e.message.toLowerCase().includes('login')) {
            showToast('Please login to add to cart', 'error');
            setTimeout(() => window.location.href = '/login.html', 1500);
        } else {
            showToast(e.message, 'error');
        }
    }
}

async function updateCartBadge() {
    try {
        const data = await apiFetch(API.cart);
        const badge = document.querySelector('.cart-badge');
        if (badge) badge.textContent = data.totalItems || 0;
    } catch { /* not logged in */ }
}

// ── Wishlist (localStorage-backed for demo) ────────────────────
function getWishlist() {
    return JSON.parse(localStorage.getItem('wishlist') || '[]');
}

function isInWishlist(bookId) {
    return getWishlist().includes(bookId);
}

function toggleWishlist(bookId, btn) {
    const wishlist = getWishlist();
    const idx = wishlist.indexOf(bookId);
    if (idx === -1) {
        wishlist.push(bookId);
        btn.classList.add('active');
        btn.textContent = '♥';
        showToast('Added to wishlist ♥', 'success');
    } else {
        wishlist.splice(idx, 1);
        btn.classList.remove('active');
        btn.textContent = '♡';
        showToast('Removed from wishlist', 'info');
    }
    localStorage.setItem('wishlist', JSON.stringify(wishlist));
    updateWishlistBadge();
}

function updateWishlistBadge() {
    const badge = document.querySelector('.wishlist-badge');
    if (badge) badge.textContent = getWishlist().length;
}

// ── Auth State ─────────────────────────────────────────────────
let currentUser = null;

async function loadAuthState() {
    try {
        currentUser = await apiFetch(API.me);
        updateNavForLoggedInUser();
    } catch {
        currentUser = null;
        updateNavForGuest();
    }
}

function updateNavForLoggedInUser() {
    const loginLink = document.getElementById('nav-login');
    const userMenu = document.getElementById('nav-user');
    if (loginLink) loginLink.style.display = 'none';
    if (userMenu) {
        userMenu.style.display = 'flex';
        const nameEl = document.getElementById('nav-user-name');
        if (nameEl && currentUser) nameEl.textContent = currentUser.name.split(' ')[0];
    }
}

function updateNavForGuest() {
    const loginLink = document.getElementById('nav-login');
    const userMenu = document.getElementById('nav-user');
    if (loginLink) loginLink.style.display = 'flex';
    if (userMenu) userMenu.style.display = 'none';
}

async function logout() {
    try {
        await fetch(API.logout, { method: 'POST', credentials: 'include' });
        currentUser = null;
        showToast('Logged out successfully', 'info');
        setTimeout(() => window.location.href = '/', 1000);
    } catch (e) {
        showToast('Logout failed', 'error');
    }
}

// ── Skeleton Loader ────────────────────────────────────────────
function renderSkeletons(container, count = 8) {
    container.innerHTML = Array(count).fill(`
    <div class="book-card">
      <div class="book-cover skeleton" style="aspect-ratio:3/4"></div>
      <div class="book-info">
        <div class="skeleton" style="height:12px;width:60%;margin-bottom:8px"></div>
        <div class="skeleton" style="height:16px;width:90%;margin-bottom:6px"></div>
        <div class="skeleton" style="height:12px;width:70%;margin-bottom:10px"></div>
        <div class="skeleton" style="height:20px;width:50%"></div>
      </div>
    </div>
  `).join('');
}

// ── Date Formatter ─────────────────────────────────────────────
function formatDate(dateStr) {
    return new Date(dateStr).toLocaleDateString('en-IN', {
        day: 'numeric', month: 'short', year: 'numeric'
    });
}

// ── On DOM Ready ───────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
    loadAuthState();
    updateCartBadge();
    updateWishlistBadge();

    // Search bar handler (in navbar)
    const searchInput = document.getElementById('navbar-search');
    if (searchInput) {
        searchInput.addEventListener('keydown', e => {
            if (e.key === 'Enter' && searchInput.value.trim()) {
                window.location.href = `/shop.html?q=${encodeURIComponent(searchInput.value.trim())}`;
            }
        });
    }
});
