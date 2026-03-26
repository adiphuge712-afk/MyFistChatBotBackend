package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin("*")
public class AiControllers {
private ChatClient chatClient;
private ChatMemory chatmemory=MessageWindowChatMemory.builder().build();
public  AiControllers(ChatClient.Builder builder) {
	this.chatClient=builder
			.defaultAdvisors(MessageChatMemoryAdvisor.builder(chatmemory).build())
			.build();
}
@GetMapping("/")
public ResponseEntity<String> text() {
	try {
		return ResponseEntity.status(HttpStatus.ACCEPTED).body("Tested Ok....");
	} catch (Exception e) {
		return ResponseEntity.status(HttpStatus.ACCEPTED).body("Fail....");
	}
}
@PostMapping("/ask/{msg}")
public ResponseEntity<String> ask(@PathVariable String msg) {
	try {
		return ResponseEntity.status(HttpStatus.ACCEPTED).body(chatClient.prompt()
				.user(msg)
				.call()
				.content());
	} catch (Exception e) {
		return ResponseEntity.status(HttpStatus.ACCEPTED).body("Fail response....");
		
	}
}
}
