package com.mkmateus.inventory_api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mkmateus.inventory_api.entity.PlatformAdmin;
import com.mkmateus.inventory_api.entity.StockEntry;
import com.mkmateus.inventory_api.dto.request.CreateProductRequest;
import com.mkmateus.inventory_api.dto.request.StockEntryRequest;
import com.mkmateus.inventory_api.exception.InsufficientStockException;
import com.mkmateus.inventory_api.repository.PlatformAdminRepository;
import com.mkmateus.inventory_api.service.ProductService;
import com.mkmateus.inventory_api.service.StockEntryService;
import com.mkmateus.inventory_api.tenant.TenantContext;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class InventoryApiApplicationTests {

	@Container
	static PostgreSQLContainer<?> postgres =
			new PostgreSQLContainer<>("postgres:16");

	@DynamicPropertySource
	static void databaseProperties(DynamicPropertyRegistry registry) {
		registry.add("spring.datasource.url", postgres::getJdbcUrl);
		registry.add("spring.datasource.username", postgres::getUsername);
		registry.add("spring.datasource.password", postgres::getPassword);
		registry.add("jwt.secret", () -> "integration-test-secret-that-is-at-least-32-bytes");
	}

	@Autowired
	MockMvc mockMvc;
	@Autowired
	ObjectMapper objectMapper;
	@Autowired
	PlatformAdminRepository platformAdminRepository;
	@Autowired
	PasswordEncoder passwordEncoder;
	@Autowired
	ProductService productService;
	@Autowired
	StockEntryService stockEntryService;

	@BeforeEach
	void ensurePlatformAdmin() {
		if (platformAdminRepository.count() == 0) {
			platformAdminRepository.save(PlatformAdmin.builder()
					.email("platform@example.test")
					.passwordHash(passwordEncoder.encode("VeryStrongPassword!123"))
					.active(true)
					.build());
		}
	}

	@Test
	void contextLoads() {
		org.junit.jupiter.api.Assertions.assertDoesNotThrow(() ->
				mockMvc.perform(get("/v3/api-docs"))
						.andExpect(status().isOk())
						.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme",
								is("bearer")))
						.andExpect(jsonPath("$.paths['/api/auth/login'].post.security",
								org.hamcrest.Matchers.hasSize(0))));
	}

	@Test
	void securityTenantIsolationAndProvisioningFlow() throws Exception {
		String platformToken = loginPlatform();
		String firstTenant = "integration-" + java.util.UUID.randomUUID().toString().substring(0, 8);
		String secondTenant = "integration-" + java.util.UUID.randomUUID().toString().substring(0, 8);

		createTenant(firstTenant, platformToken);
		createTenant(secondTenant, platformToken);
		createTenantUser(firstTenant, "admin-" + firstTenant + "@example.test",
				"TENANT_ADMIN", platformToken);
		createTenantUser(firstTenant, "operator-" + firstTenant + "@example.test",
				"OPERATOR", platformToken);
		createTenantUser(secondTenant, "admin-" + secondTenant + "@example.test",
				"TENANT_ADMIN", platformToken);

		String firstAdminToken = loginTenant(firstTenant,
				"admin-" + firstTenant + "@example.test", "TENANT_PASSWORD");
		String operatorToken = loginTenant(firstTenant,
				"operator-" + firstTenant + "@example.test", "TENANT_PASSWORD");
		String secondAdminToken = loginTenant(secondTenant,
				"admin-" + secondTenant + "@example.test", "TENANT_PASSWORD");

		String categoryJson = mockMvc.perform(post("/api/categories")
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Isolated category","description":"tenant one"}
								"""))
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andReturn().getResponse().getContentAsString();
		String categoryId = objectMapper.readTree(categoryJson).get("id").asText();

		String productJson = mockMvc.perform(post("/api/products")
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(java.util.Map.of(
								"name", "Test stock item", "price", 2.50,
								"quantity", 3, "categoryId", categoryId))))
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andReturn().getResponse().getContentAsString();
		String productId = objectMapper.readTree(productJson).get("id").asText();

		mockMvc.perform(post("/api/products/{id}/stock", productId)
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"type":"OUT","quantity":4,"reason":"exceeds stock"}
								"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status", is(409)));

		mockMvc.perform(post("/api/products/{id}/stock", productId)
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"type":"IN","quantity":2,"reason":"restock"}
								"""))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/products/{id}/stock?type=IN", productId)
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content", org.hamcrest.Matchers.hasSize(1)));

		mockMvc.perform(get("/api/categories")
						.header("X-Tenant-ID", secondTenant)
						.header("Authorization", "Bearer " + secondAdminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(0)));

		mockMvc.perform(delete("/api/categories/{id}", categoryId)
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.status", is(409)));

		mockMvc.perform(delete("/api/categories/{id}", categoryId)
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + operatorToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status", is(403)));

		mockMvc.perform(get("/api/categories")
						.header("X-Tenant-ID", secondTenant)
						.header("Authorization", "Bearer " + firstAdminToken))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status", is(403)));

		mockMvc.perform(get("/api/categories"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)));

		mockMvc.perform(get("/api/categories")
						.header("X-Tenant-ID", "unknown-tenant"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status", is(401)));

		mockMvc.perform(get("/api/tenants")
						.header("Authorization", "Bearer " + platformToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(
						org.hamcrest.Matchers.greaterThanOrEqualTo(2))));

		mockMvc.perform(post("/api/tenants")
						.header("Authorization", "Bearer " + firstAdminToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"Not allowed","slug":"not-allowed"}
								"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.status", is(403)));

		mockMvc.perform(get("/api/categories/not-a-uuid")
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)));

		mockMvc.perform(get("/api/products?size=500")
						.header("X-Tenant-ID", firstTenant)
						.header("Authorization", "Bearer " + firstAdminToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.size", is(100)));
	}

	@Test
	void simultaneousStockExitsCannotOversell() throws Exception {
		String platformToken = loginPlatform();
		String tenantSlug = "concurrency-" + java.util.UUID.randomUUID().toString().substring(0, 8);
		String tenantJson = mockMvc.perform(post("/api/tenants")
						.header("Authorization", "Bearer " + platformToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(
								java.util.Map.of("name", "Concurrency test", "slug", tenantSlug))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String schemaName = objectMapper.readTree(tenantJson).get("schemaName").asText();

		TenantContext.setTenant(schemaName);
		var product = productService.create(new CreateProductRequest(
				"Concurrent stock", null, new BigDecimal("5.00"), 5, null));
		TenantContext.clear();

		CountDownLatch start = new CountDownLatch(1);
		AtomicInteger successfulExits = new AtomicInteger();
		AtomicInteger rejectedExits = new AtomicInteger();
		var executor = Executors.newFixedThreadPool(2);
		try {
			var attempts = java.util.stream.IntStream.range(0, 2)
					.mapToObj(index -> executor.submit(() -> {
						try {
							start.await();
							TenantContext.setTenant(schemaName);
							stockEntryService.register(product.id(),
									new StockEntryRequest(StockEntry.Type.OUT, 4, "concurrent"));
							successfulExits.incrementAndGet();
						} catch (InsufficientStockException expected) {
							rejectedExits.incrementAndGet();
						} catch (InterruptedException interrupted) {
							Thread.currentThread().interrupt();
							throw new IllegalStateException(interrupted);
						} finally {
							TenantContext.clear();
						}
					}))
					.toList();
			start.countDown();
			for (var attempt : attempts) {
				attempt.get(10, TimeUnit.SECONDS);
			}
		} finally {
			executor.shutdownNow();
		}

		org.junit.jupiter.api.Assertions.assertEquals(1, successfulExits.get());
		org.junit.jupiter.api.Assertions.assertEquals(1, rejectedExits.get());
	}

	private String loginPlatform() throws Exception {
		String result = mockMvc.perform(post("/api/auth/platform/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"platform@example.test","password":"VeryStrongPassword!123"}
								"""))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return objectMapper.readTree(result).get("token").asText();
	}

	private void createTenant(String slug, String token) throws Exception {
		mockMvc.perform(post("/api/tenants")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(
								java.util.Map.of("name", "Integration tenant", "slug", slug))))
				.andExpect(status().isCreated());
	}

	private void createTenantUser(
			String tenant, String email, String role, String token) throws Exception {
		mockMvc.perform(post("/api/tenants/{tenant}/users", tenant)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(java.util.Map.of(
								"email", email, "password", "TENANT_PASSWORD", "role", role))))
				.andExpect(status().isCreated());
	}

	private String loginTenant(String tenant, String email, String password) throws Exception {
		String result = mockMvc.perform(post("/api/auth/login")
						.header("X-Tenant-ID", tenant)
						.contentType(MediaType.APPLICATION_JSON)
						.content(objectMapper.writeValueAsString(
								java.util.Map.of("email", email, "password", password))))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		JsonNode response = objectMapper.readTree(result);
		return response.get("token").asText();
	}
}
