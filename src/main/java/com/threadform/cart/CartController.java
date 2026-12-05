package com.threadform.cart;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
public class CartController {

	private final CartService cartService;

	public CartController(CartService cartService) {
		this.cartService = cartService;
	}

	@GetMapping("/{guestId}")
	public CartDocument getCart(@PathVariable String guestId) {
		return cartService.getCart(guestId);
	}

	@PostMapping("/{guestId}/items")
	public ResponseEntity<CartDocument> addItem(
			@PathVariable String guestId,
			@Valid @RequestBody AddCartItemRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(cartService.addItem(guestId, request));
	}

	@PatchMapping("/{guestId}/items/{itemId}")
	public CartDocument updateQuantity(
			@PathVariable String guestId,
			@PathVariable String itemId,
			@Valid @RequestBody UpdateCartItemRequest request) {
		return cartService.updateQuantity(guestId, itemId, request.quantity());
	}

	@DeleteMapping("/{guestId}/items/{itemId}")
	public CartDocument removeItem(@PathVariable String guestId, @PathVariable String itemId) {
		return cartService.removeItem(guestId, itemId);
	}

	@DeleteMapping("/{guestId}")
	public ResponseEntity<Void> clearCart(@PathVariable String guestId) {
		cartService.clearCart(guestId);
		return ResponseEntity.noContent().build();
	}
}
