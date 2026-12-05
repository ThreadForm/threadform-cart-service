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
@RequestMapping("/api/account/cart")
public class AccountCartController {

	private final CartService cartService;

	public AccountCartController(CartService cartService) {
		this.cartService = cartService;
	}

	@GetMapping("/{accountId}")
	public CartDocument getCart(@PathVariable String accountId) {
		return cartService.getAccountCart(accountId);
	}

	@PostMapping("/{accountId}/items")
	public ResponseEntity<CartDocument> addItem(
			@PathVariable String accountId,
			@Valid @RequestBody AddCartItemRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(cartService.addAccountItem(accountId, request));
	}

	@PostMapping("/{accountId}/merge")
	public CartDocument mergeGuestCart(
			@PathVariable String accountId,
			@Valid @RequestBody MergeGuestCartRequest request) {
		return cartService.mergeGuestCart(accountId, request.guestId());
	}

	@PatchMapping("/{accountId}/items/{itemId}")
	public CartDocument updateQuantity(
			@PathVariable String accountId,
			@PathVariable String itemId,
			@Valid @RequestBody UpdateCartItemRequest request) {
		return cartService.updateAccountCartQuantity(accountId, itemId, request.quantity());
	}

	@DeleteMapping("/{accountId}/items/{itemId}")
	public CartDocument removeItem(@PathVariable String accountId, @PathVariable String itemId) {
		return cartService.removeAccountCartItem(accountId, itemId);
	}

	@DeleteMapping("/{accountId}")
	public ResponseEntity<Void> clearCart(@PathVariable String accountId) {
		cartService.clearAccountCart(accountId);
		return ResponseEntity.noContent().build();
	}
}
