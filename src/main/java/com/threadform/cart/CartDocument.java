package com.threadform.cart;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("carts")
public record CartDocument(
		@Id String guestId,
		List<CartItem> items,
		Instant updatedAt,
		@JsonIgnore List<String> mergedGuestIds) {

	public CartDocument(String guestId, List<CartItem> items, Instant updatedAt) {
		this(guestId, items, updatedAt, List.of());
	}

	public CartDocument {
		items = List.copyOf(items);
		mergedGuestIds = mergedGuestIds == null ? List.of() : List.copyOf(mergedGuestIds);
	}

	public record CartItem(
			String id,
			String productId,
			String name,
			BigDecimal price,
			String currency,
			String imageUrl,
			String size,
			int quantity) {
	}
}
