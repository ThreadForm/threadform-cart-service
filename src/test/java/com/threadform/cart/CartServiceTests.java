package com.threadform.cart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

class CartServiceTests {

	private static final String GUEST_ID = "2f7e4c64-13e7-4a2e-96db-62d81a287f90";
	private static final String GUEST_CART_ID = "guest:" + GUEST_ID;
	private static final String ACCOUNT_ID = "f7fa46b7-e4d6-4e8d-a5a2-63e47d741a25";
	private static final String ACCOUNT_CART_ID = "account:" + ACCOUNT_ID;
	private static final String PRODUCT_ID = "507f1f77bcf86cd799439011";
	private static final String PRODUCT_JSON = """
			{
			  "id": "507f1f77bcf86cd799439011",
			  "name": "Everyday Linen Shirt",
			  "price": 49.99,
			  "currency": "USD",
			  "imageUrl": "/products/linen-shirt.jpg",
			  "sizes": ["XS", "S", "M"],
			  "stockQuantity": 24
			}
			""";

	@Test
	void addItemUsesCatalogProductAndPersistsCart() {
		CartRepository carts = org.mockito.Mockito.mock(CartRepository.class);
		when(carts.findById(GUEST_CART_ID)).thenReturn(Optional.empty());
		when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		RestClient.Builder restClientBuilder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
		RestClient catalogClient = restClientBuilder.baseUrl("http://catalog").build();
		server.expect(requestTo("http://catalog/api/catalog/products/" + PRODUCT_ID))
				.andRespond(withSuccess(PRODUCT_JSON, MediaType.APPLICATION_JSON));
		CartService service = new CartService(carts, catalogClient);

		CartDocument cart = service.addItem(GUEST_ID, new AddCartItemRequest(PRODUCT_ID, "M"));

		assertEquals(GUEST_CART_ID, cart.guestId());
		assertEquals(1, cart.items().size());
		assertEquals("Everyday Linen Shirt", cart.items().get(0).name());
		assertEquals("49.99", cart.items().get(0).price().toPlainString());
		assertEquals("M", cart.items().get(0).size());
		server.verify();
	}

	@Test
	void addItemRejectsSizeNotOfferedByCatalog() {
		CartRepository carts = org.mockito.Mockito.mock(CartRepository.class);
		RestClient.Builder restClientBuilder = RestClient.builder();
		MockRestServiceServer server = MockRestServiceServer.bindTo(restClientBuilder).build();
		RestClient catalogClient = restClientBuilder.baseUrl("http://catalog").build();
		server.expect(requestTo("http://catalog/api/catalog/products/" + PRODUCT_ID))
				.andRespond(withSuccess(PRODUCT_JSON, MediaType.APPLICATION_JSON));
		CartService service = new CartService(carts, catalogClient);

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.addItem(GUEST_ID, new AddCartItemRequest(PRODUCT_ID, "XXL")));

		assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
		verify(carts, never()).save(any());
		server.verify();
	}

	@Test
	void mergeGuestCartCombinesMatchingLinesAndDeletesGuestCart() {
		CartRepository carts = mock(CartRepository.class);
		CartDocument target = new CartDocument(ACCOUNT_CART_ID, List.of(cartItem("target-item", 1)), null);
		CartDocument source = new CartDocument(GUEST_CART_ID, List.of(cartItem("guest-item", 2)), null);
		when(carts.findById(ACCOUNT_CART_ID)).thenReturn(Optional.of(target));
		when(carts.findById(GUEST_CART_ID)).thenReturn(Optional.of(source));
		when(carts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
		CartService service = new CartService(carts, RestClient.create("http://catalog"));

		CartDocument merged = service.mergeGuestCart(ACCOUNT_ID, GUEST_ID);

		assertEquals(3, merged.items().get(0).quantity());
		assertEquals(List.of(GUEST_CART_ID), merged.mergedGuestIds());
		verify(carts).deleteById(GUEST_CART_ID);
	}

	@Test
	void mergeGuestCartRetryDoesNotDuplicatePreviouslyMergedItems() {
		CartRepository carts = mock(CartRepository.class);
		CartDocument target = new CartDocument(ACCOUNT_CART_ID, List.of(cartItem("target-item", 3)), null, List.of(GUEST_CART_ID));
		CartDocument source = new CartDocument(GUEST_CART_ID, List.of(cartItem("guest-item", 2)), null);
		when(carts.findById(ACCOUNT_CART_ID)).thenReturn(Optional.of(target));
		when(carts.findById(GUEST_CART_ID)).thenReturn(Optional.of(source));
		CartService service = new CartService(carts, RestClient.create("http://catalog"));

		CartDocument merged = service.mergeGuestCart(ACCOUNT_ID, GUEST_ID);

		assertEquals(3, merged.items().get(0).quantity());
		verify(carts, never()).save(any());
		verify(carts).deleteById(GUEST_CART_ID);
	}

	@Test
	void mergeGuestCartRejectsQuantityAboveCartLimitWithoutDeletingGuestCart() {
		CartRepository carts = mock(CartRepository.class);
		CartDocument target = new CartDocument(ACCOUNT_CART_ID, List.of(cartItem("target-item", 18)), null);
		CartDocument source = new CartDocument(GUEST_CART_ID, List.of(cartItem("guest-item", 3)), null);
		when(carts.findById(ACCOUNT_CART_ID)).thenReturn(Optional.of(target));
		when(carts.findById(GUEST_CART_ID)).thenReturn(Optional.of(source));
		CartService service = new CartService(carts, RestClient.create("http://catalog"));

		ResponseStatusException exception = assertThrows(
				ResponseStatusException.class,
				() -> service.mergeGuestCart(ACCOUNT_ID, GUEST_ID));

		assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
		verify(carts, never()).save(any());
		verify(carts, never()).deleteById(GUEST_CART_ID);
	}

	@Test
	void guestAndAccountCartsUseSeparateStorageIds() {
		CartRepository carts = mock(CartRepository.class);
		when(carts.findById("guest:" + ACCOUNT_ID))
				.thenReturn(Optional.of(new CartDocument("guest:" + ACCOUNT_ID, List.of(), null)));
		when(carts.findById(ACCOUNT_CART_ID)).thenReturn(Optional.of(new CartDocument(ACCOUNT_CART_ID, List.of(), null)));
		CartService service = new CartService(carts, RestClient.create("http://catalog"));

		assertEquals("guest:" + ACCOUNT_ID, service.getCart(ACCOUNT_ID).guestId());
		assertEquals(ACCOUNT_CART_ID, service.getAccountCart(ACCOUNT_ID).guestId());
	}

	private CartDocument.CartItem cartItem(String id, int quantity) {
		return new CartDocument.CartItem(
				id,
				PRODUCT_ID,
				"Everyday Linen Shirt",
				new java.math.BigDecimal("49.99"),
				"USD",
				"/products/linen-shirt.jpg",
				"M",
				quantity);
	}
}
