package com.threadform.cart;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CartService {

	private final CartRepository carts;
	private final RestClient catalogClient;

	@Autowired
	public CartService(
			CartRepository carts,
			@Value("${threadform.services.catalog-url}") String catalogUrl) {
		this(carts, RestClient.create(catalogUrl));
	}

	CartService(CartRepository carts, RestClient catalogClient) {
		this.carts = carts;
		this.catalogClient = catalogClient;
	}

	public CartDocument getCart(String guestId) {
		return getCartById(guestCartId(guestId));
	}

	public CartDocument getAccountCart(String accountId) {
		return getCartById(accountCartId(accountId));
	}

	private CartDocument getCartById(String id) {
		return carts.findById(id).orElseGet(() -> emptyCart(id));
	}

	public CartDocument addItem(String guestId, AddCartItemRequest request) {
		return addItemToCart(guestCartId(guestId), request);
	}

	public CartDocument addAccountItem(String accountId, AddCartItemRequest request) {
		return addItemToCart(accountCartId(accountId), request);
	}

	private CartDocument addItemToCart(String id, AddCartItemRequest request) {
		CatalogProduct product = getProduct(request.productId());
		if (!product.sizes().contains(request.size())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a size offered for this product.");
		}
		if (product.stockQuantity() < 1) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "This product is out of stock.");
		}

		CartDocument current = carts.findById(id).orElseGet(() -> emptyCart(id));
		List<CartDocument.CartItem> items = new ArrayList<>(current.items());
		int itemIndex = findItem(items, product.id(), request.size());
		if (itemIndex >= 0) {
			CartDocument.CartItem existing = items.get(itemIndex);
			if (existing.quantity() >= 20) {
				throw new ResponseStatusException(HttpStatus.CONFLICT, "A cart line cannot exceed 20 items.");
			}
			items.set(itemIndex, withQuantity(existing, existing.quantity() + 1));
		}
		else {
			items.add(new CartDocument.CartItem(
					UUID.randomUUID().toString(),
					product.id(),
					product.name(),
					product.price(),
					product.currency(),
					product.imageUrl(),
					request.size(),
					1));
		}
		return carts.save(new CartDocument(id, items, Instant.now(), current.mergedGuestIds()));
	}

	public CartDocument updateQuantity(String guestId, String itemId, int quantity) {
		return updateCartQuantity(guestCartId(guestId), itemId, quantity);
	}

	public CartDocument updateAccountCartQuantity(String accountId, String itemId, int quantity) {
		return updateCartQuantity(accountCartId(accountId), itemId, quantity);
	}

	private CartDocument updateCartQuantity(String id, String itemId, int quantity) {
		if (quantity < 1 || quantity > 20) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be between 1 and 20.");
		}
		CartDocument current = carts.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart not found."));
		List<CartDocument.CartItem> items = new ArrayList<>(current.items());
		int itemIndex = findItemById(items, itemId);
		if (itemIndex < 0) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found.");
		}
		items.set(itemIndex, withQuantity(items.get(itemIndex), quantity));
		return carts.save(new CartDocument(id, items, Instant.now(), current.mergedGuestIds()));
	}

	public CartDocument removeItem(String guestId, String itemId) {
		return removeCartItem(guestCartId(guestId), itemId);
	}

	public CartDocument removeAccountCartItem(String accountId, String itemId) {
		return removeCartItem(accountCartId(accountId), itemId);
	}

	private CartDocument removeCartItem(String id, String itemId) {
		CartDocument current = carts.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart not found."));
		List<CartDocument.CartItem> items = new ArrayList<>(current.items());
		if (!items.removeIf(item -> item.id().equals(itemId))) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found.");
		}
		return carts.save(new CartDocument(id, items, Instant.now(), current.mergedGuestIds()));
	}

	public CartDocument mergeGuestCart(String accountId, String guestId) {
		String account = accountCartId(accountId);
		String guestCart = guestCartId(guestId);
		CartDocument target = carts.findById(account).orElseGet(() -> emptyCart(account));
		CartDocument source = carts.findById(guestCart).orElse(null);
		if (source == null || source.items().isEmpty()) {
			if (source != null) {
				carts.deleteById(guestCart);
			}
			return target;
		}
		if (target.mergedGuestIds().contains(guestCart)) {
			carts.deleteById(guestCart);
			return target;
		}

		List<CartDocument.CartItem> items = new ArrayList<>(target.items());
		for (CartDocument.CartItem sourceItem : source.items()) {
			int itemIndex = findItem(items, sourceItem.productId(), sourceItem.size());
			if (itemIndex < 0) {
				items.add(new CartDocument.CartItem(
						UUID.randomUUID().toString(),
						sourceItem.productId(),
						sourceItem.name(),
						sourceItem.price(),
						sourceItem.currency(),
						sourceItem.imageUrl(),
						sourceItem.size(),
						sourceItem.quantity()));
				continue;
			}

			CartDocument.CartItem existing = items.get(itemIndex);
			int mergedQuantity = existing.quantity() + sourceItem.quantity();
			if (mergedQuantity > 20) {
				throw new ResponseStatusException(
						HttpStatus.CONFLICT,
						"Guest bag cannot be merged because a cart line would exceed 20 items.");
			}
			items.set(itemIndex, withQuantity(existing, mergedQuantity));
		}

		List<String> mergedGuestIds = new ArrayList<>(target.mergedGuestIds());
		mergedGuestIds.add(guestCart);
		CartDocument merged = carts.save(new CartDocument(account, items, Instant.now(), mergedGuestIds));
		carts.deleteById(guestCart);
		return merged;
	}

	public void clearCart(String guestId) {
		carts.deleteById(guestCartId(guestId));
	}

	public void clearAccountCart(String accountId) {
		carts.deleteById(accountCartId(accountId));
	}

	private CatalogProduct getProduct(String productId) {
		try {
			CatalogProduct product = catalogClient.get()
					.uri("/api/catalog/products/{id}", productId)
					.retrieve()
					.body(CatalogProduct.class);
			if (product == null || product.id() == null) {
				throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalog returned an invalid product.");
			}
			return product;
		}
		catch (HttpClientErrorException.NotFound exception) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.", exception);
		}
		catch (RestClientException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalog service is unavailable.", exception);
		}
	}

	private CartDocument emptyCart(String guestId) {
		return new CartDocument(guestId, List.of(), Instant.now());
	}

	private String validateGuestId(String guestId) {
		return validateUuid(guestId, "Guest ID");
	}

	private String validateUuid(String value, String label) {
		try {
			UUID parsed = UUID.fromString(value);
			if (!parsed.toString().equalsIgnoreCase(value)) {
				throw new IllegalArgumentException();
			}
			return parsed.toString();
		}
		catch (IllegalArgumentException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " must be a UUID.");
		}
	}

	private String accountCartId(String accountId) {
		return "account:" + validateUuid(accountId, "Account ID");
	}

	private String guestCartId(String guestId) {
		return "guest:" + validateGuestId(guestId);
	}

	private int findItem(List<CartDocument.CartItem> items, String productId, String size) {
		for (int index = 0; index < items.size(); index++) {
			CartDocument.CartItem item = items.get(index);
			if (item.productId().equals(productId) && item.size().equals(size)) {
				return index;
			}
		}
		return -1;
	}

	private int findItemById(List<CartDocument.CartItem> items, String itemId) {
		for (int index = 0; index < items.size(); index++) {
			if (items.get(index).id().equals(itemId)) {
				return index;
			}
		}
		return -1;
	}

	private CartDocument.CartItem withQuantity(CartDocument.CartItem item, int quantity) {
		return new CartDocument.CartItem(
				item.id(),
				item.productId(),
				item.name(),
				item.price(),
				item.currency(),
				item.imageUrl(),
				item.size(),
				quantity);
	}

	private record CatalogProduct(
			String id,
			String name,
			BigDecimal price,
			String currency,
			String imageUrl,
			List<String> sizes,
			int stockQuantity) {
	}
}
