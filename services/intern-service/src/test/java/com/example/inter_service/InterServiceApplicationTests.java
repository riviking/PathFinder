package com.example.inter_service;

import com.example.intern_service.InterServiceApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(classes = InterServiceApplication.class, properties = "spring.mongodb.uri=mongodb://localhost:27017/intern_test")
class InterServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
