package com.threadform.cart;

import jakarta.validation.constraints.NotBlank;

public record AddCartItemRequest(
		@NotBlank String productId,
		@NotBlank String size) {
}
