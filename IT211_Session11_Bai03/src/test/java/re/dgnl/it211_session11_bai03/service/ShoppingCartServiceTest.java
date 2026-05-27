package re.dgnl.it211_session11_bai03.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import re.dgnl.it211_session11_bai03.model.entity.CartItem;
import re.dgnl.it211_session11_bai03.model.entity.Product;
import re.dgnl.it211_session11_bai03.model.entity.ShoppingCart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ShoppingCartServiceTest {

    @Mock
    private ShoppingCartService.ProductRepository productRepository;
    @Mock
    private ShoppingCartService.CartRepository cartRepository;

    private ShoppingCartService cartService;

    @Captor
    private ArgumentCaptor<ShoppingCart> cartCaptor;

    @BeforeEach
    void setUp() {
        cartService = new ShoppingCartService(productRepository, cartRepository);
    }

    @Test
    @DisplayName("Test 1: Thêm sản phẩm thành công vào giỏ hàng có sẵn (Happy Path)")
    void testAddProductToExistingCartSuccess() {
        Product mockProduct = Product.builder().id("P001").name("Laptop").price(20000.0).stockQuantity(10).build();
        ShoppingCart existingCart = ShoppingCart.builder().cartId("CART_01").userId("USER_01").items(new ArrayList<>()).build();

        when(productRepository.findById("P001")).thenReturn(Optional.of(mockProduct));
        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(existingCart));
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ShoppingCart result = cartService.addProductToCart("USER_01", "P001", 2);

        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart savedCart = cartCaptor.getValue();

        assertThat(savedCart.getItems()).hasSize(1);
        assertThat(savedCart.getItems().get(0).getQuantity()).isEqualTo(2);
        assertThat(savedCart.getTotalAmount()).isEqualTo(40000.0);
    }

    @Test
    @DisplayName("Test 2: Tự động tạo giỏ hàng mới khi không tìm thấy giỏ cũ")
    void testAutoCreateNewCartWhenNotFound() {
        Product mockProduct = Product.builder().id("P001").price(500.0).stockQuantity(50).build();

        when(productRepository.findById("P001")).thenReturn(Optional.of(mockProduct));
        when(cartRepository.findByUserId("USER_NEW")).thenReturn(Optional.empty());
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.addProductToCart("USER_NEW", "P001", 1);

        verify(cartRepository).save(cartCaptor.capture());
        assertThat(cartCaptor.getValue().getUserId()).isEqualTo("USER_NEW");
        assertThat(cartCaptor.getValue().getItems()).hasSize(1);
    }

    @Test
    @DisplayName("Test 3: Thêm thất bại do số lượng <= 0")
    void testAddProductWithNegativeQuantity() {
        assertThatThrownBy(() -> cartService.addProductToCart("USER_01", "P001", -5))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Quantity must be a positive integer");

        verify(cartRepository, never()).save(any(ShoppingCart.class));
    }

    @Test
    @DisplayName("Test 4: Thêm thất bại do vượt quá tồn kho hiện tại")
    void testAddProductExceedsStock() {
        Product mockProduct = Product.builder().id("P001").stockQuantity(3).build();
        when(productRepository.findById("P001")).thenReturn(Optional.of(mockProduct));

        assertThatThrownBy(() -> cartService.addProductToCart("USER_01", "P001", 5))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Not enough stock available");
    }

    @Test
    @DisplayName("Test 5: Cập nhật số lượng thành công và áp dụng giá bán hiện hành")
    void testUpdateQuantitySuccessWithLatestPrice() {
        Product latestProductPrice = Product.builder().id("P001").price(1200.0).stockQuantity(20).build();

        List<CartItem> items = new ArrayList<>();
        items.add(CartItem.builder().productId("P001").quantity(1).priceAtCurrent(1000.0).build());
        ShoppingCart existingCart = ShoppingCart.builder().cartId("CART_01").userId("USER_01").items(items).build();

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(existingCart));
        when(productRepository.findById("P001")).thenReturn(Optional.of(latestProductPrice));
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.updateProductQuantity("USER_01", "P001", 3);

        verify(cartRepository).save(cartCaptor.capture());
        ShoppingCart savedCart = cartCaptor.getValue();
        assertThat(savedCart.getItems().get(0).getQuantity()).isEqualTo(3);
        assertThat(savedCart.getItems().get(0).getPriceAtCurrent()).isEqualTo(1200.0); // Cập nhật sang giá mới 1200
        assertThat(savedCart.getTotalAmount()).isEqualTo(3600.0);
    }

    @Test
    @DisplayName("Test 6: Cập nhật thất bại do người dùng khác mua hết hàng làm giảm kho (Kịch bản Phần 1)")
    void testUpdateQuantityFailedDueToConcurrencyStockReduction() {
        Product currentProductState = Product.builder().id("P001").price(5000.0).stockQuantity(5).build();

        List<CartItem> items = new ArrayList<>();
        items.add(CartItem.builder().productId("P001").quantity(5).priceAtCurrent(5000.0).build());
        ShoppingCart existingCartA = ShoppingCart.builder().cartId("CART_A").userId("USER_A").items(items).build();

        when(cartRepository.findByUserId("USER_A")).thenReturn(Optional.of(existingCartA));
        when(productRepository.findById("P001")).thenReturn(Optional.of(currentProductState));

        // Người A muốn tăng lên 7 trong khi kho thực tế hiện tại sau khi bị mua mất chỉ còn lại 5
        assertThatThrownBy(() -> cartService.updateProductQuantity("USER_A", "P001", 7))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Requested quantity exceeds available stock");

        verify(cartRepository, never()).save(any(ShoppingCart.class));
    }

    @Test
    @DisplayName("Test 7: Xóa sản phẩm ra khỏi giỏ hàng thành công (Happy Path)")
    void testRemoveProductFromCartSuccess() {
        List<CartItem> items = new ArrayList<>();
        items.add(CartItem.builder().productId("P001").quantity(2).priceAtCurrent(100.0).build());
        ShoppingCart existingCart = ShoppingCart.builder().cartId("CART_01").userId("USER_01").items(items).build();

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(existingCart));
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.removeProductFromCart("USER_01", "P001");

        verify(cartRepository).save(cartCaptor.capture());
        assertThat(cartCaptor.getValue().getItems()).isEmpty();
        assertThat(cartCaptor.getValue().getTotalAmount()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Test 8: Xóa thành công sản phẩm trong giỏ dù đã bị gỡ khỏi hệ thống")
    void testRemoveProductThatWasDeletedFromSystem() {
        List<CartItem> items = new ArrayList<>();
        items.add(CartItem.builder().productId("POLD").quantity(1).priceAtCurrent(500.0).build());
        ShoppingCart existingCart = ShoppingCart.builder().cartId("CART_01").userId("USER_01").items(items).build();

        when(cartRepository.findByUserId("USER_01")).thenReturn(Optional.of(existingCart));
        when(cartRepository.save(any(ShoppingCart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        cartService.removeProductFromCart("USER_01", "POLD");

        verify(cartRepository).save(cartCaptor.capture());
        assertThat(cartCaptor.getValue().getItems()).isEmpty();
    }
}