package _BCE7558.example.myProject;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.*;
@SpringBootApplication
public class MyProjectApplication {

	public static void main(String[] args) {
		SpringApplication.run(MyProjectApplication.class, args);
	}

	@Bean
	public RestTemplate restTemplate() {
		return new RestTemplate();
	}
	@Bean
	CommandLineRunner run(RestTemplate restTemplate) {
		return args -> {
			// --- Step 1: Generate webhook and get accessToken ---
			String registrationPayload = """
        {
            "name": "John Doe",
            "regNo": "REG12347",
            "email": "john@example.com"
        }
        """;

			HttpHeaders headers = new HttpHeaders();
			headers.setContentType(MediaType.APPLICATION_JSON);

			HttpEntity<String> entity = new HttpEntity<>(registrationPayload, headers);

			ResponseEntity<JsonNode> webhookResponse = restTemplate.postForEntity(
					"https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA",
					entity,
					JsonNode.class
			);

			if (webhookResponse.getStatusCode() == HttpStatus.OK && webhookResponse.getBody() != null) {
				String webhookUrl = webhookResponse.getBody().get("webhook").asText();
				String accessToken = webhookResponse.getBody().get("accessToken").asText();

				// --- Step 2: Prepare final SQL query ---
				String finalQuery = """
            SELECT 
                e1.EMP_ID,
                e1.FIRST_NAME,
                e1.LAST_NAME,
                d.DEPARTMENT_NAME,
                (
                    SELECT COUNT(*) 
                    FROM EMPLOYEE e2 
                    WHERE 
                        e2.DEPARTMENT = e1.DEPARTMENT 
                        AND e2.DOB > e1.DOB
                ) AS YOUNGER_EMPLOYEES_COUNT
            FROM EMPLOYEE e1
            JOIN DEPARTMENT d ON e1.DEPARTMENT = d.DEPARTMENT_ID
            ORDER BY e1.EMP_ID DESC;
            """;

				String sqlPayload = """
            {
              "finalQuery": "%s"
            }
            """.formatted(finalQuery.replace("\n", " ").replace("\"", "\\\""));

				// --- Step 3: POST the final query to webhookUrl with Authorization header ---

				HttpHeaders submitHeaders = new HttpHeaders();
				submitHeaders.setContentType(MediaType.APPLICATION_JSON);
				submitHeaders.set("Authorization", accessToken);

				HttpEntity<String> submitEntity = new HttpEntity<>(sqlPayload, submitHeaders);

				ResponseEntity<String> submitResponse = restTemplate.postForEntity(
						webhookUrl,
						submitEntity,
						String.class
				);

				System.out.println("Final SQL submission response: " + submitResponse.getStatusCode());
			} else {
				System.err.println("Failed to get webhook URL or access token.");
			}
		};
	}


}
