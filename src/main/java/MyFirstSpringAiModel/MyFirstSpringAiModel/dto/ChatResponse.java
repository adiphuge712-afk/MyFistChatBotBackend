package MyFirstSpringAiModel.MyFirstSpringAiModel.dto;

/** {@code remaining} is how many prompts the caller may still send (guest total, or user's daily quota). */
public record ChatResponse(String reply, int remaining) {
}
