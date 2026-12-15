package com.example.inter_service;

import com.example.intern_service.InterServiceApplication;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = InterServiceApplication.class, properties = "spring.mongodb.uri=mongodb://localhost:27017/intern_test")
@AutoConfigureMockMvc
class InterServiceApplicationTests {
	@Autowired
	private MockMvc mockMvc;

	@Value("${app.jwt.secret}")
	private String jwtSecret;

	@Test
	void contextLoads() {
	}

	@Test
	void flyerManagementRoutesRequireAdminOrStaffRole() throws Exception {
		MockMultipartFile file = new MockMultipartFile(
				"file", "flyer.pdf", "application/pdf", "%PDF-1.7".getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/api/admin/notices/draft-id/flyer").file(file))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/admin/notices/missing-id/flyer")
						.header("Authorization", "Bearer " + token("STUDENT")))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/admin/notices/missing-id/flyer")
						.header("Authorization", "Bearer " + token("STAFF")))
				.andExpect(status().isNotFound());
	}

	private String token(String role) {
		return Jwts.builder()
				.subject("test-user")
				.claim("role", role)
				.signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
				.compact();
	}
}
