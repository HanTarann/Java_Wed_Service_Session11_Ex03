package re.dgnl.it211_session11_bai03.model.entity;

import lombok.*;
import re.dgnl.it211_session11_bai03.model.entity.CartItem;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ShoppingCart {
    private String cartId;
    private String userId;
    private List<CartItem> items = new ArrayList<>();
    private double totalAmount;

    public ShoppingCart(String cartId, String userId) {
        this.cartId = cartId;
        this.userId = userId;
    }

    public void recalculateTotal() {
        this.totalAmount = items.stream()
                .mapToDouble(item -> item.getQuantity() * item.getPriceAtCurrent())
                .sum();
    }
}