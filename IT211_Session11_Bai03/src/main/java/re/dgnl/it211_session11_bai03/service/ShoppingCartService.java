package re.dgnl.it211_session11_bai03.service;

import re.dgnl.it211_session11_bai03.model.entity.CartItem;
import re.dgnl.it211_session11_bai03.model.entity.Product;
import re.dgnl.it211_session11_bai03.model.entity.ShoppingCart;

import java.util.ArrayList;
import java.util.Optional;

public class ShoppingCartService {

    private final ProductRepository productRepository;
    private final CartRepository cartRepository;

    public ShoppingCartService(ProductRepository productRepository, CartRepository cartRepository) {
        this.productRepository = productRepository;
        this.cartRepository = cartRepository;
    }
    public ShoppingCart addProductToCart(String userId, String productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be a positive integer");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        if (product.getStockQuantity() < quantity) {
            throw new IllegalStateException("Not enough stock available");
        }

        // Nếu giỏ hàng chưa tồn tại -> Tự động tạo mới
        ShoppingCart cart = cartRepository.findByUserId(userId)
                .orElseGet(() -> ShoppingCart.builder()
                        .cartId("CART_" + userId)
                        .userId(userId)
                        .items(new ArrayList<>())
                        .build());

        Optional<CartItem> existingItem = cart.getItems().stream()
                .filter(item -> item.getProductId().equals(productId))
                .findFirst();

        if (existingItem.isPresent()) {
            int targetQuantity = existingItem.get().getQuantity() + quantity;
            if (product.getStockQuantity() < targetQuantity) {
                throw new IllegalStateException("Total quantity exceeds available stock");
            }
            existingItem.get().setQuantity(targetQuantity);
            existingItem.get().setPriceAtCurrent(product.getPrice()); // Áp dụng giá hiện hành
        } else {
            cart.getItems().add(CartItem.builder()
                    .productId(productId)
                    .quantity(quantity)
                    .priceAtCurrent(product.getPrice())
                    .build());
        }

        cart.recalculateTotal();
        return cartRepository.save(cart);
    }

    public ShoppingCart updateProductQuantity(String userId, String productId, int newQuantity) {
        if (newQuantity <= 0) {
            throw new IllegalArgumentException("Quantity must be a positive integer");
        }

        ShoppingCart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Cart not found"));

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));
        if (product.getStockQuantity() < newQuantity) {
            throw new IllegalStateException("Requested quantity exceeds available stock");
        }

        CartItem item = cart.getItems().stream()
                .filter(i -> i.getProductId().equals(productId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Item not found in cart"));

        item.setQuantity(newQuantity);
        item.setPriceAtCurrent(product.getPrice());
        cart.recalculateTotal();
        return cartRepository.save(cart);
    }

    // 3. Xóa sản phẩm khỏi giỏ hàng
    public ShoppingCart removeProductFromCart(String userId, String productId) {
        ShoppingCart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> new IllegalArgumentException("Cart not found"));

        boolean itemExists = cart.getItems().stream().anyMatch(i -> i.getProductId().equals(productId));
        if (!itemExists) {
            throw new IllegalArgumentException("Item not found in cart");
        }

        cart.getItems().removeIf(item -> item.getProductId().equals(productId));

        cart.recalculateTotal();
        return cartRepository.save(cart);
    }

    public interface ProductRepository {
        Optional<Product> findById(String id);
    }

    public interface CartRepository {
        Optional<ShoppingCart> findByUserId(String userId);
        ShoppingCart save(ShoppingCart cart);
    }
}